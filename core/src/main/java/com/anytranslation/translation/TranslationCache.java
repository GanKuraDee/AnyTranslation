package com.anytranslation.translation;

import com.anytranslation.util.ModLog;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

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
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();

    private final Map<String, String> cache;
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private int maxEntries;

    public TranslationCache(int maxEntries) {
        this.maxEntries = Math.max(100, maxEntries);
        this.cache = Collections.synchronizedMap(new LinkedHashMap<String, String>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > TranslationCache.this.maxEntries;
            }
        });
    }

    public static String makeKey(String sourceLang, String targetLang, String text) {
        String src = (sourceLang == null || sourceLang.trim().isEmpty())
                ? "auto" : sourceLang.trim().toLowerCase(Locale.ROOT);
        String tgt = (targetLang == null || targetLang.trim().isEmpty())
                ? "ja" : targetLang.trim().toLowerCase(Locale.ROOT);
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
            String json = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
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
                ModLog.info("Loaded " + loaded.size() + " cached translations from " + path);
            }
        } catch (Exception e) {
            ModLog.warn("Failed to load translation cache from " + path + ": " + e.getMessage());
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
            Files.write(path, GSON.toJson(snapshot).getBytes(StandardCharsets.UTF_8));
            dirty.set(false);
        } catch (IOException e) {
            ModLog.warn("Failed to save translation cache to " + path + ": " + e.getMessage());
        }
    }
}
