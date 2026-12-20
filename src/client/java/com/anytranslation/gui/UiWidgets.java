package com.anytranslation.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

/**
 * Shared modern flat UI theme and widgets for AnyTranslation's configuration screens.
 */
final class UiWidgets {
    static final int PANEL_TOP = 0xE6111620;
    static final int PANEL_BOTTOM = 0xED0B0F17;
    static final int PANEL_BORDER = 0xFF283449;
    static final int DIVIDER = 0xFF202A3C;

    static final int ACCENT = 0xFF38BDF8;
    static final int ACCENT_BTN = 0xFF0284C7;
    static final int ACCENT_BTN_HOVER = 0xFF0EA5E9;
    static final int ACCENT_MUTED = 0xFF475569;

    static final int SUCCESS = 0xFF22C55E;
    static final int SUCCESS_DARK = 0xFF15803D;

    static final int ROW_BG = 0xB8182030;
    static final int ROW_BG_HOVER = 0xDB202B3F;
    static final int ROW_BG_DIM = 0x7A121824;
    static final int ROW_BORDER = 0xFF253247;
    static final int ROW_BORDER_HOVER = 0xFF38BDF8;

    static final int SWITCH_OFF_TRACK = 0xFF334155;
    static final int SWITCH_OFF_TRACK_DIM = 0xFF1E293B;
    static final int SWITCH_ON_TRACK = 0xFF0284C7;
    static final int SWITCH_ON_TRACK_DIM = 0xFF1E4E68;

    static final int TEXT_PRIMARY = 0xFFF1F5F9;
    static final int TEXT_SECONDARY = 0xFF94A3B8;
    static final int TEXT_MUTED = 0xFF64748B;
    static final int TEXT_ACCENT = 0xFF7DD3FC;

    private UiWidgets() {
    }

    static void drawCard(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int accentColor) {
        // Subtle outer drop shadow
        graphics.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x55000000);
        // Dark glass gradient body
        graphics.fillGradient(x, y, x + w, y + h, PANEL_TOP, PANEL_BOTTOM);
        // Outer border
        graphics.outline(x, y, w, h, PANEL_BORDER);
        // Top accent bar
        graphics.fill(x + 1, y + 1, x + w - 1, y + 3, accentColor);
    }

    static String ellipsize(Font font, String text, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (font.width(text) <= maxWidth) return text;
        String ellipsis = "...";
        int ellipsisW = font.width(ellipsis);
        if (maxWidth <= ellipsisW) return "";
        return font.plainSubstrByWidth(text, maxWidth - ellipsisW) + ellipsis;
    }

    enum ButtonVariant {
        PRIMARY,
        SECONDARY,
        SELECTOR
    }

    static final class FlatButton extends AbstractButton {
        private final ButtonVariant variant;
        private final Runnable onClick;

        FlatButton(int x, int y, int w, int h, Component message, ButtonVariant variant, Runnable onClick) {
            super(x, y, w, h, message);
            this.variant = variant;
            this.onClick = onClick;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            onClick.run();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            boolean hovered = isHoveredOrFocused();

            int bg;
            int border;
            int textColor;
            if (variant == ButtonVariant.PRIMARY) {
                bg = hovered ? ACCENT_BTN_HOVER : ACCENT_BTN;
                border = hovered ? ACCENT : 0xFF0369A1;
                textColor = 0xFFFFFFFF;
            } else {
                bg = hovered ? ROW_BG_HOVER : ROW_BG;
                border = hovered ? ROW_BORDER_HOVER : ROW_BORDER;
                textColor = hovered ? 0xFFFFFFFF : TEXT_PRIMARY;
            }

            graphics.fill(x, y, x + w, y + h, bg);
            graphics.outline(x, y, w, h, border);

            int textY = y + (h - font.lineHeight) / 2 + 1;
            if (variant == ButtonVariant.SELECTOR) {
                String chevron = "▾";
                int chevronW = font.width(chevron);
                String label = ellipsize(font, getMessage().getString(), w - 16 - chevronW);
                graphics.text(font, label, x + 7, textY, textColor, false);
                graphics.text(font, chevron, x + w - 7 - chevronW, textY, hovered ? ACCENT : TEXT_SECONDARY, false);
            } else {
                String label = ellipsize(font, getMessage().getString(), w - 10);
                graphics.centeredText(font, label, x + w / 2, textY, textColor);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    static final class ToggleRowButton extends AbstractButton {
        private final BooleanSupplier getter;
        private final BooleanSupplier dimmed;
        private final Runnable onToggle;

        ToggleRowButton(
                int x, int y, int w, int h,
                Component label,
                BooleanSupplier getter,
                BooleanSupplier dimmed,
                Runnable onToggle
        ) {
            super(x, y, w, h, label);
            this.getter = getter;
            this.dimmed = dimmed;
            this.onToggle = onToggle;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            onToggle.run();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            boolean on = getter.getAsBoolean();
            boolean isDim = dimmed.getAsBoolean();
            boolean hovered = isHoveredOrFocused();

            int bg = isDim
                    ? (hovered ? ROW_BG : ROW_BG_DIM)
                    : (hovered ? ROW_BG_HOVER : ROW_BG);
            int border = hovered ? ROW_BORDER_HOVER : ROW_BORDER;
            int labelColor = isDim ? TEXT_MUTED : (hovered ? 0xFFFFFFFF : TEXT_PRIMARY);

            graphics.fill(x, y, x + w, y + h, bg);
            graphics.outline(x, y, w, h, border);

            // Toggle switch geometry on right side
            int swW = 26;
            int swH = 12;
            int swX = x + w - swW - 6;
            int swY = y + (h - swH) / 2;

            int trackColor;
            if (on) {
                trackColor = isDim ? SWITCH_ON_TRACK_DIM : SWITCH_ON_TRACK;
            } else {
                trackColor = isDim ? SWITCH_OFF_TRACK_DIM : SWITCH_OFF_TRACK;
            }
            graphics.fill(swX, swY, swX + swW, swY + swH, trackColor);
            graphics.outline(swX, swY, swW, swH, on && !isDim ? ACCENT : 0xFF3E4C63);

            int knobSize = 8;
            int knobX = on ? (swX + swW - knobSize - 2) : (swX + 2);
            int knobY = swY + 2;
            int knobColor = isDim ? 0xFF94A3B8 : 0xFFFFFFFF;
            graphics.fill(knobX, knobY, knobX + knobSize, knobY + knobSize, knobColor);

            // Left-aligned label with ellipsis protection
            int maxLabelW = (swX - 6) - (x + 7);
            String label = ellipsize(font, getMessage().getString(), maxLabelW);
            int textY = y + (h - font.lineHeight) / 2 + 1;
            graphics.text(font, label, x + 7, textY, labelColor, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    static final class MasterToggleButton extends AbstractButton {
        private final BooleanSupplier getter;
        private final Runnable onToggle;

        MasterToggleButton(int x, int y, int w, int h, Component label, BooleanSupplier getter, Runnable onToggle) {
            super(x, y, w, h, label);
            this.getter = getter;
            this.onToggle = onToggle;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            onToggle.run();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            boolean on = getter.getAsBoolean();
            boolean hovered = isHoveredOrFocused();

            int bg = on
                    ? (hovered ? 0xFF16A34A : SUCCESS_DARK)
                    : (hovered ? 0xFF475569 : SWITCH_OFF_TRACK);
            int border = on
                    ? (hovered ? 0xFF4ADE80 : SUCCESS)
                    : (hovered ? 0xFF94A3B8 : 0xFF475569);

            graphics.fill(x, y, x + w, y + h, bg);
            graphics.outline(x, y, w, h, border);

            // Small status dot + ON/OFF label
            String text = on ? "ON" : "OFF";
            int dotSize = 5;
            int contentW = dotSize + 4 + font.width(text);
            int startX = x + (w - contentW) / 2;
            int dotY = y + (h - dotSize) / 2;
            int textY = y + (h - font.lineHeight) / 2 + 1;

            graphics.fill(startX, dotY, startX + dotSize, dotY + dotSize, on ? 0xFFBBF7D0 : 0xFF94A3B8);
            graphics.text(font, text, startX + dotSize + 4, textY, 0xFFFFFFFF, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
