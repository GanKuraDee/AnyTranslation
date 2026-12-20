package com.anytranslation.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.Window;
import net.minecraft.client.sound.instance.SimpleSoundInstance;
import net.minecraft.resource.Identifier;
import org.lwjgl.opengl.GL11;

import java.util.function.BooleanSupplier;

/**
 * Shared modern flat UI theme and widgets for AnyTranslation on Ornithe 1.8.9,
 * matching the Fabric 26.3 / 26.4 design language.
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

    private static final Identifier CLICK_SOUND = new Identifier("gui.button.press");

    private UiWidgets() {
    }

    static void playClickSound(Minecraft mc) {
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.of(CLICK_SOUND, 1.0F));
        }
    }

    static void outline(int x, int y, int w, int h, int color) {
        GuiElement.fill(x, y, x + w, y + 1, color);
        GuiElement.fill(x, y + h - 1, x + w, y + h, color);
        GuiElement.fill(x, y, x + 1, y + h, color);
        GuiElement.fill(x + w - 1, y, x + w, y + h, color);
    }

    static void horizontalLine(int x1, int x2, int y, int color) {
        GuiElement.fill(x1, y, x2 + 1, y + 1, color);
    }

    static void drawCard(int x, int y, int w, int h, int accentColor) {
        GuiElement.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x55000000);
        GuiElement.fill(x, y, x + w, y + h, PANEL_TOP);
        outline(x, y, w, h, PANEL_BORDER);
        GuiElement.fill(x + 1, y + 1, x + w - 1, y + 3, accentColor);
    }

    static void enableScissor(Minecraft mc, int x, int y, int w, int h) {
        Window window = new Window(mc);
        int scale = window.getScale();
        int sx = x * scale;
        int sy = mc.height - (y + h) * scale;
        int sw = Math.max(0, w * scale);
        int sh = Math.max(0, h * scale);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(sx, sy, sw, sh);
    }

    static void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    static String ellipsize(TextRenderer font, String text, int maxWidth) {
        if (text == null || maxWidth <= 0) return "";
        if (font.getWidth(text) <= maxWidth) return text;
        String ellipsis = "...";
        int ellipsisW = font.getWidth(ellipsis);
        if (maxWidth <= ellipsisW) return "";
        return font.trim(text, maxWidth - ellipsisW) + ellipsis;
    }

    enum ButtonVariant {
        PRIMARY,
        SECONDARY,
        SELECTOR
    }

    abstract static class Widget {
        int x;
        int y;
        final int w;
        final int h;

        Widget(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean isMouseOver(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        }

        abstract void render(TextRenderer font, int mouseX, int mouseY);

        abstract boolean mouseClicked(Minecraft mc, int mouseX, int mouseY, int button);
    }

    static final class FlatButton extends Widget {
        private String label;
        private final ButtonVariant variant;
        private final Runnable onClick;

        FlatButton(int x, int y, int w, int h, String label, ButtonVariant variant, Runnable onClick) {
            super(x, y, w, h);
            this.label = label;
            this.variant = variant;
            this.onClick = onClick;
        }

        void setLabel(String label) {
            this.label = label;
        }

        @Override
        void render(TextRenderer font, int mouseX, int mouseY) {
            boolean hovered = isMouseOver(mouseX, mouseY);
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

            GuiElement.fill(x, y, x + w, y + h, bg);
            outline(x, y, w, h, border);

            int textY = y + (h - font.fontHeight) / 2 + 1;
            if (variant == ButtonVariant.SELECTOR) {
                String chevron = "v";
                int chevronW = font.getWidth(chevron);
                String text = ellipsize(font, label, w - 16 - chevronW);
                font.draw(text, x + 7, textY, textColor);
                font.draw(chevron, x + w - 7 - chevronW, textY, hovered ? ACCENT : TEXT_SECONDARY);
            } else {
                String text = ellipsize(font, label, w - 10);
                int textX = x + (w - font.getWidth(text)) / 2;
                font.draw(text, textX, textY, textColor);
            }
        }

        @Override
        boolean mouseClicked(Minecraft mc, int mouseX, int mouseY, int button) {
            if (button == 0 && isMouseOver(mouseX, mouseY)) {
                playClickSound(mc);
                onClick.run();
                return true;
            }
            return false;
        }
    }

    static final class ToggleRowButton extends Widget {
        private final String label;
        private final BooleanSupplier getter;
        private final BooleanSupplier dimmed;
        private final Runnable onToggle;

        ToggleRowButton(
                int x, int y, int w, int h,
                String label,
                BooleanSupplier getter,
                BooleanSupplier dimmed,
                Runnable onToggle
        ) {
            super(x, y, w, h);
            this.label = label;
            this.getter = getter;
            this.dimmed = dimmed;
            this.onToggle = onToggle;
        }

        @Override
        void render(TextRenderer font, int mouseX, int mouseY) {
            boolean on = getter.getAsBoolean();
            boolean isDim = dimmed.getAsBoolean();
            boolean hovered = isMouseOver(mouseX, mouseY);

            int bg = isDim
                    ? (hovered ? ROW_BG : ROW_BG_DIM)
                    : (hovered ? ROW_BG_HOVER : ROW_BG);
            int border = hovered ? ROW_BORDER_HOVER : ROW_BORDER;
            int labelColor = isDim ? TEXT_MUTED : (hovered ? 0xFFFFFFFF : TEXT_PRIMARY);

            GuiElement.fill(x, y, x + w, y + h, bg);
            outline(x, y, w, h, border);

            int swW = 26;
            int swH = 12;
            int swX = x + w - swW - 6;
            int swY = y + (h - swH) / 2;

            int trackColor = on
                    ? (isDim ? SWITCH_ON_TRACK_DIM : SWITCH_ON_TRACK)
                    : (isDim ? SWITCH_OFF_TRACK_DIM : SWITCH_OFF_TRACK);
            GuiElement.fill(swX, swY, swX + swW, swY + swH, trackColor);
            outline(swX, swY, swW, swH, on && !isDim ? ACCENT : 0xFF3E4C63);

            int knobSize = 8;
            int knobX = on ? (swX + swW - knobSize - 2) : (swX + 2);
            int knobY = swY + 2;
            GuiElement.fill(knobX, knobY, knobX + knobSize, knobY + knobSize, isDim ? 0xFF94A3B8 : 0xFFFFFFFF);

            int maxLabelW = (swX - 6) - (x + 7);
            String text = ellipsize(font, label, maxLabelW);
            int textY = y + (h - font.fontHeight) / 2 + 1;
            font.draw(text, x + 7, textY, labelColor);
        }

        @Override
        boolean mouseClicked(Minecraft mc, int mouseX, int mouseY, int button) {
            if (button == 0 && isMouseOver(mouseX, mouseY)) {
                playClickSound(mc);
                onToggle.run();
                return true;
            }
            return false;
        }
    }

    static final class MasterToggleButton extends Widget {
        private final BooleanSupplier getter;
        private final Runnable onToggle;

        MasterToggleButton(int x, int y, int w, int h, BooleanSupplier getter, Runnable onToggle) {
            super(x, y, w, h);
            this.getter = getter;
            this.onToggle = onToggle;
        }

        @Override
        void render(TextRenderer font, int mouseX, int mouseY) {
            boolean on = getter.getAsBoolean();
            boolean hovered = isMouseOver(mouseX, mouseY);

            int bg = on
                    ? (hovered ? 0xFF16A34A : SUCCESS_DARK)
                    : (hovered ? 0xFF475569 : SWITCH_OFF_TRACK);
            int border = on
                    ? (hovered ? 0xFF4ADE80 : SUCCESS)
                    : (hovered ? 0xFF94A3B8 : 0xFF475569);

            GuiElement.fill(x, y, x + w, y + h, bg);
            outline(x, y, w, h, border);

            String text = on ? "ON" : "OFF";
            int dotSize = 5;
            int contentW = dotSize + 4 + font.getWidth(text);
            int startX = x + (w - contentW) / 2;
            int dotY = y + (h - dotSize) / 2;
            int textY = y + (h - font.fontHeight) / 2 + 1;

            GuiElement.fill(startX, dotY, startX + dotSize, dotY + dotSize, on ? 0xFFBBF7D0 : 0xFF94A3B8);
            font.draw(text, startX + dotSize + 4, textY, 0xFFFFFFFF);
        }

        @Override
        boolean mouseClicked(Minecraft mc, int mouseX, int mouseY, int button) {
            if (button == 0 && isMouseOver(mouseX, mouseY)) {
                playClickSound(mc);
                onToggle.run();
                return true;
            }
            return false;
        }
    }
}
