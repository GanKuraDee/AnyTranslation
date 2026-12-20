package com.anytranslation.util;

import net.minecraft.client.Minecraft;
import net.minecraft.text.Formatting;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class TextUtils {
    private static final Map<Character, Formatting> BY_CODE = buildByCode();

    private TextUtils() {
    }

    private static Map<Character, Formatting> buildByCode() {
        Map<Character, Formatting> map = new HashMap<>();
        for (Formatting fmt : Formatting.values()) {
            String s = fmt.toString();
            if (s != null && s.length() >= 2 && s.charAt(0) == '§') {
                map.put(Character.toLowerCase(s.charAt(1)), fmt);
            }
        }
        return map;
    }

    public static final class StyleState {
        public static final StyleState EMPTY = new StyleState(null, false, false, false, false, false);

        public final Formatting color;
        public final boolean bold;
        public final boolean italic;
        public final boolean underlined;
        public final boolean strikethrough;
        public final boolean obfuscated;

        public StyleState(
                Formatting color,
                boolean bold,
                boolean italic,
                boolean underlined,
                boolean strikethrough,
                boolean obfuscated
        ) {
            this.color = color;
            this.bold = bold;
            this.italic = italic;
            this.underlined = underlined;
            this.strikethrough = strikethrough;
            this.obfuscated = obfuscated;
        }

        public static StyleState fromStyle(Style style, StyleState inherited) {
            if (style == null) return inherited;
            Formatting color = style.getColor() != null ? style.getColor() : inherited.color;
            boolean bold = style.isBold() || inherited.bold;
            boolean italic = style.isItalic() || inherited.italic;
            boolean underlined = style.isUnderlined() || inherited.underlined;
            boolean strikethrough = style.isStrikethrough() || inherited.strikethrough;
            boolean obfuscated = style.isObfuscated() || inherited.obfuscated;
            return new StyleState(color, bold, italic, underlined, strikethrough, obfuscated);
        }

        public StyleState applyFormatting(Formatting fmt) {
            if (fmt == null) return this;
            if (fmt == Formatting.RESET) {
                return EMPTY;
            }
            if (fmt.isColor()) {
                return new StyleState(fmt, false, false, false, false, false);
            }
            switch (fmt) {
                case BOLD:
                    return new StyleState(color, true, italic, underlined, strikethrough, obfuscated);
                case ITALIC:
                    return new StyleState(color, bold, true, underlined, strikethrough, obfuscated);
                case UNDERLINE:
                    return new StyleState(color, bold, italic, true, strikethrough, obfuscated);
                case STRIKETHROUGH:
                    return new StyleState(color, bold, italic, underlined, true, obfuscated);
                case OBFUSCATED:
                    return new StyleState(color, bold, italic, underlined, strikethrough, true);
                default:
                    return this;
            }
        }

        public Style toStyle() {
            Style s = new Style();
            if (color != null) s.setColor(color);
            if (bold) s.setBold(Boolean.TRUE);
            if (italic) s.setItalic(Boolean.TRUE);
            if (underlined) s.setUnderlined(Boolean.TRUE);
            if (strikethrough) s.setStrikethrough(Boolean.TRUE);
            if (obfuscated) s.setObfuscated(Boolean.TRUE);
            return s;
        }

        public String toLegacyPrefix() {
            StringBuilder sb = new StringBuilder();
            if (color != null) {
                sb.append(color.toString());
            } else {
                sb.append(Formatting.RESET.toString());
            }
            if (bold) sb.append(Formatting.BOLD.toString());
            if (italic) sb.append(Formatting.ITALIC.toString());
            if (underlined) sb.append(Formatting.UNDERLINE.toString());
            if (strikethrough) sb.append(Formatting.STRIKETHROUGH.toString());
            if (obfuscated) sb.append(Formatting.OBFUSCATED.toString());
            return sb.toString();
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StyleState)) return false;
            StyleState that = (StyleState) o;
            return bold == that.bold
                    && italic == that.italic
                    && underlined == that.underlined
                    && strikethrough == that.strikethrough
                    && obfuscated == that.obfuscated
                    && color == that.color;
        }

        @Override
        public int hashCode() {
            return Objects.hash(color, bold, italic, underlined, strikethrough, obfuscated);
        }
    }

    public static final class StyledSegment {
        private final String text;
        private final StyleState style;

        public StyledSegment(String text, StyleState style) {
            this.text = text;
            this.style = style == null ? StyleState.EMPTY : style;
        }

        public String text() {
            return text;
        }

        public StyleState style() {
            return style;
        }
    }

    public static Text deepCopy(Text text) {
        return text == null ? new LiteralText("") : text.copy();
    }

    public static void addLocalMessage(final Minecraft client, final Text message) {
        if (client == null || message == null) return;
        if (!client.isOnSameThread()) {
            client.executeTask(() -> addLocalMessage(client, message));
            return;
        }
        if (client.gui != null && client.gui.getChat() != null) {
            client.gui.getChat().addMessage(deepCopy(message));
        }
    }

    public static void addPrefixedMessage(Minecraft client, String text) {
        Text root = new LiteralText("");
        root.append(new LiteralText("[AnyTranslation] ").setStyle(new Style().setColor(Formatting.AQUA)));
        root.append(new LiteralText(text).setStyle(new Style().setColor(Formatting.GRAY)));
        addLocalMessage(client, root);
    }

    public static List<StyledSegment> extractSegments(Text text) {
        List<StyledSegment> segments = new ArrayList<>();
        if (text != null) {
            visitText(text, StyleState.EMPTY, segments);
        }
        return mergeAdjacentSegments(segments);
    }

    private static void visitText(Text component, StyleState parentStyle, List<StyledSegment> out) {
        StyleState effective = StyleState.fromStyle(component.getStyle(), parentStyle);
        String content = component.getContent();
        if (content != null && !content.isEmpty()) {
            parseLegacySegments(content, effective, out);
        }
        for (Text sibling : component.getSiblings()) {
            visitText(sibling, effective, out);
        }
    }

    public static List<StyledSegment> extractSegmentsFromLegacy(String legacyText) {
        List<StyledSegment> segments = new ArrayList<>();
        if (legacyText != null && !legacyText.isEmpty()) {
            parseLegacySegments(legacyText, StyleState.EMPTY, segments);
        }
        return mergeAdjacentSegments(segments);
    }

    private static void parseLegacySegments(String text, StyleState baseStyle, List<StyledSegment> out) {
        StyleState current = baseStyle;
        StringBuilder buf = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                Formatting fmt = BY_CODE.get(code);
                if (fmt != null) {
                    if (buf.length() > 0) {
                        out.add(new StyledSegment(buf.toString(), current));
                        buf.setLength(0);
                    }
                    current = current.applyFormatting(fmt);
                    i++;
                    continue;
                }
            }
            buf.append(c);
        }

        if (buf.length() > 0) {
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

    public static Text buildText(List<StyledSegment> segments) {
        LiteralText root = new LiteralText("");
        for (StyledSegment seg : segments) {
            if (!seg.text().isEmpty()) {
                root.append(new LiteralText(seg.text()).setStyle(seg.style().toStyle()));
            }
        }
        return root;
    }

    public static String buildLegacyString(List<StyledSegment> segments) {
        StringBuilder sb = new StringBuilder();
        StyleState prev = null;
        for (StyledSegment seg : segments) {
            if (seg.text().isEmpty()) continue;
            if (!seg.style().equals(prev)) {
                sb.append(seg.style().toLegacyPrefix());
                prev = seg.style();
            }
            sb.append(seg.text());
        }
        return sb.toString();
    }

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
}
