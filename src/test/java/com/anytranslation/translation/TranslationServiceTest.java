package com.anytranslation.translation;

import com.anytranslation.config.ModConfig;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TranslationServiceTest {
    @Test
    void batchesUncachedLinesIntoSingleRequestAndCachesThem() {
        ModConfig.get().provider = TranslationProvider.GOOGLE;
        ModConfig.get().enableDiskCache = false;

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(TranslationProvider provider, String text, String src, String tgt, String key, int timeout) {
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
        ModConfig.get().provider = TranslationProvider.GOOGLE;
        ModConfig.get().enableDiskCache = false;

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(TranslationProvider provider, String text, String src, String tgt, String key, int timeout) {
                calls.incrementAndGet();
                String[] parts = text.split("\\n", -1);
                List<String> out = new ArrayList<>();
                for (String p : parts) out.add("tr:" + p);
                return String.join("\n", out);
            }
        };

        List<String> lines = new ArrayList<>();
        for (int i = 1; i <= 15; i++) {
            lines.add("Stat Line " + i);
        }

        TranslationService service = new TranslationService(fake, new TranslationCache(100));
        try {
            List<String> results = service.translateBatchAsync(lines, "auto", "ja").join();
            assertEquals(15, results.size());
            assertEquals("tr:Stat Line 1", results.get(0));
            assertEquals("tr:Stat Line 15", results.get(14));
            assertEquals(2, calls.get()); // 10 + 5 chunking
        } finally {
            service.shutdown();
        }
    }

    @Test
    void binarySplitsWhenBatchLineCountChanges() {
        ModConfig.get().provider = TranslationProvider.GOOGLE;
        ModConfig.get().enableDiskCache = false;

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(TranslationProvider provider, String text, String src, String tgt, String key, int timeout) {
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
            assertEquals(3, calls.get()); // 1 batch + 2 split halves
        } finally {
            service.shutdown();
        }
    }

    @Test
    void abortsRemainingChunksOnRateLimitAndAllowsManualRetry() {
        ModConfig.get().provider = TranslationProvider.GOOGLE;
        ModConfig.get().enableDiskCache = false;

        AtomicInteger calls = new AtomicInteger(0);
        TranslatorClient fake = new TranslatorClient() {
            @Override
            public String translate(TranslationProvider provider, String text, String src, String tgt, String key, int timeout)
                    throws IOException {
                calls.incrementAndGet();
                throw new IOException("Rate limited (HTTP 429)");
            }
        };

        List<String> lines = new ArrayList<>();
        for (int i = 1; i <= 15; i++) {
            lines.add("Item " + i);
        }

        TranslationService service = new TranslationService(fake, new TranslationCache(100));
        try {
            service.translateBatchAsync(lines, "auto", "ja").join();
            assertEquals(1, calls.get(), "Should abort second chunk immediately after HTTP 429");
            assertEquals("Rate limited (HTTP 429)", service.getFailureReason(lines, "auto", "ja"));
            assertTrue(service.isOnCooldown("Item 1", "auto", "ja"));
            assertTrue(service.isOnCooldown("Item 15", "auto", "ja"));

            service.clearCooldownsFor(lines, "auto", "ja");
            assertFalse(service.isOnCooldown("Item 1", "auto", "ja"));
            assertNull(service.getFailureReason(lines, "auto", "ja"));
        } finally {
            service.shutdown();
        }
    }

    @Test
    void entersCooldownAfterFailure() {
        ModConfig.get().provider = TranslationProvider.GOOGLE;
        ModConfig.get().enableDiskCache = false;

        TranslatorClient failing = new TranslatorClient() {
            @Override
            public String translate(TranslationProvider provider, String text, String src, String tgt, String key, int timeout)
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
}
