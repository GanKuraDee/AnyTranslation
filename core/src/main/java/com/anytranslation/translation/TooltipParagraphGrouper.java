package com.anytranslation.translation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Groups consecutive wrapped tooltip lines into complete sentences/paragraphs
 * so machine translators receive full context instead of broken line fragments.
 */
public final class TooltipParagraphGrouper {
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?。！？:：]$");
    private static final Pattern ENCHANT_LIST_END = Pattern.compile("\\b(?:X|IX|VIII|VII|VI|V|IV|III|II|I)$");
    private static final Pattern BULLET_START = Pattern.compile("^[•·▸▶►✦✧◆◇○●\\-*]\\s+");
    private static final Pattern HEADER_START = Pattern.compile(
            "^(?:Ability|Item Ability|Passive|Full Set Bonus|Tiered Bonus|Bonus|Scroll|Requires|Requires Level|Cost|Cooldown|Mana Cost|Health Cost|Soulflow Cost|Soulflow|Enchantments?|Reforge|Stats?|Effect|Perk|Note|Warning)\\b.*|"
                    + "^(?:RIGHT CLICK|LEFT CLICK|SHIFT|SNEAK|DROP|HOLD)\\b.*",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern STAT_LINE = Pattern.compile(
            "^[A-Za-z][A-Za-z\\s]{0,24}:\\s*[+\\-−]?[0-9][0-9.,%kKmMbBsS/\\s()]*$"
    );
    private static final Pattern ALL_CAPS_TAG = Pattern.compile("^[A-Z][A-Z0-9\\s\\-]{2,28}$");

    private TooltipParagraphGrouper() {
    }

    public static final class RawLine {
        private final int index;
        private final String plain;
        private final String leadingWhitespace;
        private final String trailingWhitespace;

        public RawLine(int index, String plain, String leadingWhitespace, String trailingWhitespace) {
            this.index = index;
            this.plain = plain;
            this.leadingWhitespace = leadingWhitespace;
            this.trailingWhitespace = trailingWhitespace;
        }

        public int index() {
            return index;
        }

        public String plain() {
            return plain;
        }

        public String leadingWhitespace() {
            return leadingWhitespace;
        }

        public String trailingWhitespace() {
            return trailingWhitespace;
        }
    }

    public static final class Paragraph {
        private final int firstLineIndex;
        private final int lastLineIndex;
        private final String leadingWhitespace;
        private final String mergedText;
        private final List<Integer> lineIndices;

        public Paragraph(
                int firstLineIndex,
                int lastLineIndex,
                String leadingWhitespace,
                String mergedText,
                List<Integer> lineIndices
        ) {
            this.firstLineIndex = firstLineIndex;
            this.lastLineIndex = lastLineIndex;
            this.leadingWhitespace = leadingWhitespace;
            this.mergedText = mergedText;
            this.lineIndices = Collections.unmodifiableList(new ArrayList<>(lineIndices));
        }

        public int firstLineIndex() {
            return firstLineIndex;
        }

        public int lastLineIndex() {
            return lastLineIndex;
        }

        public String leadingWhitespace() {
            return leadingWhitespace;
        }

        public String mergedText() {
            return mergedText;
        }

        public List<Integer> lineIndices() {
            return lineIndices;
        }

        public boolean isMultiLine() {
            return lineIndices.size() > 1;
        }
    }

    public static List<Paragraph> group(List<RawLine> lines, int startIndex, int maxLines) {
        List<Paragraph> paragraphs = new ArrayList<>();
        if (lines == null || lines.isEmpty() || startIndex >= lines.size()) {
            return paragraphs;
        }

        int limit = Math.min(lines.size(), startIndex + maxLines);
        List<RawLine> currentGroup = new ArrayList<>();

        for (int i = startIndex; i < limit; i++) {
            RawLine line = lines.get(i);
            String trimmed = line.plain().trim();

            if (trimmed.isEmpty()) {
                flush(currentGroup, paragraphs);
                continue;
            }

            if (line.index() == 0) {
                flush(currentGroup, paragraphs);
                paragraphs.add(single(line, trimmed));
                continue;
            }

            boolean isHeader = isStandaloneLine(trimmed);
            boolean isBullet = BULLET_START.matcher(trimmed).find();

            if (isHeader) {
                flush(currentGroup, paragraphs);
                if (TextFilter.hasTranslatableText(trimmed)) {
                    paragraphs.add(single(line, trimmed));
                }
                continue;
            }

            if (isBullet) {
                flush(currentGroup, paragraphs);
                currentGroup.add(line);
                continue;
            }

            if (!currentGroup.isEmpty()) {
                RawLine prev = currentGroup.get(currentGroup.size() - 1);
                String prevTrimmed = prev.plain().trim();
                if (shouldMerge(prevTrimmed, trimmed)) {
                    currentGroup.add(line);
                    continue;
                }
                flush(currentGroup, paragraphs);
            }

            currentGroup.add(line);
        }

        flush(currentGroup, paragraphs);
        return paragraphs;
    }

    private static boolean isStandaloneLine(String trimmed) {
        if (!TextFilter.hasTranslatableText(trimmed)) return true;
        if (STAT_LINE.matcher(trimmed).matches()) return true;
        if (ALL_CAPS_TAG.matcher(trimmed).matches()) return true;
        if (HEADER_START.matcher(trimmed).matches()) return true;
        return false;
    }

    private static boolean shouldMerge(String prevTrimmed, String currTrimmed) {
        if (SENTENCE_END.matcher(prevTrimmed).find()) {
            return false;
        }
        if ((prevTrimmed.contains(", ") || currTrimmed.contains(", "))
                && ENCHANT_LIST_END.matcher(prevTrimmed).find()) {
            return false;
        }
        char first = currTrimmed.charAt(0);
        if (Character.isLowerCase(first) || Character.isDigit(first) || first == '(' || first == '"' || first == '\'') {
            return true;
        }
        if (prevTrimmed.length() >= 20 && TextFilter.hasTranslatableText(prevTrimmed)) {
            int colonIdx = currTrimmed.indexOf(':');
            if (colonIdx > 0 && colonIdx <= 20) {
                return false;
            }
            return true;
        }
        return false;
    }

    private static void flush(List<RawLine> group, List<Paragraph> out) {
        if (group.isEmpty()) return;

        StringBuilder merged = new StringBuilder();
        List<Integer> indices = new ArrayList<>(group.size());
        for (RawLine line : group) {
            String trimmed = line.plain().trim();
            if (!trimmed.isEmpty()) {
                if (merged.length() > 0) {
                    merged.append(' ');
                }
                merged.append(trimmed);
            }
            indices.add(line.index());
        }

        String text = merged.toString().replaceAll("\\s+", " ").trim();
        if (TextFilter.hasTranslatableText(text)) {
            RawLine first = group.get(0);
            RawLine last = group.get(group.size() - 1);
            out.add(new Paragraph(first.index(), last.index(), first.leadingWhitespace(), text, indices));
        }
        group.clear();
    }

    private static Paragraph single(RawLine line, String trimmed) {
        return new Paragraph(
                line.index(), line.index(), line.leadingWhitespace(), trimmed, Collections.singletonList(line.index()));
    }
}
