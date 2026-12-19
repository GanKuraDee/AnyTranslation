package com.anytranslation.translation;

import com.anytranslation.translation.TooltipParagraphGrouper.Paragraph;
import com.anytranslation.translation.TooltipParagraphGrouper.RawLine;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TooltipParagraphGrouperTest {
    @Test
    void mergesWrappedProseWhileKeepingNameStatsAndHeadersSeparate() {
        List<RawLine> lines = List.of(
                new RawLine(0, "Hyperion", "", ""),
                new RawLine(1, "Damage: +260", "", ""),
                new RawLine(2, "", "", ""),
                new RawLine(3, "Ability: Wither Impact  RIGHT CLICK", "", ""),
                new RawLine(4, "Teleport 10 blocks ahead of you.", "", ""),
                new RawLine(5, "Then implode dealing 10,000 damage", "", ""),
                new RawLine(6, "to nearby enemies. Also applies", "", ""),
                new RawLine(7, "the wither shield scroll ability.", "", "")
        );

        List<Paragraph> paragraphs = TooltipParagraphGrouper.group(lines, 0, 30);

        assertEquals(5, paragraphs.size());
        assertEquals("Hyperion", paragraphs.get(0).mergedText());
        assertEquals("Damage: +260", paragraphs.get(1).mergedText());
        assertEquals("Ability: Wither Impact  RIGHT CLICK", paragraphs.get(2).mergedText());
        assertEquals("Teleport 10 blocks ahead of you.", paragraphs.get(3).mergedText());
        assertEquals(
                "Then implode dealing 10,000 damage to nearby enemies. Also applies the wither shield scroll ability.",
                paragraphs.get(4).mergedText()
        );
        assertEquals(5, paragraphs.get(4).firstLineIndex());
        assertEquals(7, paragraphs.get(4).lastLineIndex());
    }

    @Test
    void splitsBulletItemsIntoSeparateParagraphsAndMergesTheirContinuations() {
        List<RawLine> lines = List.of(
                new RawLine(0, "Sword", "", ""),
                new RawLine(1, "• First perk grants extra", "", ""),
                new RawLine(2, "defense against bosses.", "", ""),
                new RawLine(3, "• Second perk increases", "", ""),
                new RawLine(4, "coin drops by 10%.", "", "")
        );

        List<Paragraph> paragraphs = TooltipParagraphGrouper.group(lines, 1, 30);
        assertEquals(2, paragraphs.size());
        assertEquals("• First perk grants extra defense against bosses.", paragraphs.get(0).mergedText());
        assertEquals("• Second perk increases coin drops by 10%.", paragraphs.get(1).mergedText());
    }

    @Test
    void keepsEnchantmentListLinesSeparate() {
        List<RawLine> lines = List.of(
                new RawLine(0, "Fatal Tempo V, Cubism V, Dragon Tracer V", "", ""),
                new RawLine(1, "Flame II, Gravity VI, Impaling V", "", ""),
                new RawLine(2, "Infinite Quiver X, Looting VI, Overload V", "", "")
        );

        List<Paragraph> paragraphs = TooltipParagraphGrouper.group(lines, 0, 30);
        assertEquals(3, paragraphs.size());
    }
}
