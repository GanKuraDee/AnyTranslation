package com.anytranslation.translation;

import com.anytranslation.config.ModConfig;
import com.anytranslation.util.ModLog;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class TranslationService {
    private static final long FAILURE_COOLDOWN_MS = 5_000L;
    private static final long RATE_LIMIT_COOLDOWN_MS = 20_000L;
    private static final int MAX_CHUNK_LINES = 35;
    private static final int MAX_CHUNK_CHARS = 1400;
    private static final long FALLBACK_PACING_MS = 250L;
    private static final String BATCH_SEPARATOR = "\n";

    private static TranslationService instance;

    private final TranslatorClient client;
    private final TranslationCache cache;
    private final ExecutorService executor;
    private final Map<String, CompletableFuture<String>> inFlightSingles = new ConcurrentHashMap<>();
    private final Set<String> inFlightKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> failureCooldowns = new ConcurrentHashMap<>();
    private final Map<String, String> failureReasons = new ConcurrentHashMap<>();
    private Path cacheFile;

    public TranslationService(TranslatorClient client, TranslationCache cache) {
        this.client = client;
        this.cache = cache;
        final AtomicInteger threadId = new AtomicInteger(1);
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
        cache.setMaxEntries(ModConfig.get().maxCacheEntries);
        cache.clear();
        deleteDiskCache();
    }

    private void deleteDiskCache() {
        if (cacheFile == null) return;
        try {
            if (Files.deleteIfExists(cacheFile)) {
                ModLog.info("Deleted previous translation cache: " + cacheFile);
            }
        } catch (Exception e) {
            ModLog.warn("Failed to delete previous translation cache " + cacheFile + ": " + e.getMessage());
        }
    }

    public String getCached(String text, String sourceLang, String targetLang) {
        String key = TranslationCache.makeKey(sourceLang, targetLang, text);
        return cache.get(key);
    }

    public boolean isInFlight(String text, String sourceLang, String targetLang) {
        String key = TranslationCache.makeKey(sourceLang, targetLang, text);
        return inFlightKeys.contains(key);
    }

    public boolean isOnCooldown(String text, String sourceLang, String targetLang) {
        String key = TranslationCache.makeKey(sourceLang, targetLang, text);
        return isKeyOnCooldown(key);
    }

    public String getFailureReason(List<String> lines, String sourceLang, String targetLang) {
        if (lines == null || lines.isEmpty()) return null;
        for (String line : lines) {
            String key = TranslationCache.makeKey(sourceLang, targetLang, line);
            if (isKeyOnCooldown(key)) {
                String reason = failureReasons.get(key);
                if (reason != null && !reason.trim().isEmpty()) {
                    return reason;
                }
            }
        }
        return null;
    }

    public void clearCooldownsFor(List<String> lines, String sourceLang, String targetLang) {
        if (lines == null || lines.isEmpty()) return;
        for (String line : lines) {
            String key = TranslationCache.makeKey(sourceLang, targetLang, line);
            failureCooldowns.remove(key);
            failureReasons.remove(key);
        }
    }

    public CompletableFuture<String> translateAsync(final String text, final String sourceLang, final String targetLang) {
        if (text == null || text.trim().isEmpty()) {
            return CompletableFuture.completedFuture("");
        }

        final int timeoutSeconds = ModConfig.get().requestTimeoutSeconds;
        String key = TranslationCache.makeKey(sourceLang, targetLang, text);
        String cached = cache.get(key);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        if (isKeyOnCooldown(key)) {
            String reason = failureReasons.getOrDefault(key, "cooling down");
            CompletableFuture<String> failed = new CompletableFuture<>();
            failed.completeExceptionally(new IllegalStateException(reason));
            return failed;
        }

        return inFlightSingles.computeIfAbsent(key, k -> {
            inFlightKeys.add(k);
            try {
                return CompletableFuture.supplyAsync(() -> {
                    try {
                        String result = client.translate(text, sourceLang, targetLang, timeoutSeconds);
                        if (result == null || result.trim().isEmpty()) {
                            throw new IllegalStateException("Empty translation result");
                        }
                        String trimmed = result.trim();
                        cache.put(k, trimmed);
                        clearFailure(k);
                        return trimmed;
                    } catch (Exception e) {
                        recordFailure(k, e);
                        ModLog.warn("Translation failed: " + unwrapMessage(e));
                        throw new RuntimeException(e);
                    } finally {
                        inFlightKeys.remove(k);
                        inFlightSingles.remove(k);
                    }
                }, executor);
            } catch (RuntimeException e) {
                inFlightKeys.remove(k);
                throw e;
            }
        });
    }

    /**
     * Translates multiple distinct lines using bounded chunks and binary-split fallback
     * so line boundaries stay intact without firing excessive individual requests.
     */
    public CompletableFuture<List<String>> translateBatchAsync(
            final List<String> lines, final String sourceLang, final String targetLang) {
        if (lines == null || lines.isEmpty()) {
            return CompletableFuture.completedFuture(Collections.<String>emptyList());
        }

        final int timeoutSeconds = ModConfig.get().requestTimeoutSeconds;
        final List<String> uncached = new ArrayList<>();
        final List<String> claimedKeys = new ArrayList<>();
        for (String line : lines) {
            String key = TranslationCache.makeKey(sourceLang, targetLang, line);
            if (cache.get(key) == null && !isKeyOnCooldown(key) && !uncached.contains(line)) {
                if (inFlightKeys.add(key)) {
                    uncached.add(line);
                    claimedKeys.add(key);
                }
            }
        }

        if (uncached.isEmpty()) {
            return CompletableFuture.completedFuture(readCachedList(lines, sourceLang, targetLang));
        }

        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    List<List<String>> chunks = splitIntoChunks(uncached);
                    for (int c = 0; c < chunks.size(); c++) {
                        List<String> chunk = chunks.get(c);
                        try {
                            translateChunk(chunk, sourceLang, targetLang, timeoutSeconds);
                        } catch (RateLimitException rle) {
                            ModLog.warn("Rate limited during batch translation, aborting remaining chunks");
                            for (int r = c; r < chunks.size(); r++) {
                                for (String remainingLine : chunks.get(r)) {
                                    String k = TranslationCache.makeKey(sourceLang, targetLang, remainingLine);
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
                    return readCachedList(lines, sourceLang, targetLang);
                } finally {
                    for (String key : claimedKeys) {
                        inFlightKeys.remove(key);
                    }
                }
            }, executor);
        } catch (RuntimeException e) {
            for (String key : claimedKeys) {
                inFlightKeys.remove(key);
            }
            throw e;
        }
    }

    private void translateChunk(
            List<String> chunk,
            String sourceLang,
            String targetLang,
            int timeoutSeconds
    ) throws RateLimitException {
        if (chunk.isEmpty()) return;

        if (chunk.size() == 1) {
            String single = chunk.get(0);
            String key = TranslationCache.makeKey(sourceLang, targetLang, single);
            try {
                String result = client.translate(single, sourceLang, targetLang, timeoutSeconds);
                if (result != null && !result.trim().isEmpty()) {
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
                ModLog.warn("Single-line translation failed: " + unwrapMessage(e));
            }
            return;
        }

        String joined = String.join(BATCH_SEPARATOR, chunk);
        try {
            String translated = client.translate(joined, sourceLang, targetLang, timeoutSeconds);
            if (translated == null || translated.trim().isEmpty()) {
                throw new IllegalStateException("Empty batch translation result");
            }
            String[] parts = translated.split("\\r?\\n", -1);
            if (parts.length == chunk.size()) {
                for (int i = 0; i < chunk.size(); i++) {
                    String originalLine = chunk.get(i);
                    String translatedLine = parts[i].trim();
                    String key = TranslationCache.makeKey(sourceLang, targetLang, originalLine);
                    if (!translatedLine.isEmpty()) {
                        cache.put(key, translatedLine);
                        clearFailure(key);
                    } else {
                        recordFailure(key, new IllegalStateException("Empty translation result"));
                    }
                }
                return;
            }

            ModLog.warn("Batch line count mismatch (expected " + chunk.size()
                    + ", got " + parts.length + "), splitting chunk");
            int mid = chunk.size() / 2;
            pauseQuietly(FALLBACK_PACING_MS);
            translateChunk(chunk.subList(0, mid), sourceLang, targetLang, timeoutSeconds);
            pauseQuietly(FALLBACK_PACING_MS);
            translateChunk(chunk.subList(mid, chunk.size()), sourceLang, targetLang, timeoutSeconds);
        } catch (RateLimitException rle) {
            throw rle;
        } catch (Exception e) {
            if (isRateLimitError(e)) {
                throw new RateLimitException(e);
            }
            ModLog.warn("Batch chunk failed (size=" + chunk.size() + "): " + unwrapMessage(e));
            for (String line : chunk) {
                String key = TranslationCache.makeKey(sourceLang, targetLang, line);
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
        for (String line : lines) {
            String key = TranslationCache.makeKey(sourceLang, targetLang, line);
            if (inFlightKeys.contains(key)) return true;
        }
        return false;
    }

    private List<String> readCachedList(List<String> lines, String sourceLang, String targetLang) {
        List<String> results = new ArrayList<>(lines.size());
        for (String line : lines) {
            String key = TranslationCache.makeKey(sourceLang, targetLang, line);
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
        return msg.contains("429") || msg.toLowerCase(Locale.ROOT).contains("rate limit");
    }

    private static String unwrapMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return (msg == null || msg.trim().isEmpty()) ? cause.getClass().getSimpleName() : msg;
    }

    private static void pauseQuietly(long millis) {
        if (millis <= 0) return;
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    public int cacheSize() {
        return cache.size();
    }

    public void clearCache() {
        cache.clear();
        failureCooldowns.clear();
        failureReasons.clear();
        deleteDiskCache();
    }

    public void saveCache() {
        // Cache is intentionally cleared on every game restart and not persisted to disk.
    }

    public void shutdown() {
        clearCache();
        executor.shutdownNow();
    }

    private static final class RateLimitException extends Exception {
        RateLimitException(Throwable cause) {
            super(cause.getMessage(), cause);
        }
    }
}
