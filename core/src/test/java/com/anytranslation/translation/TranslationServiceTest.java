package com.anytranslation.translation;

import com.anytranslation.config.ModConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TranslationServiceTest {
    @Test
    void batchesUncachedLinesIntoSingleRequestAndCachesThem() {

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(String text, String src, String tgt, int timeout) {
                calls.incrementAndGet();
                return text.replace("Line One", "一行目")
                        .replace("Line Two", "二行目")
                        .replace("Line Three", "三行目");
            }
        };

        TranslationService service = new TranslationService(fake, new TranslationCache(100));
        try {
            List<String> first = service.translateBatchAsync(
                    List.of("Line One", "Line Two", "Line Three"), "auto", "ja").join();
            assertEquals(List.of("一行目", "二行目", "三行目"), first);
            assertEquals(1, calls.get());

            List<String> second = service.translateBatchAsync(
                    List.of("Line One", "Line Two", "Line Three"), "auto", "ja").join();
            assertEquals(List.of("一行目", "二行目", "三行目"), second);
            assertEquals(1, calls.get());
        } finally {
            service.shutdown();
        }
    }

    @Test
    void splitsLargeBatchesIntoBoundedChunks() {

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(String text, String src, String tgt, int timeout) {
                calls.incrementAndGet();
                String[] parts = text.split("\\n", -1);
                List<String> out = new ArrayList<>();
                for (String p : parts) out.add("tr:" + p);
                return String.join("\n", out);
            }
        };

        List<String> lines = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            lines.add("Stat Line " + i);
        }

        TranslationService service = new TranslationService(fake, new TranslationCache(100));
        try {
            List<String> results = service.translateBatchAsync(lines, "auto", "ja").join();
            assertEquals(40, results.size());
            assertEquals("tr:Stat Line 1", results.get(0));
            assertEquals("tr:Stat Line 40", results.get(39));
            assertEquals(2, calls.get());
        } finally {
            service.shutdown();
        }
    }

    @Test
    void binarySplitsWhenBatchLineCountChanges() {

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(String text, String src, String tgt, int timeout) {
                calls.incrementAndGet();
                if (text.contains("\n")) {
                    return "merged single line";
                }
                return "tr:" + text;
            }
        };

        TranslationService service = new TranslationService(fake, new TranslationCache(100));
        try {
            List<String> results = service.translateBatchAsync(List.of("Alpha", "Beta"), "auto", "ja").join();
            assertEquals(List.of("tr:Alpha", "tr:Beta"), results);
            assertEquals(3, calls.get());
        } finally {
            service.shutdown();
        }
    }

    @Test
    void abortsRemainingChunksOnRateLimitAndAllowsManualRetry() {

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(String text, String src, String tgt, int timeout)
                    throws IOException {
                calls.incrementAndGet();
                throw new IOException("Rate limited (HTTP 429)");
            }
        };

        List<String> lines = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            lines.add("Item " + i);
        }

        TranslationService service = new TranslationService(fake, new TranslationCache(100));
        try {
            service.translateBatchAsync(lines, "auto", "ja").join();
            assertEquals(1, calls.get(), "Should abort second chunk immediately after HTTP 429");
            assertEquals("Rate limited (HTTP 429)", service.getFailureReason(lines, "auto", "ja"));
            assertTrue(service.isOnCooldown("Item 1", "auto", "ja"));
            assertTrue(service.isOnCooldown("Item 40", "auto", "ja"));

            service.clearCooldownsFor(lines, "auto", "ja");
            assertFalse(service.isOnCooldown("Item 1", "auto", "ja"));
            assertNull(service.getFailureReason(lines, "auto", "ja"));
        } finally {
            service.shutdown();
        }
    }

    @Test
    void entersCooldownAfterFailure() {

        TranslatorClient failing = new TranslatorClient() {
            @Override
            public String translate(String text, String src, String tgt, int timeout)
                    throws IOException {
                throw new IOException("Simulated failure");
            }
        };

        TranslationService service = new TranslationService(failing, new TranslationCache(100));
        try {
            assertThrows(RuntimeException.class,
                    () -> service.translateAsync("Boom", "auto", "ja").join());
            assertTrue(service.isOnCooldown("Boom", "auto", "ja"));
        } finally {
            service.shutdown();
        }
    }

    @Test
    void deletesExistingDiskCacheOnInitAndDoesNotPersist(@TempDir Path tempDir) throws IOException {
        Path cacheFile = tempDir.resolve("cache.json");
        Files.writeString(cacheFile, "{\"google|auto|ja|Hello\":\"こんにちは\"}", StandardCharsets.UTF_8);

        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(String text, String src, String tgt, int timeout) {
                return "訳:" + text;
            }
        };

        TranslationService service = new TranslationService(fake, new TranslationCache(100));
        try {
            service.init(tempDir);
            assertFalse(Files.exists(cacheFile), "Previous cache.json must be deleted on init");
            assertEquals(0, service.cacheSize());
            assertNull(service.getCached("Hello", "auto", "ja"));

            assertEquals("訳:World", service.translateAsync("World", "auto", "ja").join());
            assertEquals("訳:World", service.getCached("World", "auto", "ja"));
        } finally {
            service.shutdown();
        }
        assertFalse(Files.exists(cacheFile), "cache.json must not be recreated on shutdown");
    }
}
