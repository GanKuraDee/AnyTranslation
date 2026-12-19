package com.anytranslation.translation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TranslationCacheTest {
    @Test
    void persistsAndReloadsCache(@TempDir Path tempDir) {
        Path file = tempDir.resolve("cache.json");
        TranslationCache cache = new TranslationCache(200);
        String key = TranslationCache.makeKey(TranslationProvider.GOOGLE, "auto", "ja", "Hello");
        cache.put(key, "こんにちは");
        assertTrue(cache.isDirty());

        cache.save(file, false);
        assertFalse(cache.isDirty());

        TranslationCache reloaded = new TranslationCache(200);
        reloaded.load(file);
        assertEquals("こんにちは", reloaded.get(key));
        assertEquals(1, reloaded.size());
    }

    @Test
    void evictsOldestEntriesWhenMaxExceeded() {
        TranslationCache cache = new TranslationCache(100);
        for (int i = 0; i < 120; i++) {
            cache.put("k" + i, "v" + i);
        }
        assertEquals(100, cache.size());
        assertNull(cache.get("k0"));
        assertEquals("v119", cache.get("k119"));
    }

    @Test
    void clearEmptiesCache() {
        TranslationCache cache = new TranslationCache(100);
        cache.put("k1", "v1");
        cache.clear();
        assertEquals(0, cache.size());
        assertTrue(cache.isDirty());
    }
}
