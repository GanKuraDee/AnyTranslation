package com.anytranslation.util;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ComponentUtils {
    private static final Pattern FIRST_COLOR_CODE = Pattern.compile("§([0-9a-fA-F])");

    private ComponentUtils() {
    }

    public record StyledSegment(String text, Style style) {
    }

    public static MutableComponent deepCopy(Component component) {
        MutableComponent copy = component.plainCopy().withStyle(component.getStyle());
        for (Component sibling : component.getSiblings()) {
            copy.append(deepCopy(sibling));
        }
        return copy;
    }

    public static void addLocalMessage(Minecraft client, Component message) {
        if (client == null) return;
        if (!client.isSameThread()) {
            client.execute(() -> addLocalMessage(client, message));
            return;
        }
        if (client.gui != null && client.gui.hud != null && client.gui.hud.getChat() != null) {
            client.gui.hud.getChat().addClientSystemMessage(deepCopy(message));
        }
    }

    public static void addPrefixedMessage(Minecraft client, String text) {
        MutableComponent msg = Component.empty()
                .append(Component.literal("[AnyTranslation] ").withStyle(ChatFormatting.AQUA))
                .append(Component.literal(text).withStyle(ChatFormatting.GRAY));
        addLocalMessage(client, msg);
    }

    /**
     * Parses both Component tree styles and embedded legacy {@code §} formatting codes
     * into flat, merged styled segments with clean plain text.
     */
    public static List<StyledSegment> extractSegments(Component component) {
        List<StyledSegment> segments = new ArrayList<>();
        component.visit((style, text) -> {
            if (text == null || text.isEmpty()) return Optional.empty();
            Style baseStyle = sanitizeStyle(style);
            parseLegacySegments(text, baseStyle, segments);
            return Optional.empty();
        }, Style.EMPTY);
        return mergeAdjacentSegments(segments);
    }

    private static void parseLegacySegments(String text, Style baseStyle, List<StyledSegment> out) {
        Style current = baseStyle;
        StringBuilder buf = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                ChatFormatting fmt = ChatFormatting.getByCode(code);
                if (fmt != null) {
                    if (!buf.isEmpty()) {
                        out.add(new StyledSegment(buf.toString(), current));
                        buf.setLength(0);
                    }
                    if (fmt == ChatFormatting.RESET) {
                        current = Style.EMPTY;
                    } else if (code >= '0' && code <= '9' || code >= 'a' && code <= 'f') {
                        // A legacy color code resets formatting flags, matching Minecraft's renderer.
                        current = Style.EMPTY.withColor(fmt);
                    } else {
                        current = current.applyFormat(fmt);
                    }
                    i++;
                    continue;
                }
            }
            buf.append(c);
        }

        if (!buf.isEmpty()) {
            out.add(new StyledSegment(buf.toString(), current));
        }
    }

    public static List<StyledSegment> mergeAdjacentSegments(List<StyledSegment> segments) {
        List<StyledSegment> merged = new ArrayList<>();
        for (StyledSegment seg : segments) {
            if (seg.text().isEmpty()) continue;
            if (!merged.isEmpty()) {
                StyledSegment last = merged.get(merged.size() - 1);
                if (last.style().equals(seg.style())) {
                    merged.set(merged.size() - 1, new StyledSegment(last.text() + seg.text(), last.style()));
                    continue;
                }
            }
            merged.add(seg);
        }
        return merged;
    }

    public static MutableComponent buildComponent(List<StyledSegment> segments) {
        MutableComponent root = Component.empty();
        for (StyledSegment seg : segments) {
            if (!seg.text().isEmpty()) {
                root.append(Component.literal(seg.text()).withStyle(seg.style()));
            }
        }
        return root;
    }

    /**
     * Slices the first {@code plainCharCount} plain characters from a component's styled segments.
     */
    public static List<StyledSegment> sliceSegments(List<StyledSegment> segments, int start, int end) {
        List<StyledSegment> result = new ArrayList<>();
        int pos = 0;
        for (StyledSegment seg : segments) {
            int segStart = pos;
            int segEnd = pos + seg.text().length();
            pos = segEnd;

            int clipStart = Math.max(segStart, start);
            int clipEnd = Math.min(segEnd, end);
            if (clipStart < clipEnd) {
                result.add(new StyledSegment(
                        seg.text().substring(clipStart - segStart, clipEnd - segStart),
                        seg.style()
                ));
            }
            if (segEnd >= end) break;
        }
        return mergeAdjacentSegments(result);
    }

    public static Style extractPrimaryStyle(Component component) {
        Style[] found = new Style[1];
        component.visit((style, text) -> {
            if (text != null && !text.isBlank()) {
                found[0] = style;
                return Optional.of(Boolean.TRUE);
            }
            return Optional.empty();
        }, Style.EMPTY);

        Style base = found[0] != null ? found[0] : component.getStyle();
        if (base.getColor() == null) {
            String raw = component.getString();
            Matcher matcher = FIRST_COLOR_CODE.matcher(raw);
            if (matcher.find()) {
                ChatFormatting fmt = ChatFormatting.getByCode(matcher.group(1).charAt(0));
                if (fmt != null) {
                    base = base.withColor(fmt);
                }
            }
        }
        return sanitizeStyle(base);
    }

    public static Style sanitizeStyle(Style style) {
        if (style == null) return Style.EMPTY;
        return style.withClickEvent(null).withHoverEvent(null).withInsertion(null);
    }

    public static boolean isChatLineFromPlayer(String plainText) {
        if (plainText == null || plainText.isBlank()) return false;
        if (plainText.startsWith("<") && plainText.indexOf('>') > 1) return true;
        int colonIdx = plainText.indexOf(": ");
        return colonIdx > 0 && colonIdx <= 48;
    }
}
