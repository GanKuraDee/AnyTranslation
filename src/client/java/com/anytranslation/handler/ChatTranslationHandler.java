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
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class ChatTranslationHandler {
    private static final int MAX_STORED_MESSAGES = 250;
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final Map<Integer, StoredMessage> RECENT_MESSAGES = Collections.synchronizedMap(
            new LinkedHashMap<>(128, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Integer, StoredMessage> eldest) {
                    return size() > MAX_STORED_MESSAGES;
                }
            }
    );

    private record StoredMessage(String plain, List<StyledSegment> segments) {
    }

    private ChatTranslationHandler() {
    }

    public static void register() {
        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
            ModConfig config = ModConfig.get();
            if (!config.enabled || !config.chatEnabled || overlay) {
                return message;
            }

            List<StyledSegment> segments = ComponentUtils.extractSegments(message);
            String plain = joinSegments(segments).trim();
            if (!shouldAttachButton(plain, config, false)) {
                return message;
            }

            int id = storeMessage(plain, segments);
            return prependTranslateButton(message, id);
        });
    }

    /**
     * Called from {@code ChatComponentMixin} for signed player chat messages so the
     * clickable button stays inline at the start of the row while preserving signatures.
     */
    public static Component attachInlineButtonToPlayerMessage(Component message) {
        if (message == null) return null;
        ModConfig config = ModConfig.get();
        if (!config.enabled || !config.chatEnabled) {
            return message;
        }
        List<StyledSegment> segments = ComponentUtils.extractSegments(message);
        String plain = joinSegments(segments).trim();
        if (!shouldAttachButton(plain, config, true)) {
            return message;
        }
        int id = storeMessage(plain, segments);
        return prependTranslateButton(message, id);
    }

    private static boolean shouldAttachButton(String plain, ModConfig config, boolean knownPlayerMessage) {
        if (plain.length() > config.chatMaxLength) return false;
        if (config.chatTranslatePlayerOnly && !knownPlayerMessage && !ComponentUtils.isChatLineFromPlayer(plain)) {
            return false;
        }
        SplitChat split = ChatTextSplitter.split(plain);
        return !TextFilter.shouldSkip(split.body(), config.targetLang, config.skipSameLanguage);
    }

    private static int storeMessage(String plain, List<StyledSegment> segments) {
        int id = NEXT_ID.getAndIncrement();
        RECENT_MESSAGES.put(id, new StoredMessage(plain, segments));
        return id;
    }

    private static Component prependTranslateButton(Component original, int id) {
        return Component.empty()
                .append(createTranslateButton(id))
                .append(Component.literal(" "))
                .append(ComponentUtils.deepCopy(original));
    }

    private static MutableComponent createTranslateButton(int id) {
        return Component.literal("[")
                .withStyle(style -> style
                        .withColor(ChatFormatting.DARK_GRAY)
                        .withClickEvent(new ClickEvent.RunCommand("/at click " + id))
                        .withHoverEvent(new HoverEvent.ShowText(
                                Component.translatable("hover.anytranslation.click_to_translate"))))
                .append(Component.literal("⇄").withStyle(ChatFormatting.AQUA))
                .append(Component.literal("]").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void translateStoredMessage(Minecraft client, int id) {
        StoredMessage stored = RECENT_MESSAGES.get(id);
        if (stored == null) {
            ComponentUtils.addPrefixedMessage(client,
                    Component.translatable("message.anytranslation.message_expired").getString());
            return;
        }

        ModConfig config = ModConfig.get();
        String fullText = joinSegments(stored.segments());
        int trimOffset = leadingTrimLength(fullText);
        String trimmedPlain = fullText.trim();
        SplitChat split = ChatTextSplitter.split(trimmedPlain);

        TranslationService.get()
                .translateAsync(split.body(), config.sourceLang, config.targetLang)
                .whenComplete((translated, error) -> {
                    if (error != null) {
                        ComponentUtils.addPrefixedMessage(client,
                                Component.translatable("message.anytranslation.error",
                                        unwrapErrorMessage(error)).getString());
                        return;
                    }
                    if (translated == null || translated.isBlank()) return;

                    int prefixLen = split.prefix().length();
                    List<StyledSegment> prefixSegs = prefixLen > 0
                            ? ComponentUtils.sliceSegments(stored.segments(), trimOffset, trimOffset + prefixLen)
                            : List.of();
                    List<StyledSegment> bodySegs = ComponentUtils.sliceSegments(
                            stored.segments(), trimOffset + prefixLen, trimOffset + trimmedPlain.length());

                    MutableComponent line = Component.empty()
                            .append(Component.literal(config.chatPrefix));
                    if (!prefixSegs.isEmpty()) {
                        line.append(ComponentUtils.buildComponent(prefixSegs));
                    }
                    line.append(applyBodyStyles(translated, bodySegs));
                    ComponentUtils.addLocalMessage(client, line);
                });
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
