package com.anytranslation.handler;

import com.anytranslation.config.ModConfig;
import com.anytranslation.translation.ChatTextSplitter;
import com.anytranslation.translation.ChatTextSplitter.SplitChat;
import com.anytranslation.translation.StyledText;
import com.anytranslation.translation.StyledText.AccentSpan;
import com.anytranslation.translation.StyledText.StyledRun;
import com.anytranslation.translation.TextFilter;
import com.anytranslation.translation.TranslationService;
import com.anytranslation.util.ComponentUtils;
import com.anytranslation.util.ComponentUtils.StyledSegment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class ChatTranslationHandler {
    private static final Map<GuiMessage, ChatEntry> TRACKED =
            Collections.synchronizedMap(new IdentityHashMap<>());

    private static final class ChatEntry {
        GuiMessage current;
        final Component original;
        Component translated;
        String cacheKeySignature;
        boolean showingTranslated;
        boolean translating;

        ChatEntry(GuiMessage current, Component original) {
            this.current = current;
            this.original = original;
        }
    }

    private ChatTranslationHandler() {
    }

    public static void register() {
        // Chat translation is triggered on demand by hovering a chat message and pressing the translate key.
    }

    public static void rebindMessage(GuiMessage oldMsg, GuiMessage newMsg) {
        ChatEntry entry = TRACKED.remove(oldMsg);
        if (entry != null) {
            entry.current = newMsg;
            TRACKED.put(newMsg, entry);
        }
    }

    public static void clearTrackedMessages() {
        TRACKED.clear();
    }

    public static boolean handleKeyPressAtCursor(Minecraft client) {
        if (client == null || client.gui == null || client.gui.hud == null) return false;
        ModConfig config = ModConfig.get();
        if (!config.enabled || !config.chatEnabled) return false;

        ChatComponent chat = client.gui.hud.getChat();
        if (!(chat instanceof ChatTranslationAccess access)) return false;

        double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
        double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
        GuiMessage hovered = access.anytranslation$getMessageAt(mouseX, mouseY);
        if (hovered == null) return false;

        ChatEntry entry = TRACKED.get(hovered);
        if (entry == null) {
            entry = new ChatEntry(hovered, ComponentUtils.deepCopy(hovered.content()));
            TRACKED.put(hovered, entry);
        }

        if (entry.translating) {
            return true;
        }

        // Toggle back to the original message when pressing the key on a translated line.
        if (entry.showingTranslated) {
            access.anytranslation$replaceMessage(entry.current, ComponentUtils.deepCopy(entry.original));
            entry.showingTranslated = false;
            return true;
        }

        String signature = config.provider.id() + "|" + config.sourceLang + "|" + config.targetLang;
        if (entry.translated != null && signature.equals(entry.cacheKeySignature)) {
            access.anytranslation$replaceMessage(entry.current, ComponentUtils.deepCopy(entry.translated));
            entry.showingTranslated = true;
            return true;
        }

        List<StyledSegment> segments = ComponentUtils.extractSegments(entry.original);
        String fullText = joinSegments(segments);
        int trimOffset = leadingTrimLength(fullText);
        String trimmedPlain = fullText.trim();
        if (trimmedPlain.isEmpty()) return false;

        SplitChat split = ChatTextSplitter.split(trimmedPlain);
        String body = split.body();
        if (TextFilter.shouldSkip(body, config.targetLang, config.skipSameLanguage)) {
            return false;
        }

        TranslationService service = TranslationService.get();
        String sourceLang = config.sourceLang;
        String targetLang = config.targetLang;

        // If already cached, swap immediately with no network request.
        String cached = service.getCached(body, sourceLang, targetLang);
        if (cached != null && !cached.isBlank()) {
            Component translatedComp = buildTranslatedMessage(cached, segments, split, trimOffset, trimmedPlain.length());
            entry.translated = translatedComp;
            entry.cacheKeySignature = signature;
            entry.showingTranslated = true;
            access.anytranslation$replaceMessage(entry.current, ComponentUtils.deepCopy(translatedComp));
            return true;
        }

        // Allow explicit manual retry immediately on keypress.
        service.clearCooldownsFor(List.of(body), sourceLang, targetLang);

        entry.translating = true;
        Component loadingComp = ComponentUtils.deepCopy(entry.original)
                .append(Component.literal(" "))
                .append(Component.translatable("tooltip.anytranslation.translating")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        access.anytranslation$replaceMessage(entry.current, loadingComp);

        final ChatEntry targetEntry = entry;
        final String targetSignature = signature;
        final int trimmedLength = trimmedPlain.length();

        service.translateAsync(body, sourceLang, targetLang)
                .whenComplete((translated, error) -> client.execute(() -> {
                    targetEntry.translating = false;
                    if (error != null || translated == null || translated.isBlank()) {
                        access.anytranslation$replaceMessage(
                                targetEntry.current, ComponentUtils.deepCopy(targetEntry.original));
                        String reason = error != null ? unwrapErrorMessage(error) : "Empty result";
                        ComponentUtils.addPrefixedMessage(client,
                                Component.translatable("message.anytranslation.error", reason).getString());
                        return;
                    }

                    Component translatedComp = buildTranslatedMessage(
                            translated, segments, split, trimOffset, trimmedLength);
                    targetEntry.translated = translatedComp;
                    targetEntry.cacheKeySignature = targetSignature;
                    targetEntry.showingTranslated = true;
                    access.anytranslation$replaceMessage(
                            targetEntry.current, ComponentUtils.deepCopy(translatedComp));
                }));

        return true;
    }

    private static Component buildTranslatedMessage(
            String translated,
            List<StyledSegment> segments,
            SplitChat split,
            int trimOffset,
            int trimmedLen
    ) {
        int prefixLen = split.prefix().length();
        List<StyledSegment> prefixSegs = prefixLen > 0
                ? ComponentUtils.sliceSegments(segments, trimOffset, trimOffset + prefixLen)
                : List.of();
        List<StyledSegment> bodySegs = ComponentUtils.sliceSegments(
                segments, trimOffset + prefixLen, trimOffset + trimmedLen);

        MutableComponent line = Component.empty();
        if (!prefixSegs.isEmpty()) {
            line.append(ComponentUtils.buildComponent(prefixSegs));
        }
        line.append(applyBodyStyles(translated, bodySegs));
        line.append(Component.literal(" ⇄").withStyle(ChatFormatting.DARK_GRAY));
        return line;
    }

    private static MutableComponent applyBodyStyles(String translated, List<StyledSegment> bodySegs) {
        if (bodySegs.isEmpty()) {
            return Component.literal(translated);
        }
        List<Style> styles = new ArrayList<>();
        Map<Style, Integer> styleIds = new HashMap<>();
        List<StyledRun> runs = new ArrayList<>(bodySegs.size());
        for (StyledSegment seg : bodySegs) {
            int id = styleIds.computeIfAbsent(seg.style(), s -> {
                int idx = styles.size();
                styles.add(s);
                return idx;
            });
            runs.add(new StyledRun(seg.text(), id));
        }

        int baseId = StyledText.dominantStyleId(runs);
        List<AccentSpan> accents = StyledText.extractAccents(runs, baseId);
        List<StyledRun> styled = StyledText.applyAccents(translated, baseId, accents);

        List<StyledSegment> result = new ArrayList<>(styled.size());
        for (StyledRun run : styled) {
            result.add(new StyledSegment(run.text(), styles.get(run.styleId())));
        }
        return ComponentUtils.buildComponent(result);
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

    public static void translateTextPreview(Minecraft client, String text) {
        ModConfig config = ModConfig.get();
        TranslationService.get()
                .translateAsync(text, config.sourceLang, config.targetLang)
                .whenComplete((translated, error) -> {
                    if (error != null) {
                        ComponentUtils.addPrefixedMessage(client,
                                Component.translatable("message.anytranslation.error",
                                        unwrapErrorMessage(error)).getString());
                        return;
                    }
                    if (translated != null && !translated.isBlank()) {
                        ComponentUtils.addLocalMessage(client, Component.literal(config.chatPrefix + translated));
                    }
                });
    }

    public static void translateAndSend(Minecraft client, String text) {
        ModConfig config = ModConfig.get();
        TranslationService.get()
                .translateAsync(text, "auto", config.outgoingTargetLang)
                .whenComplete((translated, error) -> {
                    if (error != null) {
                        ComponentUtils.addPrefixedMessage(client,
                                Component.translatable("message.anytranslation.error",
                                        unwrapErrorMessage(error)).getString());
                        return;
                    }
                    if (translated == null || translated.isBlank()) return;
                    client.execute(() -> {
                        if (client.player != null) {
                            client.player.connection.sendChat(translated);
                        }
                    });
                });
    }

    private static String unwrapErrorMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return (msg == null || msg.isBlank()) ? cause.getClass().getSimpleName() : msg;
    }
}
