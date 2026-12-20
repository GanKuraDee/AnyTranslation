package com.anytranslation.translation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure-Java helper for preserving inline text colors/styles across translations
 * using integer style IDs (mapped to Minecraft style objects by the caller).
 */
public final class StyledText {
    private StyledText() {
    }

    public static final class StyledRun {
        private final String text;
        private final int styleId;

        public StyledRun(String text, int styleId) {
            this.text = text;
            this.styleId = styleId;
        }

        public String text() {
            return text;
        }

        public int styleId() {
            return styleId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StyledRun)) return false;
            StyledRun other = (StyledRun) o;
            return styleId == other.styleId && Objects.equals(text, other.text);
        }

        @Override
        public int hashCode() {
            return Objects.hash(text, styleId);
        }

        @Override
        public String toString() {
            return "StyledRun[" + text + ", " + styleId + "]";
        }
    }

    public static final class AccentSpan {
        private final String matchText;
        private final int styleId;

        public AccentSpan(String matchText, int styleId) {
            this.matchText = matchText;
            this.styleId = styleId;
        }

        public String matchText() {
            return matchText;
        }

        public int styleId() {
            return styleId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof AccentSpan)) return false;
            AccentSpan other = (AccentSpan) o;
            return styleId == other.styleId && Objects.equals(matchText, other.matchText);
        }

        @Override
        public int hashCode() {
            return Objects.hash(matchText, styleId);
        }
    }

    public static int dominantStyleId(List<StyledRun> runs) {
        if (runs == null || runs.isEmpty()) return 0;

        int maxStyleId = 0;
        for (StyledRun run : runs) {
            if (run.styleId() > maxStyleId) maxStyleId = run.styleId();
        }

        int[] weights = new int[maxStyleId + 1];
        for (StyledRun run : runs) {
            if (run.styleId() < 0) continue;
            int nonWs = 0;
            String text = run.text();
            for (int i = 0; i < text.length(); i++) {
                if (!Character.isWhitespace(text.charAt(i))) {
                    nonWs++;
                }
            }
            weights[run.styleId()] += nonWs;
        }

        int bestStyle = runs.get(0).styleId();
        int bestWeight = -1;
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] > bestWeight) {
                bestWeight = weights[i];
                bestStyle = i;
            }
        }
        return bestStyle;
    }

    public static List<StyledRun> mergeAdjacent(List<StyledRun> runs) {
        List<StyledRun> merged = new ArrayList<>();
        for (StyledRun run : runs) {
            if (run.text().isEmpty()) continue;
            if (!merged.isEmpty()) {
                StyledRun last = merged.get(merged.size() - 1);
                if (last.styleId() == run.styleId()) {
                    merged.set(merged.size() - 1, new StyledRun(last.text() + run.text(), last.styleId()));
                    continue;
                }
            }
            merged.add(run);
        }
        return merged;
    }

    /**
     * Extracts non-base styled tokens that can be re-colored inside a translated sentence.
     */
    public static List<AccentSpan> extractAccents(List<StyledRun> runs, int baseStyleId) {
        List<AccentSpan> accents = new ArrayList<>();
        for (StyledRun run : runs) {
            if (run.styleId() == baseStyleId) continue;
            String trimmed = run.text().trim();
            if (trimmed.isEmpty()) continue;
            if (isOnlyPunctuation(trimmed)) continue;
            accents.add(new AccentSpan(trimmed, run.styleId()));
        }
        Collections.sort(accents, new Comparator<AccentSpan>() {
            @Override
            public int compare(AccentSpan a, AccentSpan b) {
                return Integer.compare(b.matchText().length(), a.matchText().length());
            }
        });
        return accents;
    }

    /**
     * Applies accent spans to translated text on top of a dominant base style.
     * Each accent span is consumed at most once to avoid over-coloring unrelated repeats.
     */
    public static List<StyledRun> applyAccents(String translatedText, int baseStyleId, List<AccentSpan> accents) {
        if (translatedText == null || translatedText.isEmpty()) {
            return Collections.emptyList();
        }
        if (accents == null || accents.isEmpty()) {
            return Collections.singletonList(new StyledRun(translatedText, baseStyleId));
        }

        int len = translatedText.length();
        int[] styleAt = new int[len];
        boolean[] claimed = new boolean[len];
        for (int i = 0; i < len; i++) {
            styleAt[i] = baseStyleId;
        }

        for (AccentSpan accent : accents) {
            String target = accent.matchText();
            if (target.isEmpty()) continue;
            int idx = findUnclaimedMatch(translatedText, target, claimed);
            if (idx >= 0) {
                for (int i = idx; i < idx + target.length(); i++) {
                    styleAt[i] = accent.styleId();
                    claimed[i] = true;
                }
            }
        }

        List<StyledRun> result = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= len; i++) {
            if (i == len || styleAt[i] != styleAt[start]) {
                result.add(new StyledRun(translatedText.substring(start, i), styleAt[start]));
                start = i;
            }
        }
        return result;
    }

    private static int findUnclaimedMatch(String text, String target, boolean[] claimed) {
        int exact = findUnclaimedMatch(text, target, claimed, false);
        if (exact >= 0) return exact;
        if (containsAsciiLetter(target)) {
            return findUnclaimedMatch(text, target, claimed, true);
        }
        return -1;
    }

    private static int findUnclaimedMatch(String text, String target, boolean[] claimed, boolean ignoreCase) {
        boolean isShortNumeric = isNumericToken(target);
        String haystack = ignoreCase ? text.toLowerCase(Locale.ROOT) : text;
        String needle = ignoreCase ? target.toLowerCase(Locale.ROOT) : target;
        int from = 0;
        while (from <= haystack.length() - needle.length()) {
            int idx = haystack.indexOf(needle, from);
            if (idx < 0) return -1;
            int end = idx + needle.length();

            boolean overlap = false;
            for (int i = idx; i < end; i++) {
                if (claimed[i]) {
                    overlap = true;
                    break;
                }
            }

            if (!overlap) {
                boolean numericOk = !isShortNumeric || hasNumericBoundaries(text, idx, end);
                boolean latinOk = hasAsciiWordBoundaries(text, target, idx, end);
                if (numericOk && latinOk) {
                    return idx;
                }
            }
            from = idx + 1;
        }
        return -1;
    }

    private static boolean hasAsciiWordBoundaries(String text, String target, int start, int end) {
        if (isAsciiLetter(target.charAt(0)) && start > 0 && isAsciiLetter(text.charAt(start - 1))) {
            return false;
        }
        if (isAsciiLetter(target.charAt(target.length() - 1)) && end < text.length() && isAsciiLetter(text.charAt(end))) {
            return false;
        }
        return true;
    }

    private static boolean containsAsciiLetter(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (isAsciiLetter(s.charAt(i))) return true;
        }
        return false;
    }

    private static boolean isAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    private static boolean hasNumericBoundaries(String text, int start, int end) {
        if (start > 0 && Character.isDigit(text.charAt(start - 1))) return false;
        if (end < text.length() && Character.isDigit(text.charAt(end))) return false;
        return true;
    }

    private static boolean isNumericToken(String s) {
        boolean hasDigit = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c)) {
                hasDigit = true;
            } else if (c != '.' && c != ',' && c != '+' && c != '-' && c != '−' && c != '%') {
                return false;
            }
        }
        return hasDigit;
    }

    private static boolean isOnlyPunctuation(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c) || c > 127) {
                return false;
            }
        }
        return true;
    }

    /**
     * Wraps a sequence of styled runs by visual display width while preserving every run's styleId.
     */
    public static List<List<StyledRun>> wrapRuns(List<StyledRun> runs, int maxVisualWidth) {
        if (runs == null || runs.isEmpty()) return Collections.emptyList();
        StringBuilder full = new StringBuilder();
        List<Integer> stylePerChar = new ArrayList<>();
        for (StyledRun run : runs) {
            String text = run.text();
            for (int i = 0; i < text.length(); i++) {
                full.append(text.charAt(i));
                stylePerChar.add(run.styleId());
            }
        }
        String text = full.toString();
        if (text.trim().isEmpty()) return Collections.emptyList();

        List<String> wrappedLines = TextWrapper.wrap(text, maxVisualWidth);
        List<List<StyledRun>> result = new ArrayList<>(wrappedLines.size());

        int cursor = 0;
        for (String line : wrappedLines) {
            int pos = text.indexOf(line, cursor);
            if (pos < 0) {
                result.add(Collections.singletonList(new StyledRun(line, dominantStyleId(runs))));
                continue;
            }
            List<StyledRun> lineRuns = new ArrayList<>();
            int runStart = pos;
            int lineEnd = pos + line.length();
            for (int i = pos + 1; i <= lineEnd; i++) {
                if (i == lineEnd || !stylePerChar.get(i).equals(stylePerChar.get(runStart))) {
                    lineRuns.add(new StyledRun(text.substring(runStart, i), stylePerChar.get(runStart)));
                    runStart = i;
                }
            }
            result.add(mergeAdjacent(lineRuns));
            cursor = lineEnd;
        }
        return result;
    }
}
