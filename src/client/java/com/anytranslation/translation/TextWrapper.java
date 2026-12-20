package com.anytranslation.translation;

import java.util.ArrayList;
import java.util.List;

/**
 * Wraps translated text cleanly by visual display width so CJK tooltips
 * stay compact and readable instead of stretching across the entire screen.
 */
public final class TextWrapper {
    private static final String NO_LINE_START = "。、，．,.!?！？:;：；」』】）)〉》〕]・ー%％";

    private TextWrapper() {
    }

    public static List<String> wrap(String text, int maxVisualWidth) {
        if (text == null || text.isEmpty()) return List.of();
        int maxW = Math.max(12, maxVisualWidth);

        List<String> lines = new ArrayList<>();
        String[] hardLines = text.split("\\r?\\n");
        for (String hardLine : hardLines) {
            String trimmed = hardLine.trim();
            if (trimmed.isEmpty()) continue;
            if (visualWidth(trimmed) <= maxW) {
                lines.add(trimmed);
                continue;
            }
            wrapSingleParagraph(trimmed, maxW, lines);
        }
        return lines;
    }

    private static void wrapSingleParagraph(String text, int maxW, List<String> out) {
        int start = 0;
        int len = text.length();

        while (start < len) {
            while (start < len && Character.isWhitespace(text.charAt(start))) {
                start++;
            }
            if (start >= len) break;

            int width = 0;
            int idx = start;
            int lastSpace = -1;

            while (idx < len) {
                char c = text.charAt(idx);
                int cw = charWidth(c);
                if (width + cw > maxW && idx > start) {
                    break;
                }
                if (Character.isWhitespace(c)) {
                    lastSpace = idx;
                }
                width += cw;
                idx++;
            }

            if (idx >= len) {
                out.add(text.substring(start).trim());
                break;
            }

            // Avoid starting the next line with Japanese/ASCII closing punctuation (kinsoku shori).
            if (NO_LINE_START.indexOf(text.charAt(idx)) >= 0) {
                int next = idx + 1;
                int extra = 0;
                while (next < len && extra < 2 && NO_LINE_START.indexOf(text.charAt(next)) >= 0) {
                    next++;
                    extra++;
                }
                idx = next;
            } else if (lastSpace > start && !isCjk(text.charAt(idx)) && !isCjk(text.charAt(idx - 1))) {
                idx = lastSpace;
            }

            String segment = text.substring(start, idx).trim();
            if (!segment.isEmpty()) {
                out.add(segment);
            }
            start = idx;
        }
    }

    public static int visualWidth(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            width += charWidth(text.charAt(i));
        }
        return width;
    }

    private static int charWidth(char c) {
        return isFullWidth(c) ? 2 : 1;
    }

    private static boolean isFullWidth(char c) {
        if (c < 128) return false;
        Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
        return block == Character.UnicodeBlock.HIRAGANA
                || block == Character.UnicodeBlock.KATAKANA
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
                || block == Character.UnicodeBlock.HANGUL_SYLLABLES
                || block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS;
    }

    private static boolean isCjk(char c) {
        return isFullWidth(c);
    }
}
