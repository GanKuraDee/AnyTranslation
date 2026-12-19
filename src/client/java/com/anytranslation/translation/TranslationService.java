package com.anytranslation.translation;

import com.anytranslation.config.ModConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class TranslationService {
    private static final Logger LOGGER = LoggerFactory.getLogger("AnyTranslation");
    private static final long FAILURE_COOLDOWN_MS = 5_000L;
    private static final long RATE_LIMIT_COOLDOWN_MS = 20_000L;
    private static final int AUTO_SAVE_THRESHOLD = 40;
    private static final int MAX_CHUNK_LINES = 10;
    private static final int MAX_CHUNK_CHARS = 450;
    private static final long FALLBACK_PACING_MS = 60L;
    private static final String BATCH_SEPARATOR = "\n";

    private static TranslationService instance;

    private final TranslatorClient client;
    private final TranslationCache cache;
    private final ExecutorService executor;
    private final Map<String, CompletableFuture<String>> inFlightSingles = new ConcurrentHashMap<>();
    private final Set<String> inFlightKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> failureCooldowns = new ConcurrentHashMap<>();
    private final Map<String, String> failureReasons = new ConcurrentHashMap<>();
    private final AtomicInteger newEntriesSinceSave = new AtomicInteger(0);
    private Path cacheFile;

    public TranslationService(TranslatorClient client, TranslationCache cache) {
        this.client = client;
        this.cache = cache;
        AtomicInteger threadId = new AtomicInteger(1);
        this.executor = Executors.newFixedThreadPool(3, runnable -> {
            Thread thread = new Thread(runnable, "AnyTranslation-Worker-" + threadId.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
    }

    public static synchronized TranslationService get() {
        if (instance == null) {
            ModConfig config = ModConfig.get();
            TranslationCache cache = new TranslationCache(config.maxCacheEntries);
            instance = new TranslationService(new TranslatorClient(), cache);
        }
        return instance;
    }

    public void init(Path configDir) {
        this.cacheFile = configDir.resolve("cache.json");
        ModConfig config = ModConfig.get();
        cache.setMaxEntries(config.maxCacheEntries);
        if (config.enableDiskCache) {
            cache.load(cacheFile);
        }
    }

    public String getCached(String text, String sourceLang, String targetLang) {
        ModConfig config = ModConfig.get();
        String key = TranslationCache.makeKey(config.provider, sourceLang, targetLang, text);
        return cache.get(key);
    }

    public boolean isInFlight(String text, String sourceLang, String targetLang) {
        ModConfig config = ModConfig.get();
        String key = TranslationCache.makeKey(config.provider, sourceLang, targetLang, text);
        return inFlightKeys.contains(key);
    }

    public boolean isOnCooldown(String text, String sourceLang, String targetLang) {
        ModConfig config = ModConfig.get();
        String key = TranslationCache.makeKey(config.provider, sourceLang, targetLang, text);
        return isKeyOnCooldown(key);
    }

    public String getFailureReason(List<String> lines, String sourceLang, String targetLang) {
        if (lines == null || lines.isEmpty()) return null;
        ModConfig config = ModConfig.get();
        for (String line : lines) {
            String key = TranslationCache.makeKey(config.provider, sourceLang, targetLang, line);
            if (isKeyOnCooldown(key)) {
                String reason = failureReasons.get(key);
                if (reason != null && !reason.isBlank()) {
                    return reason;
                }
            }
        }
        return null;
    }

    public void clearCooldownsFor(List<String> lines, String sourceLang, String targetLang) {
        if (lines == null || lines.isEmpty()) return;
        ModConfig config = ModConfig.get();
        for (String line : lines) {
            String key = TranslationCache.makeKey(config.provider, sourceLang, targetLang, line);
            failureCooldowns.remove(key);
            failureReasons.remove(key);
        }
    }

    public CompletableFuture<String> translateAsync(String text, String sourceLang, String targetLang) {
        if (text == null || text.isBlank()) {
            return CompletableFuture.completedFuture("");
        }

        ModConfig config = ModConfig.get();
        TranslationProvider provider = config.provider;
        String apiKey = config.deeplApiKey;
        int timeoutSeconds = config.requestTimeoutSeconds;

        String key = TranslationCache.makeKey(provider, sourceLang, targetLang, text);
        String cached = cache.get(key);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        if (isKeyOnCooldown(key)) {
            String reason = failureReasons.getOrDefault(key, "cooling down");
            return CompletableFuture.failedFuture(new IllegalStateException(reason));
        }

        return inFlightSingles.computeIfAbsent(key, k -> {
            inFlightKeys.add(k);
            return CompletableFuture.supplyAsync(() -> {
                try {
                    String result = client.translate(provider, text, sourceLang, targetLang, apiKey, timeoutSeconds);
                    if (result == null || result.isBlank()) {
                        throw new IllegalStateException("Empty translation result");
                    }
                    cache.put(k, result);
                    clearFailure(k);
                    maybeAutoSave();
                    return result;
                } catch (Exception e) {
                    recordFailure(k, e);
                    LOGGER.warn("Translation failed ({}): {}", provider.id(), unwrapMessage(e));
                    throw new RuntimeException(e);
                } finally {
                    inFlightKeys.remove(k);
                    inFlightSingles.remove(k);
                }
            }, executor);
        });
    }

    /**
     * Translates multiple distinct lines using bounded chunks and binary-split fallback
     * so providers preserve line boundaries without blasting dozens of individual requests.
     */
    public CompletableFuture<List<String>> translateBatchAsync(List<String> lines, String sourceLang, String targetLang) {
        if (lines == null || lines.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }

        ModConfig config = ModConfig.get();
        TranslationProvider provider = config.provider;
        String apiKey = config.deeplApiKey;
        int timeoutSeconds = config.requestTimeoutSeconds;

        List<String> uncached = new ArrayList<>();
        List<String> claimedKeys = new ArrayList<>();
        for (String line : lines) {
            String key = TranslationCache.makeKey(provider, sourceLang, targetLang, line);
            if (cache.get(key) == null && !isKeyOnCooldown(key) && !uncached.contains(line)) {
                if (inFlightKeys.add(key)) {
                    uncached.add(line);
                    claimedKeys.add(key);
                }
            }
        }

        if (uncached.isEmpty()) {
            return CompletableFuture.completedFuture(readCachedList(provider, lines, sourceLang, targetLang));
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                List<List<String>> chunks = splitIntoChunks(uncached);
                for (int c = 0; c < chunks.size(); c++) {
                    List<String> chunk = chunks.get(c);
                    try {
                        translateChunk(chunk, provider, sourceLang, targetLang, apiKey, timeoutSeconds);
                    } catch (RateLimitException rle) {
                        // Stop remaining chunks immediately on HTTP 429 to avoid extending the rate limit.
                        LOGGER.warn("Rate limited during batch translation ({}), aborting remaining chunks", provider.id());
                        for (int r = c; r < chunks.size(); r++) {
                            for (String remainingLine : chunks.get(r)) {
                                String k = TranslationCache.makeKey(provider, sourceLang, targetLang, remainingLine);
                                if (cache.get(k) == null) {
                                    recordFailure(k, rle);
                                }
                            }
                        }
                        break;
                    }
                    if (c + 1 < chunks.size()) {
                        pauseQuietly(FALLBACK_PACING_MS);
                    }
                }
                maybeAutoSave();
                return readCachedList(provider, lines, sourceLang, targetLang);
            } finally {
                for (String key : claimedKeys) {
                    inFlightKeys.remove(key);
                }
            }
        }, executor);
    }

    private void translateChunk(
            List<String> chunk,
            TranslationProvider provider,
            String sourceLang,
            String targetLang,
            String apiKey,
            int timeoutSeconds
    ) throws RateLimitException {
        if (chunk.isEmpty()) return;

        if (chunk.size() == 1) {
            String single = chunk.get(0);
            String key = TranslationCache.makeKey(provider, sourceLang, targetLang, single);
            try {
                String result = client.translate(provider, single, sourceLang, targetLang, apiKey, timeoutSeconds);
                if (result != null && !result.isBlank()) {
                    cache.put(key, result.trim());
                    clearFailure(key);
                } else {
                    recordFailure(key, new IllegalStateException("Empty translation result"));
                }
            } catch (Exception e) {
                if (isRateLimitError(e)) {
                    throw new RateLimitException(e);
                }
                recordFailure(key, e);
                LOGGER.warn("Single-line translation failed ({}): {}", provider.id(), unwrapMessage(e));
            }
            return;
        }

        String joined = String.join(BATCH_SEPARATOR, chunk);
        try {
            String translated = client.translate(provider, joined, sourceLang, targetLang, apiKey, timeoutSeconds);
            if (translated == null || translated.isBlank()) {
                throw new IllegalStateException("Empty batch translation result");
            }
            String[] parts = translated.split("\\r?\\n", -1);
            if (parts.length == chunk.size()) {
                for (int i = 0; i < chunk.size(); i++) {
                    String originalLine = chunk.get(i);
                    String translatedLine = parts[i].trim();
                    if (!translatedLine.isEmpty()) {
                        String key = TranslationCache.makeKey(provider, sourceLang, targetLang, originalLine);
                        cache.put(key, translatedLine);
                        clearFailure(key);
                    }
                }
                return;
            }

            // Provider collapsed or added a newline: binary-split instead of firing every line individually.
            LOGGER.warn("Batch line count mismatch (expected {}, got {}), splitting chunk ({})",
                    chunk.size(), parts.length, provider.id());
            int mid = chunk.size() / 2;
            translateChunk(chunk.subList(0, mid), provider, sourceLang, targetLang, apiKey, timeoutSeconds);
            pauseQuietly(FALLBACK_PACING_MS);
            translateChunk(chunk.subList(mid, chunk.size()), provider, sourceLang, targetLang, apiKey, timeoutSeconds);
        } catch (RateLimitException rle) {
            throw rle;
        } catch (Exception e) {
            if (isRateLimitError(e)) {
                throw new RateLimitException(e);
            }
            LOGGER.warn("Batch chunk failed ({}, size={}): {}", provider.id(), chunk.size(), unwrapMessage(e));
            for (String line : chunk) {
                String key = TranslationCache.makeKey(provider, sourceLang, targetLang, line);
                if (cache.get(key) == null) {
                    recordFailure(key, e);
                }
            }
        }
    }

    private List<List<String>> splitIntoChunks(List<String> lines) {
        List<List<String>> chunks = new ArrayList<>();
        List<String> current = new ArrayList<>();
        int currentChars = 0;

        for (String line : lines) {
            int added = line.length() + (current.isEmpty() ? 0 : 1);
            if (!current.isEmpty() && (current.size() >= MAX_CHUNK_LINES || currentChars + added > MAX_CHUNK_CHARS)) {
                chunks.add(current);
                current = new ArrayList<>();
                currentChars = 0;
            }
            current.add(line);
            currentChars += added;
        }
        if (!current.isEmpty()) {
            chunks.add(current);
        }
        return chunks;
    }

    public boolean isBatchInFlight(List<String> lines, String sourceLang, String targetLang) {
        if (lines == null || lines.isEmpty()) return false;
        ModConfig config = ModConfig.get();
        for (String line : lines) {
            String key = TranslationCache.makeKey(config.provider, sourceLang, targetLang, line);
            if (inFlightKeys.contains(key)) return true;
        }
        return false;
    }

    private List<String> readCachedList(TranslationProvider provider, List<String> lines, String sourceLang, String targetLang) {
        List<String> results = new ArrayList<>(lines.size());
        for (String line : lines) {
            String key = TranslationCache.makeKey(provider, sourceLang, targetLang, line);
            results.add(cache.get(key));
        }
        return results;
    }

    private boolean isKeyOnCooldown(String key) {
        Long until = failureCooldowns.get(key);
        if (until == null) return false;
        if (System.currentTimeMillis() >= until) {
            failureCooldowns.remove(key);
            failureReasons.remove(key);
            return false;
        }
        return true;
    }

    private void recordFailure(String key, Throwable error) {
        long duration = isRateLimitError(error) ? RATE_LIMIT_COOLDOWN_MS : FAILURE_COOLDOWN_MS;
        failureCooldowns.put(key, System.currentTimeMillis() + duration);
        failureReasons.put(key, unwrapMessage(error));
    }

    private void clearFailure(String key) {
        failureCooldowns.remove(key);
        failureReasons.remove(key);
    }

    private static boolean isRateLimitError(Throwable error) {
        String msg = unwrapMessage(error);
        return msg.contains("429") || msg.toLowerCase().contains("rate limit");
    }

    private static String unwrapMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return (msg == null || msg.isBlank()) ? cause.getClass().getSimpleName() : msg;
    }

    private static void pauseQuietly(long millis) {
        if (millis <= 0) return;
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private void maybeAutoSave() {
        if (!ModConfig.get().enableDiskCache || cacheFile == null) return;
        if (newEntriesSinceSave.incrementAndGet() >= AUTO_SAVE_THRESHOLD) {
            newEntriesSinceSave.set(0);
            CompletableFuture.runAsync(() -> cache.save(cacheFile, false), executor);
        }
    }

    public int cacheSize() {
        return cache.size();
    }

    public void clearCache() {
        cache.clear();
        failureCooldowns.clear();
        failureReasons.clear();
        newEntriesSinceSave.set(0);
        if (cacheFile != null) {
            cache.save(cacheFile, true);
        }
    }

    public void saveCache() {
        if (ModConfig.get().enableDiskCache && cacheFile != null) {
            cache.save(cacheFile, false);
        }
    }

    public void shutdown() {
        saveCache();
        executor.shutdownNow();
    }

    private static final class RateLimitException extends Exception {
        RateLimitException(Throwable cause) {
            super(cause.getMessage(), cause);
        }
    }
}
