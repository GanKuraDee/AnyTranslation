package com.anytranslation.translation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TranslationCache {
    private static final Logger LOGGER = LoggerFactory.getLogger("AnyTranslation");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();

    private final Map<String, String> cache;
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private int maxEntries;

    public TranslationCache(int maxEntries) {
        this.maxEntries = Math.max(100, maxEntries);
        this.cache = Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > TranslationCache.this.maxEntries;
            }
        });
    }

    public static String makeKey(String sourceLang, String targetLang, String text) {
        String src = (sourceLang == null || sourceLang.isBlank()) ? "auto" : sourceLang.trim().toLowerCase(Locale.ROOT);
        String tgt = (targetLang == null || targetLang.isBlank()) ? "ja" : targetLang.trim().toLowerCase(Locale.ROOT);
        // Keep the "google|" prefix so existing cache.json files stay valid.
        return "google|" + src + "|" + tgt + "|" + text;
    }

    public String get(String key) {
        return cache.get(key);
    }

    public void put(String key, String value) {
        if (key == null || value == null) return;
        cache.put(key, value);
        dirty.set(true);
    }

    public void setMaxEntries(int maxEntries) {
        this.maxEntries = Math.max(100, maxEntries);
    }

    public int size() {
        return cache.size();
    }

    public void clear() {
        cache.clear();
        dirty.set(true);
    }

    public boolean isDirty() {
        return dirty.get();
    }

    public void load(Path path) {
        if (path == null || !Files.exists(path)) return;
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            Map<String, String> loaded = GSON.fromJson(json, MAP_TYPE);
            if (loaded != null && !loaded.isEmpty()) {
                synchronized (cache) {
                    for (Map.Entry<String, String> entry : loaded.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            cache.put(entry.getKey(), entry.getValue());
                        }
                    }
                }
                dirty.set(false);
                LOGGER.info("Loaded {} cached translations from {}", loaded.size(), path);
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to load translation cache from {}: {}", path, e.getMessage());
        }
    }

    public void save(Path path, boolean force) {
        if (path == null) return;
        if (!force && !dirty.get()) return;
        Map<String, String> snapshot;
        synchronized (cache) {
            snapshot = new LinkedHashMap<>(cache);
        }
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, GSON.toJson(snapshot), StandardCharsets.UTF_8);
            dirty.set(false);
        } catch (IOException e) {
            LOGGER.warn("Failed to save translation cache to {}: {}", path, e.getMessage());
        }
    }
}
