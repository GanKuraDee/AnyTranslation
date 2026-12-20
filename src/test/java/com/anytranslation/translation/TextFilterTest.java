package com.anytranslation.translation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextFilterTest {
    @Test
    void stripFormattingRemovesColorAndStyleCodes() {
        assertEquals("Hyperion +100 Damage", TextFilter.stripFormatting("§6Hyperion §c+100 §7Damage"));
        assertEquals("Hello", TextFilter.stripFormatting("§l§o§kHello§r"));
    }

    @Test
    void hasTranslatableTextFiltersNoise() {
        assertFalse(TextFilter.hasTranslatableText(""));
        assertFalse(TextFilter.hasTranslatableText("   §8──────────   "));
        assertFalse(TextFilter.hasTranslatableText("⚔ +12,345"));
        assertFalse(TextFilter.hasTranslatableText("https://example.com/path"));
        assertFalse(TextFilter.hasTranslatableText("A"));
        assertTrue(TextFilter.hasTranslatableText("Right-Click to teleport!"));
        assertTrue(TextFilter.hasTranslatableText("§aPrice: §61,000 coins"));
        assertTrue(TextFilter.hasTranslatableText("こんにちは"));
    }

    @Test
    void detectsTargetLanguageHeuristics() {
        assertTrue(TextFilter.isLikelyTargetLanguage("こんにちは、世界！", "ja"));
        assertTrue(TextFilter.isLikelyTargetLanguage("ダンジョン開始", "ja"));
        assertFalse(TextFilter.isLikelyTargetLanguage("Selling Hyperion for 1.5b", "ja"));
        assertFalse(TextFilter.isLikelyTargetLanguage("Hello World!", "ja"));

        assertTrue(TextFilter.isLikelyTargetLanguage("Hello World!", "en"));
        assertFalse(TextFilter.isLikelyTargetLanguage("こんにちは", "en"));

        assertTrue(TextFilter.isLikelyTargetLanguage("안녕하세요", "ko"));
        assertTrue(TextFilter.isLikelyTargetLanguage("你好世界", "zh-CN"));

        // Chinese sentences must not be skipped as Japanese, and Japanese sentences must not be skipped as Chinese.
        assertFalse(TextFilter.isLikelyTargetLanguage("你好世界，请问怎么去地下城？", "ja"));
        assertFalse(TextFilter.isLikelyTargetLanguage("東京の天気がとても良いです", "zh-CN"));
        // Mostly-English sentences with katakana decorations must not be skipped as Japanese.
        assertFalse(TextFilter.isLikelyTargetLanguage("(ツ) (ツ) Selling Hyperion for 1.5b coins", "ja"));
    }

    @Test
    void whitespaceAndEqualityHelpers() {
        assertEquals("  ", TextFilter.extractLeadingWhitespace("  Hello  "));
        assertEquals("  ", TextFilter.extractTrailingWhitespace("  Hello  "));
        assertTrue(TextFilter.isEffectivelySame("§aHello   World", "hello world"));
        assertFalse(TextFilter.isEffectivelySame("Hello World", "こんにちは世界"));
    }
}
