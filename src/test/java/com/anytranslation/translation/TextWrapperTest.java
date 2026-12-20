package com.anytranslation.translation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextWrapperTest {
    @Test
    void wrapsJapaneseTextWithoutOrphanPunctuation() {
        String text = "ダンジョン内でボスを倒した際、レアな戦利品をドロップする確率が50%上昇します。";
        List<String> lines = TextWrapper.wrap(text, 24);
        assertTrue(lines.size() >= 3);
        for (String line : lines) {
            assertFalse(line.startsWith("。"), "Line must not start with closing period: " + line);
            assertFalse(line.startsWith("、"), "Line must not start with comma: " + line);
        }
        assertEquals(text, String.join("", lines));
    }

    @Test
    void wrapsEnglishTextOnWordBoundaries() {
        String text = "Grants extra damage against enemies inside dungeons";
        List<String> lines = TextWrapper.wrap(text, 24);
        assertTrue(lines.size() >= 2);
        for (String line : lines) {
            assertTrue(TextWrapper.visualWidth(line) <= 24, "Line exceeded width: " + line);
        }
    }

    @Test
    void avoidsStartingLinesWithPercentSign() {
        String text = "ダンジョン内で与えるダメージが50%上昇します。";
        List<String> lines = TextWrapper.wrap(text, 32);
        for (String line : lines) {
            assertFalse(line.startsWith("%"), "Line must not start with %: " + line);
        }
        assertEquals(text, String.join("", lines));
    }
}
