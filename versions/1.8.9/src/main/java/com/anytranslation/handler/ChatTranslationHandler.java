package com.anytranslation.handler;

import com.anytranslation.config.ModConfig;
import com.anytranslation.translation.ChatTextSplitter;
import com.anytranslation.translation.ChatTextSplitter.SplitChat;
import com.anytranslation.translation.LocalizedMessages;
import com.anytranslation.translation.StyledText;
import com.anytranslation.translation.StyledText.AccentSpan;
import com.anytranslation.translation.StyledText.StyledRun;
import com.anytranslation.translation.TextFilter;
import com.anytranslation.translation.TranslationService;
import com.anytranslation.util.TextUtils;
import com.anytranslation.util.TextUtils.StyleState;
import com.anytranslation.util.TextUtils.StyledSegment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatMessage;
import net.minecraft.client.gui.chat.ChatGui;
import net.minecraft.text.Formatting;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ChatTranslationHandler {
    private static final Map<ChatMessage, ChatEntry> TRACKED =
            Collections.synchronizedMap(new IdentityHashMap<ChatMessage, ChatEntry>());

    private static final class ChatEntry {
        ChatMessage current;
        final Text original;
        Text translated;
        String cacheKeySignature;
        boolean showingTranslated;
        boolean translating;

        ChatEntry(ChatMessage current, Text original) {
            this.current = current;
            this.original = original;
        }
    }

    private ChatTranslationHandler() {
    }

    public static void rebindMessage(ChatMessage oldMsg, ChatMessage newMsg) {
        ChatEntry entry = TRACKED.remove(oldMsg);
        if (entry != null) {
            entry.current = newMsg;
            TRACKED.put(newMsg, entry);
        }
    }

    public static void clearTrackedMessages() {
        TRACKED.clear();
    }

    public static void pruneTracked(List<ChatMessage> liveMessages) {
        if (liveMessages == null || TRACKED.size() <= 64) return;
        Set<ChatMessage> live = Collections.newSetFromMap(new IdentityHashMap<ChatMessage, Boolean>(liveMessages.size()));
        live.addAll(liveMessages);
        synchronized (TRACKED) {
            TRACKED.keySet().retainAll(live);
        }
    }

    public static boolean handleKeyPressAtCursor(final Minecraft client) {
        if (client == null || client.gui == null) return false;
        ModConfig config = ModConfig.get();
        if (!config.enabled || !config.chatEnabled) return false;

        ChatGui chat = client.gui.getChat();
        if (!(chat instanceof ChatTranslationAccess)) return false;
        final ChatTranslationAccess access = (ChatTranslationAccess) chat;

        ChatMessage hovered = access.anytranslation$getMessageAt(Mouse.getX(), Mouse.getY());
        if (hovered == null) return false;

        ChatEntry entry = TRACKED.get(hovered);
        if (entry != null) {
            if (entry.translating) {
                return true;
            }
            if (entry.showingTranslated) {
                access.anytranslation$replaceMessage(entry.current, TextUtils.deepCopy(entry.original));
                entry.showingTranslated = false;
                return true;
            }
        }

        final String sourceLang = config.sourceLang;
        final String targetLang = config.getEffectiveTargetLang();
        final String signature = sourceLang + "|" + targetLang;
        if (entry != null && entry.translated != null && signature.equals(entry.cacheKeySignature)) {
            access.anytranslation$replaceMessage(entry.current, TextUtils.deepCopy(entry.translated));
            entry.showingTranslated = true;
            return true;
        }

        Text originalContent = entry != null ? entry.original : TextUtils.deepCopy(hovered.getText());
        final List<StyledSegment> segments = TextUtils.extractSegments(originalContent);
        String fullText = joinSegments(segments);
        final int trimOffset = leadingTrimLength(fullText);
        String trimmedPlain = fullText.trim();
        if (trimmedPlain.isEmpty()) return false;

        final SplitChat split = ChatTextSplitter.split(trimmedPlain);
        String body = split.body();
        if (TextFilter.shouldSkip(body, targetLang, config.skipSameLanguage)) {
            return false;
        }

        if (entry == null) {
            entry = new ChatEntry(hovered, originalContent);
            TRACKED.put(hovered, entry);
        }

        TranslationService service = TranslationService.get();
        final int trimmedLength = trimmedPlain.length();

        String cached = service.getCached(body, sourceLang, targetLang);
        if (cached != null && !cached.trim().isEmpty()) {
            Text translatedComp = buildTranslatedMessage(cached, segments, split, trimOffset, trimmedLength);
            entry.translated = translatedComp;
            entry.cacheKeySignature = signature;
            entry.showingTranslated = true;
            access.anytranslation$replaceMessage(entry.current, TextUtils.deepCopy(translatedComp));
            return true;
        }

        service.clearCooldownsFor(Collections.singletonList(body), sourceLang, targetLang);

        entry.translating = true;
        Text loadingComp = new LiteralText("");
        loadingComp.append(TextUtils.deepCopy(entry.original));
        loadingComp.append(new LiteralText(" ").setStyle(new Style()));
        loadingComp.append(new LiteralText(LocalizedMessages.translating(targetLang))
                .setStyle(new Style().setColor(Formatting.DARK_GRAY).setItalic(Boolean.TRUE)));
        access.anytranslation$replaceMessage(entry.current, loadingComp);

        final ChatEntry targetEntry = entry;
        service.translateAsync(body, sourceLang, targetLang)
                .whenComplete((translated, error) -> client.executeTask(() -> {
                    targetEntry.translating = false;
                    if (TRACKED.get(targetEntry.current) != targetEntry) {
                        return;
                    }
                    if (error != null || translated == null || translated.trim().isEmpty()) {
                        boolean replaced = access.anytranslation$replaceMessage(
                                targetEntry.current, TextUtils.deepCopy(targetEntry.original));
                        if (replaced) {
                            String reason = error != null ? unwrapErrorMessage(error) : "Empty result";
                            TextUtils.addPrefixedMessage(client, LocalizedMessages.error(targetLang, reason));
                        }
                        return;
                    }

                    Text translatedComp = buildTranslatedMessage(
                            translated, segments, split, trimOffset, trimmedLength);
                    targetEntry.translated = translatedComp;
                    targetEntry.cacheKeySignature = signature;
                    targetEntry.showingTranslated = true;
                    access.anytranslation$replaceMessage(
                            targetEntry.current, TextUtils.deepCopy(translatedComp));
                }));

        return true;
    }

    private static Text buildTranslatedMessage(
            String translated,
            List<StyledSegment> segments,
            SplitChat split,
            int trimOffset,
            int trimmedLen
    ) {
        int prefixLen = split.prefix().length();
        List<StyledSegment> leadingSegs = trimOffset > 0
                ? TextUtils.sliceSegments(segments, 0, trimOffset)
                : Collections.<StyledSegment>emptyList();
        List<StyledSegment> prefixSegs = prefixLen > 0
                ? TextUtils.sliceSegments(segments, trimOffset, trimOffset + prefixLen)
                : Collections.<StyledSegment>emptyList();
        List<StyledSegment> bodySegs = TextUtils.sliceSegments(
                segments, trimOffset + prefixLen, trimOffset + trimmedLen);

        LiteralText line = new LiteralText("");
        if (!leadingSegs.isEmpty()) {
            line.append(TextUtils.buildText(leadingSegs));
        }
        if (!prefixSegs.isEmpty()) {
            line.append(TextUtils.buildText(prefixSegs));
        }
        line.append(applyBodyStyles(translated, bodySegs));
        line.append(new LiteralText(" ⇄").setStyle(new Style().setColor(Formatting.DARK_GRAY)));
        return line;
    }

    private static Text applyBodyStyles(String translated, List<StyledSegment> bodySegs) {
        if (bodySegs.isEmpty()) {
            return new LiteralText(translated);
        }
        List<StyleState> styles = new ArrayList<>();
        Map<StyleState, Integer> styleIds = new HashMap<>();
        List<StyledRun> runs = new ArrayList<>(bodySegs.size());
        for (StyledSegment seg : bodySegs) {
            Integer existing = styleIds.get(seg.style());
            int id;
            if (existing == null) {
                id = styles.size();
                styles.add(seg.style());
                styleIds.put(seg.style(), id);
            } else {
                id = existing;
            }
            runs.add(new StyledRun(seg.text(), id));
        }

        int baseId = StyledText.dominantStyleId(runs);
        List<AccentSpan> accents = StyledText.extractAccents(runs, baseId);
        List<StyledRun> styled = StyledText.applyAccents(translated, baseId, accents);

        List<StyledSegment> result = new ArrayList<>(styled.size());
        for (StyledRun run : styled) {
            result.add(new StyledSegment(run.text(), styles.get(run.styleId())));
        }
        return TextUtils.buildText(result);
    }

    private static String joinSegments(List<StyledSegment> segments) {
        StringBuilder sb = new StringBuilder();
        for (StyledSegment seg : segments) {
            sb.append(seg.text());
        }
        return sb.toString();
    }

    private static int leadingTrimLength(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) <= ' ') {
            i++;
        }
        return i;
    }

    private static String unwrapErrorMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return (msg == null || msg.trim().isEmpty()) ? cause.getClass().getSimpleName() : msg;
    }
}
