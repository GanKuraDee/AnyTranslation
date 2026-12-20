package com.anytranslation.translation;

import com.anytranslation.translation.StyledText.AccentSpan;
import com.anytranslation.translation.StyledText.StyledRun;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StyledTextTest {
    @Test
    void picksDominantStyleByNonWhitespaceLength() {
        int gray = 1;
        int aqua = 2;
        List<StyledRun> runs = List.of(
                new StyledRun("Shoots ", gray),
                new StyledRun("3", aqua),
                new StyledRun(" arrows at once.", gray)
        );
        assertEquals(gray, StyledText.dominantStyleId(runs));
    }

    @Test
    void restoresAccentColorsInsideTranslatedProse() {
        int gray = 1;
        int aqua = 2;
        List<AccentSpan> accents = List.of(new AccentSpan("3", aqua));

        List<StyledRun> styled = StyledText.applyAccents("一度に3本の矢を射る。", gray, accents);
        assertEquals(3, styled.size());
        assertEquals(new StyledRun("一度に", gray), styled.get(0));
        assertEquals(new StyledRun("3", aqua), styled.get(1));
        assertEquals(new StyledRun("本の矢を射る。", gray), styled.get(2));
    }

    @Test
    void respectsNumericBoundariesWhenColoringDigits() {
        int gray = 1;
        int gold = 2;
        List<AccentSpan> accents = List.of(new AccentSpan("3", gold));

        // Must NOT highlight "3" inside "30", only standalone "3".
        List<StyledRun> styled = StyledText.applyAccents("30ダメージ、3ヒット後に発動。", gray, accents);
        assertEquals(3, styled.size());
        assertEquals(new StyledRun("30ダメージ、", gray), styled.get(0));
        assertEquals(new StyledRun("3", gold), styled.get(1));
        assertEquals(new StyledRun("ヒット後に発動。", gray), styled.get(2));
    }

    @Test
    void wrapsStyledRunsWhilePreservingColorsAcrossLines() {
        int red = 1;
        int blue = 2;
        List<StyledRun> runs = List.of(
                new StyledRun("⚡ クリティカルチャンス", blue),
                new StyledRun("を4で割ります！とても長い説明文です。", red)
        );

        List<List<StyledRun>> wrapped = StyledText.wrapRuns(runs, 24);
        assertTrue(wrapped.size() >= 2);
        assertEquals(blue, wrapped.get(0).get(0).styleId());
        assertTrue(wrapped.get(0).get(0).text().contains("クリティカル"));
        assertEquals(red, wrapped.get(wrapped.size() - 1).get(0).styleId());
    }

    @Test
    void extractsNonBaseAccentsLongestFirst() {
        int red = 1;
        int blue = 2;
        int yellow = 3;
        List<StyledRun> runs = List.of(
                new StyledRun("Divides your ", red),
                new StyledRun("⚡ Crit Chance ", blue),
                new StyledRun("by ", red),
                new StyledRun("4", yellow),
                new StyledRun("!", red)
        );

        List<AccentSpan> accents = StyledText.extractAccents(runs, red);
        assertEquals(2, accents.size());
        assertEquals("⚡ Crit Chance", accents.get(0).matchText());
        assertEquals(blue, accents.get(0).styleId());
        assertEquals("4", accents.get(1).matchText());
        assertEquals(yellow, accents.get(1).styleId());
    }

    @Test
    void respectsAsciiWordBoundariesAndCaseInsensitiveFallback() {
        int gray = 1;
        int green = 2;
        List<AccentSpan> accents = List.of(new AccentSpan("HP", green));

        // Must not color "HP" inside "SHP", but should match standalone "hp" or "HP" inside Japanese.
        List<StyledRun> en = StyledText.applyAccents("SHP bonus grants 50 hp.", gray, accents);
        assertEquals(3, en.size());
        assertEquals(new StyledRun("SHP bonus grants 50 ", gray), en.get(0));
        assertEquals(new StyledRun("hp", green), en.get(1));
        assertEquals(new StyledRun(".", gray), en.get(2));

        List<StyledRun> ja = StyledText.applyAccents("最大HPが50上昇する。", gray, accents);
        assertEquals(3, ja.size());
        assertEquals(new StyledRun("最大", gray), ja.get(0));
        assertEquals(new StyledRun("HP", green), ja.get(1));
        assertEquals(new StyledRun("が50上昇する。", gray), ja.get(2));
    }
}
