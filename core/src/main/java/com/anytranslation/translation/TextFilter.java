package com.anytranslation.translation;

import java.util.Locale;
import java.util.regex.Pattern;

public final class TextFilter {
    private static final Pattern FORMATTING_PATTERN = Pattern.compile("§[0-9a-fk-orxA-FK-ORX]");
    private static final Pattern URL_PATTERN = Pattern.compile("https?://\\S+|www\\.\\S+", Pattern.CASE_INSENSITIVE);

    private TextFilter() {
    }

    public static String stripFormatting(String text) {
        if (text == null || text.isEmpty()) return "";
        return FORMATTING_PATTERN.matcher(text).replaceAll("");
    }

    public static boolean hasTranslatableText(String rawText) {
        String text = stripFormatting(rawText).trim();
        if (text.isEmpty()) return false;

        String withoutUrls = URL_PATTERN.matcher(text).replaceAll("").trim();
        if (withoutUrls.isEmpty()) return false;

        int letters = 0;
        for (int i = 0; i < withoutUrls.length(); i++) {
            char c = withoutUrls.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (letters >= 2) return true;
            }
        }
        return false;
    }

    public static boolean isLikelyTargetLanguage(String rawText, String targetLang) {
        if (targetLang == null || targetLang.trim().isEmpty()) return false;
        String text = stripFormatting(rawText).trim();
        if (text.isEmpty()) return true;

        String lang = targetLang.toLowerCase(Locale.ROOT);
        if (lang.startsWith("ja")) {
            int kana = 0;
            int latin = 0;
            int cjk = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
                if (block == Character.UnicodeBlock.HIRAGANA || block == Character.UnicodeBlock.KATAKANA) {
                    kana++;
                } else if (block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) {
                    cjk++;
                } else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                    latin++;
                }
            }
            return (kana >= 2 && (kana + cjk) * 2 >= latin)
                    || (kana >= 1 && latin < 4)
                    || (kana == 0 && cjk >= 2 && cjk <= 5 && latin < 3);
        }

        if (lang.startsWith("ko")) {
            int hangul = 0;
            int latin = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
                if (block == Character.UnicodeBlock.HANGUL_SYLLABLES || block == Character.UnicodeBlock.HANGUL_JAMO) {
                    hangul++;
                } else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                    latin++;
                }
            }
            return hangul >= 2 && hangul >= latin / 2;
        }

        if (lang.startsWith("zh")) {
            int cjk = 0;
            int kana = 0;
            int latin = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
                if (block == Character.UnicodeBlock.HIRAGANA || block == Character.UnicodeBlock.KATAKANA) {
                    kana++;
                } else if (block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) {
                    cjk++;
                } else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                    latin++;
                }
            }
            return kana == 0 && cjk >= 2 && cjk >= latin / 2;
        }

        if (lang.startsWith("en")) {
            int latin = 0;
            int nonLatinLetters = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                    latin++;
                } else if (Character.isLetter(c)) {
                    nonLatinLetters++;
                }
            }
            return latin > 0 && nonLatinLetters == 0;
        }

        return false;
    }

    public static boolean shouldSkip(String rawText, String targetLang, boolean skipSameLanguage) {
        if (!hasTranslatableText(rawText)) return true;
        if (skipSameLanguage && isLikelyTargetLanguage(rawText, targetLang)) return true;
        return false;
    }

    public static boolean isEffectivelySame(String source, String translated) {
        if (source == null || translated == null) return true;
        String a = stripFormatting(source).trim().replaceAll("\\s+", " ");
        String b = stripFormatting(translated).trim().replaceAll("\\s+", " ");
        return a.equalsIgnoreCase(b);
    }

    public static String extractLeadingWhitespace(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }

    public static String extractTrailingWhitespace(String text) {
        int i = text.length();
        while (i > 0 && Character.isWhitespace(text.charAt(i - 1))) {
            i--;
        }
        return text.substring(i);
    }
}
