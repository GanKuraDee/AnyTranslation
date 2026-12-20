package com.anytranslation.handler;

import com.anytranslation.config.ModConfig;
import com.anytranslation.translation.LocalizedMessages;
import com.anytranslation.translation.StyledText;
import com.anytranslation.translation.StyledText.AccentSpan;
import com.anytranslation.translation.StyledText.StyledRun;
import com.anytranslation.translation.TextFilter;
import com.anytranslation.translation.TooltipParagraphGrouper;
import com.anytranslation.translation.TooltipParagraphGrouper.Paragraph;
import com.anytranslation.translation.TooltipParagraphGrouper.RawLine;
import com.anytranslation.translation.TranslationService;
import com.anytranslation.util.TextUtils;
import com.anytranslation.util.TextUtils.StyleState;
import com.anytranslation.util.TextUtils.StyledSegment;
import net.minecraft.client.Minecraft;
import net.minecraft.text.Formatting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class TooltipTranslationHandler {
    private static final long TRIGGER_WINDOW_MS = 150L;
    private static final int MAX_WRAP_WIDTH = 44;
    private static final Pattern SENTENCE_ENDING = Pattern.compile("[.!?。！？]$");
    private static final Pattern CLICK_HEADER = Pattern.compile("\\b(?:LEFT CLICK|RIGHT CLICK|SHIFT|SNEAK)\\b");

    private static volatile long triggerDeadlineMs = 0L;
    private static String activeTooltipKey = null;
    private static boolean activeTriggeredTranslation = false;

    private TooltipTranslationHandler() {
    }

    public static void requestTrigger() {
        triggerDeadlineMs = System.currentTimeMillis() + TRIGGER_WINDOW_MS;
    }

    public static void reset() {
        triggerDeadlineMs = 0L;
        activeTooltipKey = null;
        activeTriggeredTranslation = false;
    }

    private static boolean consumeTrigger() {
        long deadline = triggerDeadlineMs;
        if (deadline == 0L) return false;
        triggerDeadlineMs = 0L;
        return System.currentTimeMillis() <= deadline;
    }

    private static final class StyleTable {
        private final List<StyleState> styles = new ArrayList<>();
        private final Map<StyleState, Integer> ids = new HashMap<>();

        int idOf(StyleState style) {
            StyleState s = style == null ? StyleState.EMPTY : style;
            Integer existing = ids.get(s);
            if (existing != null) return existing;
            int id = styles.size();
            styles.add(s);
            ids.put(s, id);
            return id;
        }

        StyleState styleOf(int id) {
            if (id < 0 || id >= styles.size()) return StyleState.EMPTY;
            return styles.get(id);
        }
    }

    public static void onTooltip(List<String> lines) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || !client.isOnSameThread() || client.screen == null) {
            return;
        }
        ModConfig config = ModConfig.get();
        if (!config.enabled || !config.tooltipEnabled || lines == null || lines.isEmpty()) return;

        TranslationService service = TranslationService.get();
        String sourceLang = config.sourceLang;
        String targetLang = config.getEffectiveTargetLang();
        int startIdx = config.tooltipTranslateName ? 0 : 1;

        List<List<StyledSegment>> segmentsPerLine = new ArrayList<>(lines.size());
        List<RawLine> rawLines = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            List<StyledSegment> segs = TextUtils.extractSegmentsFromLegacy(lines.get(i));
            segmentsPerLine.add(segs);
            StringBuilder plainBuilder = new StringBuilder();
            for (StyledSegment seg : segs) {
                plainBuilder.append(seg.text());
            }
            String plain = plainBuilder.toString();
            rawLines.add(new RawLine(
                    i,
                    plain,
                    TextFilter.extractLeadingWhitespace(plain),
                    TextFilter.extractTrailingWhitespace(plain)
            ));
        }

        List<Paragraph> grouped = TooltipParagraphGrouper.group(rawLines, startIdx, config.tooltipMaxLines);
        List<Paragraph> paragraphs = new ArrayList<>(grouped.size());
        StringBuilder keyBuilder = new StringBuilder();
        keyBuilder.append(sourceLang).append('|').append(targetLang).append('|');

        for (Paragraph p : grouped) {
            if (TextFilter.shouldSkip(p.mergedText(), targetLang, config.skipSameLanguage)) {
                continue;
            }
            paragraphs.add(p);
            keyBuilder.append(p.mergedText()).append('\n');
        }

        if (paragraphs.isEmpty()) {
            consumeTrigger();
            return;
        }

        String currentKey = keyBuilder.toString();

        if (activeTooltipKey != null && !activeTooltipKey.equals(currentKey)) {
            activeTooltipKey = null;
            activeTriggeredTranslation = false;
        }

        boolean justActivated = false;
        if (consumeTrigger()) {
            if (currentKey.equals(activeTooltipKey)) {
                activeTooltipKey = null;
                activeTriggeredTranslation = false;
            } else {
                activeTooltipKey = currentKey;
                activeTriggeredTranslation = false;
                justActivated = true;
            }
        }

        if (!currentKey.equals(activeTooltipKey)) {
            if (config.tooltipShowHint) {
                lines.add(Formatting.DARK_GRAY.toString() + Formatting.ITALIC
                        + LocalizedMessages.pressToTranslate(targetLang, KeybindHandler.getTranslateKeyName()));
            }
            return;
        }

        List<String> neededTexts = new ArrayList<>();
        Map<Paragraph, Boolean> perSegmentMap = new HashMap<>(paragraphs.size());
        for (Paragraph p : paragraphs) {
            boolean perSeg = shouldTranslatePerSegment(p, segmentsPerLine.get(p.firstLineIndex()));
            perSegmentMap.put(p, perSeg);
            if (perSeg) {
                collectSegmentRequests(segmentsPerLine.get(p.firstLineIndex()), targetLang, config.skipSameLanguage, neededTexts);
            } else {
                addUnique(neededTexts, p.mergedText());
                collectProseAccentRequests(p, segmentsPerLine, targetLang, config.skipSameLanguage, neededTexts);
            }
        }

        if (justActivated) {
            service.clearCooldownsFor(neededTexts, sourceLang, targetLang);
        }

        List<String> missingTexts = new ArrayList<>();
        for (String text : neededTexts) {
            if (service.getCached(text, sourceLang, targetLang) == null
                    && !service.isOnCooldown(text, sourceLang, targetLang)) {
                missingTexts.add(text);
            }
        }

        if (!missingTexts.isEmpty() && !activeTriggeredTranslation) {
            activeTriggeredTranslation = true;
            service.translateBatchAsync(missingTexts, sourceLang, targetLang);
        }

        boolean anyPending = service.isBatchInFlight(neededTexts, sourceLang, targetLang);
        String failureReason = anyPending ? null : service.getFailureReason(neededTexts, sourceLang, targetLang);

        Map<Integer, Paragraph> byFirstLine = new HashMap<>(paragraphs.size());
        for (Paragraph p : paragraphs) {
            byFirstLine.put(p.firstLineIndex(), p);
        }

        List<String> updated = new ArrayList<>(lines.size() + paragraphs.size());
        int i = 0;
        while (i < lines.size()) {
            Paragraph p = byFirstLine.get(i);
            if (p != null) {
                boolean perSeg = Boolean.TRUE.equals(perSegmentMap.get(p));
                List<String> built = renderTranslatedParagraph(
                        p, perSeg, segmentsPerLine, service, sourceLang, targetLang, config.skipSameLanguage);
                if (!built.isEmpty()) {
                    updated.addAll(built);
                    i = p.lastLineIndex() + 1;
                    continue;
                }
            }
            updated.add(lines.get(i));
            i++;
        }

        lines.clear();
        lines.addAll(updated);

        if (anyPending) {
            lines.add(Formatting.DARK_GRAY.toString() + Formatting.ITALIC + LocalizedMessages.translating(targetLang));
        } else if (failureReason != null) {
            lines.add(Formatting.RED.toString() + Formatting.ITALIC + LocalizedMessages.failed(targetLang, failureReason));
        } else if (config.tooltipShowHint) {
            lines.add(Formatting.DARK_GRAY.toString() + Formatting.ITALIC
                    + LocalizedMessages.pressToRestore(targetLang, KeybindHandler.getTranslateKeyName()));
        }
    }

    private static boolean shouldTranslatePerSegment(Paragraph p, List<StyledSegment> firstLineSegs) {
        if (p.isMultiLine()) return false;
        if (firstLineSegs.size() <= 1) return false;
        if (p.firstLineIndex() == 0) return true;

        String text = p.mergedText();
        for (StyledSegment seg : firstLineSegs) {
            if (seg.style().obfuscated) return true;
        }
        if (CLICK_HEADER.matcher(text).find()) return true;
        if (text.contains(":") && !SENTENCE_ENDING.matcher(text).find()) return true;
        if (text.contains(", ") && countDistinctStyles(firstLineSegs) >= 2) return true;

        int translatableCount = 0;
        for (StyledSegment seg : firstLineSegs) {
            if (TextFilter.hasTranslatableText(seg.text())) {
                translatableCount++;
            }
        }
        return translatableCount == 1 && !SENTENCE_ENDING.matcher(text).find();
    }

    private static int countDistinctStyles(List<StyledSegment> segs) {
        Set<StyleState> styles = new HashSet<>();
        for (StyledSegment seg : segs) {
            if (!seg.text().trim().isEmpty()) {
                styles.add(seg.style());
            }
        }
        return styles.size();
    }

    private static void collectSegmentRequests(
            List<StyledSegment> segs, String targetLang, boolean skipSameLang, List<String> out) {
        for (StyledSegment seg : segs) {
            String raw = seg.text();
            if (!TextFilter.shouldSkip(raw, targetLang, skipSameLang)) {
                addUnique(out, raw.trim());
            }
        }
    }

    private static void collectProseAccentRequests(
            Paragraph p, List<List<StyledSegment>> segmentsPerLine,
            String targetLang, boolean skipSameLang, List<String> out) {
        StyleTable table = new StyleTable();
        List<StyledRun> runs = toStyledRuns(p, segmentsPerLine, table);
        int baseStyleId = StyledText.dominantStyleId(runs);
        for (AccentSpan accent : StyledText.extractAccents(runs, baseStyleId)) {
            String token = accent.matchText();
            if (token.length() <= 32
                    && !token.equals(p.mergedText())
                    && !TextFilter.shouldSkip(token, targetLang, skipSameLang)) {
                addUnique(out, token);
            }
        }
    }

    private static List<String> renderTranslatedParagraph(
            Paragraph p, boolean perSegment, List<List<StyledSegment>> segmentsPerLine,
            TranslationService service, String sourceLang, String targetLang, boolean skipSameLang) {
        if (perSegment) {
            return renderPerSegmentLine(segmentsPerLine.get(p.firstLineIndex()), service, sourceLang, targetLang, skipSameLang);
        }

        String original = p.mergedText();
        String cached = service.getCached(original, sourceLang, targetLang);
        if (cached == null || TextFilter.isEffectivelySame(original, cached)) {
            return Collections.emptyList();
        }

        StyleTable table = new StyleTable();
        List<StyledRun> originalRuns = toStyledRuns(p, segmentsPerLine, table);
        int baseStyleId = StyledText.dominantStyleId(originalRuns);

        List<AccentSpan> rawAccents = StyledText.extractAccents(originalRuns, baseStyleId);
        List<AccentSpan> resolvedAccents = new ArrayList<>();
        for (AccentSpan accent : rawAccents) {
            String token = accent.matchText();
            String translatedToken = service.getCached(token, sourceLang, targetLang);
            String trimmedToken = translatedToken != null ? translatedToken.trim() : "";
            if (!trimmedToken.isEmpty() && cached.contains(trimmedToken)) {
                resolvedAccents.add(new AccentSpan(trimmedToken, accent.styleId()));
            } else {
                resolvedAccents.add(accent);
            }
        }
        Collections.sort(resolvedAccents, new Comparator<AccentSpan>() {
            @Override
            public int compare(AccentSpan a, AccentSpan b) {
                return Integer.compare(b.matchText().length(), a.matchText().length());
            }
        });

        List<StyledRun> styledResult = StyledText.applyAccents(cached, baseStyleId, resolvedAccents);
        int wrapW = p.firstLineIndex() == 0 ? Math.max(MAX_WRAP_WIDTH, 60) : MAX_WRAP_WIDTH;
        List<List<StyledRun>> wrapped = StyledText.wrapRuns(styledResult, wrapW);

        List<String> outLines = new ArrayList<>(wrapped.size());
        for (List<StyledRun> lineRuns : wrapped) {
            List<StyledSegment> segs = new ArrayList<>(lineRuns.size() + 1);
            if (!p.leadingWhitespace().isEmpty()) {
                segs.add(new StyledSegment(p.leadingWhitespace(), table.styleOf(baseStyleId)));
            }
            for (StyledRun run : lineRuns) {
                segs.add(new StyledSegment(run.text(), table.styleOf(run.styleId())));
            }
            outLines.add(TextUtils.buildLegacyString(segs));
        }
        return outLines;
    }

    private static List<String> renderPerSegmentLine(
            List<StyledSegment> segs, TranslationService service,
            String sourceLang, String targetLang, boolean skipSameLang) {
        boolean anyChanged = false;
        List<StyledSegment> outSegs = new ArrayList<>(segs.size());
        for (StyledSegment seg : segs) {
            String raw = seg.text();
            if (TextFilter.shouldSkip(raw, targetLang, skipSameLang)) {
                outSegs.add(seg);
                continue;
            }
            String trimmed = raw.trim();
            String cached = service.getCached(trimmed, sourceLang, targetLang);
            if (cached != null && !TextFilter.isEffectivelySame(trimmed, cached)) {
                String lead = TextFilter.extractLeadingWhitespace(raw);
                String trail = TextFilter.extractTrailingWhitespace(raw);
                outSegs.add(new StyledSegment(lead + cached + trail, seg.style()));
                anyChanged = true;
            } else {
                outSegs.add(seg);
            }
        }
        if (!anyChanged) return Collections.emptyList();
        return Collections.singletonList(TextUtils.buildLegacyString(outSegs));
    }

    private static List<StyledRun> toStyledRuns(
            Paragraph p, List<List<StyledSegment>> segmentsPerLine, StyleTable table) {
        List<StyledRun> runs = new ArrayList<>();
        List<Integer> indices = p.lineIndices();
        for (int k = 0; k < indices.size(); k++) {
            if (k > 0) {
                int spaceStyle = runs.isEmpty() ? 0 : runs.get(runs.size() - 1).styleId();
                runs.add(new StyledRun(" ", spaceStyle));
            }
            for (StyledSegment seg : segmentsPerLine.get(indices.get(k))) {
                runs.add(new StyledSegmentRunAdapter(seg.text(), table.idOf(seg.style())).toRun());
            }
        }
        return StyledText.mergeAdjacent(runs);
    }

    private static final class StyledSegmentRunAdapter {
        final String text;
        final int styleId;

        StyledSegmentRunAdapter(String text, int styleId) {
            this.text = text;
            this.styleId = styleId;
        }

        StyledRun toRun() {
            return new StyledRun(text, styleId);
        }
    }

    private static void addUnique(List<String> list, String value) {
        if (value != null && !value.trim().isEmpty() && !list.contains(value)) {
            list.add(value);
        }
    }
}
