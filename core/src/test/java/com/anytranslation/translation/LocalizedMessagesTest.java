package com.anytranslation.translation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocalizedMessagesTest {
    @Test
    void providesExplicitBundleForEverySelectableTargetLanguage() {
        for (TargetLanguage.Option opt : TargetLanguage.OPTIONS) {
            assertTrue(LocalizedMessages.hasExplicitBundle(opt.code()),
                    "Missing localized status bundle for target language: " + opt.code());
            assertFalse(LocalizedMessages.translating(opt.code()).isBlank());
            assertTrue(LocalizedMessages.pressToTranslate(opt.code(), "Left Alt").contains("Left Alt"));
            assertTrue(LocalizedMessages.pressToRestore(opt.code(), "Left Alt").contains("Left Alt"));
            assertTrue(LocalizedMessages.failed(opt.code(), "timeout").contains("timeout"));
            assertTrue(LocalizedMessages.error(opt.code(), "timeout").contains("timeout"));
        }
    }

    @Test
    void returnsTargetLanguageStringsRegardlessOfUiLanguage() {
        assertEquals("[翻訳中...]", LocalizedMessages.translating("ja"));
        assertEquals("[Left Alt で翻訳]", LocalizedMessages.pressToTranslate("ja", "Left Alt"));
        assertEquals("[Left Alt で原文表示]", LocalizedMessages.pressToRestore("ja", "Left Alt"));
        assertEquals("[翻訳失敗: HTTP 429]", LocalizedMessages.failed("ja", "HTTP 429"));
        assertEquals("翻訳エラー: HTTP 429", LocalizedMessages.error("ja", "HTTP 429"));

        assertEquals("[번역 중...]", LocalizedMessages.translating("ko"));
        assertEquals("[翻译中...]", LocalizedMessages.translating("zh-CN"));
        assertEquals("[翻譯中...]", LocalizedMessages.translating("zh-TW"));
        assertEquals("[Translating...]", LocalizedMessages.translating("en"));
        assertEquals("[Translating...]", LocalizedMessages.translating("unknown-lang"));
    }
}
