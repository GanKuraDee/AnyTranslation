package com.anytranslation.gui;

import com.anytranslation.config.ModConfig;
import com.anytranslation.gui.UiWidgets.ButtonVariant;
import com.anytranslation.gui.UiWidgets.FlatButton;
import com.anytranslation.gui.UiWidgets.MasterToggleButton;
import com.anytranslation.gui.UiWidgets.ToggleRowButton;
import com.anytranslation.gui.UiWidgets.Widget;
import com.anytranslation.handler.KeybindHandler;
import com.anytranslation.handler.TooltipTranslationHandler;
import com.anytranslation.translation.TargetLanguage;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.text.Formatting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.List;

public class ConfigScreen extends Screen {
    private static final int PANEL_MAX_W = 360;
    private static final int PANEL_MIN_W = 220;
    private static final int HEADER_H = 28;
    private static final int FOOTER_H = 32;
    private static final int NATURAL_BODY_H = 186;
    private static final int NATURAL_PANEL_H = HEADER_H + NATURAL_BODY_H + FOOTER_H;
    private static final int PAD = 12;
    private static final int ROW_H = 19;
    private static final int ROW_GAP = 3;

    private static final class BodyWidget {
        final Widget widget;
        final int contentY;

        BodyWidget(Widget widget, int contentY) {
            this.widget = widget;
            this.contentY = contentY;
        }
    }

    private final Screen parent;
    private final List<Widget> pinnedWidgets = new ArrayList<>();
    private final List<BodyWidget> bodyWidgets = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int bodyTop;
    private int bodyBottom;
    private int scrollOffset = 0;
    private int maxScroll = 0;

    private TextFieldWidget sourceLangBox;
    private int sourceLangContentY;
    private FlatButton targetLangButton;

    public ConfigScreen(Screen parent) {
        this.parent = parent;
    }

    private static ModConfig config() {
        return ModConfig.get();
    }

    private static void applyImmediateChange(boolean resetTooltips) {
        if (resetTooltips) {
            TooltipTranslationHandler.reset();
        }
        ModConfig.save();
    }

    @Override
    public void init() {
        Keyboard.enableRepeatEvents(true);
        pinnedWidgets.clear();
        bodyWidgets.clear();

        final ModConfig cfg = config();

        panelW = Math.min(PANEL_MAX_W, Math.max(PANEL_MIN_W, width - 12));
        panelH = Math.min(NATURAL_PANEL_H, Math.max(110, height - 8));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        bodyTop = panelY + HEADER_H;
        bodyBottom = panelY + panelH - FOOTER_H;
        int bodyViewH = Math.max(20, bodyBottom - bodyTop);
        maxScroll = Math.max(0, NATURAL_BODY_H - bodyViewH);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        int innerX = panelX + PAD;
        int innerW = panelW - PAD * 2 - (maxScroll > 0 ? 6 : 0);

        // Pinned Header: Master ON/OFF pill
        int masterW = 48;
        pinnedWidgets.add(new MasterToggleButton(
                panelX + panelW - PAD - masterW,
                panelY + 6,
                masterW,
                16,
                () -> cfg.enabled,
                () -> {
                    cfg.enabled = !cfg.enabled;
                    applyImmediateChange(true);
                }
        ));

        // Scrollable Body: Section 1 (Source -> Target)
        int arrowGap = 16;
        int langColW = (innerW - arrowGap) / 2;
        int rightLangX = innerX + langColW + arrowGap;
        int rightLangW = innerW - langColW - arrowGap;
        sourceLangContentY = 60;

        sourceLangBox = new TextFieldWidget(0, textRenderer, innerX, bodyTop + sourceLangContentY, langColW, ROW_H);
        sourceLangBox.setMaxLength(16);
        sourceLangBox.setText(cfg.sourceLang);

        targetLangButton = new FlatButton(
                rightLangX, bodyTop + sourceLangContentY, rightLangW, ROW_H,
                targetLangButtonLabel(cfg.targetLang),
                ButtonVariant.SELECTOR,
                () -> minecraft.openScreen(new TargetLanguageScreen(
                        this, cfg.targetLang, chosen -> {
                            cfg.targetLang = TargetLanguage.normalizeConfigured(chosen);
                            applyImmediateChange(true);
                        }))
        );
        bodyWidgets.add(new BodyWidget(targetLangButton, sourceLangContentY));

        // Scrollable Body: Section 2 (Options)
        int optContentY = 96;

        bodyWidgets.add(new BodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, innerW, ROW_H,
                I18n.translate("screen.anytranslation.chat_enabled"),
                () -> cfg.chatEnabled,
                () -> !cfg.enabled,
                () -> {
                    cfg.chatEnabled = !cfg.chatEnabled;
                    applyImmediateChange(false);
                }
        ), optContentY));
        optContentY += ROW_H + ROW_GAP;

        bodyWidgets.add(new BodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, innerW, ROW_H,
                I18n.translate("screen.anytranslation.tooltip_enabled"),
                () -> cfg.tooltipEnabled,
                () -> !cfg.enabled,
                () -> {
                    cfg.tooltipEnabled = !cfg.tooltipEnabled;
                    applyImmediateChange(true);
                }
        ), optContentY));
        optContentY += ROW_H + ROW_GAP;

        int subGap = 6;
        int halfW = (innerW - subGap) / 2;
        int rightHalfW = innerW - halfW - subGap;

        bodyWidgets.add(new BodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, halfW, ROW_H,
                I18n.translate("screen.anytranslation.tooltip_name"),
                () -> cfg.tooltipTranslateName,
                () -> !cfg.enabled || !cfg.tooltipEnabled,
                () -> {
                    cfg.tooltipTranslateName = !cfg.tooltipTranslateName;
                    applyImmediateChange(true);
                }
        ), optContentY));

        bodyWidgets.add(new BodyWidget(new ToggleRowButton(
                innerX + halfW + subGap, bodyTop + optContentY, rightHalfW, ROW_H,
                I18n.translate("screen.anytranslation.tooltip_hint"),
                () -> cfg.tooltipShowHint,
                () -> !cfg.enabled || !cfg.tooltipEnabled,
                () -> {
                    cfg.tooltipShowHint = !cfg.tooltipShowHint;
                    applyImmediateChange(false);
                }
        ), optContentY));
        optContentY += ROW_H + ROW_GAP;

        bodyWidgets.add(new BodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, innerW, ROW_H,
                I18n.translate("screen.anytranslation.skip_same_lang"),
                () -> cfg.skipSameLanguage,
                () -> !cfg.enabled,
                () -> {
                    cfg.skipSameLanguage = !cfg.skipSameLanguage;
                    applyImmediateChange(true);
                }
        ), optContentY));

        // Pinned Footer: Single centered Done button
        int footerY = bodyBottom + 6;
        int doneW = Math.min(140, panelW - PAD * 2);
        pinnedWidgets.add(new FlatButton(
                panelX + (panelW - doneW) / 2, footerY, doneW, 20,
                I18n.translate("gui.done"),
                ButtonVariant.PRIMARY,
                this::closeScreen
        ));

        syncBodyPositions();
    }

    private void syncBodyPositions() {
        if (sourceLangBox != null) {
            sourceLangBox.y = bodyTop + sourceLangContentY - scrollOffset;
        }
        for (BodyWidget bw : bodyWidgets) {
            bw.widget.y = bodyTop + bw.contentY - scrollOffset;
        }
    }

    @Override
    public void removed() {
        Keyboard.enableRepeatEvents(false);
        ModConfig.save();
    }

    @Override
    public void tick() {
        if (sourceLangBox != null) {
            sourceLangBox.tick();
        }
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && maxScroll > 0) {
            int delta = wheel > 0 ? -14 : 14;
            int next = Math.max(0, Math.min(maxScroll, scrollOffset + delta));
            if (next != scrollOffset) {
                scrollOffset = next;
                syncBodyPositions();
            }
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        for (Widget w : pinnedWidgets) {
            if (w.mouseClicked(minecraft, mouseX, mouseY, button)) {
                if (sourceLangBox != null) sourceLangBox.setFocused(false);
                return;
            }
        }

        if (mouseY < bodyTop || mouseY >= bodyBottom) {
            if (sourceLangBox != null) sourceLangBox.setFocused(false);
            return;
        }

        if (sourceLangBox != null) {
            sourceLangBox.mouseClicked(mouseX, mouseY, button);
        }
        for (BodyWidget bw : bodyWidgets) {
            if (bw.widget.mouseClicked(minecraft, mouseX, mouseY, button)) {
                return;
            }
        }
    }

    @Override
    protected void keyPressed(char chr, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            closeScreen();
            return;
        }
        if (sourceLangBox != null && sourceLangBox.isFocused()) {
            sourceLangBox.keyPressed(chr, keyCode);
            String v = sourceLangBox.getText();
            config().sourceLang = (v == null || v.trim().isEmpty()) ? "auto" : v.trim();
            TooltipTranslationHandler.reset();
        }
    }

    private void closeScreen() {
        ModConfig.save();
        minecraft.openScreen(parent);
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTick) {
        renderBackground();

        ModConfig cfg = config();
        int accent = cfg.enabled ? UiWidgets.ACCENT : UiWidgets.ACCENT_MUTED;
        UiWidgets.drawCard(panelX, panelY, panelW, panelH, accent);

        int innerX = panelX + PAD;
        int bodyInnerW = panelW - PAD * 2 - (maxScroll > 0 ? 6 : 0);

        // Header title & live translation route badge
        String titleStr = I18n.translate("screen.anytranslation.config.title");
        int titleY = panelY + 10;
        textRenderer.draw(titleStr, innerX, titleY, UiWidgets.TEXT_PRIMARY);

        String srcPreview = (cfg.sourceLang == null || cfg.sourceLang.trim().isEmpty()) ? "auto" : cfg.sourceLang.trim();
        String tgtPreview = TargetLanguage.resolveTargetLang(cfg.targetLang);
        String routeBadge = srcPreview + " -> " + tgtPreview;
        int badgeX = innerX + textRenderer.getWidth(titleStr) + 8;
        int masterLeft = panelX + panelW - PAD - 48 - 8;
        int badgeW = textRenderer.getWidth(routeBadge) + 8;
        if (badgeX + badgeW <= masterLeft) {
            GuiElement.fill(badgeX, panelY + 7, badgeX + badgeW, panelY + 21, 0xFF1A2538);
            UiWidgets.outline(badgeX, panelY + 7, badgeW, 14, 0xFF283A56);
            textRenderer.draw(routeBadge, badgeX + 4, titleY, UiWidgets.TEXT_ACCENT);
        }

        // Dividers
        UiWidgets.horizontalLine(panelX + 1, panelX + panelW - 2, bodyTop, UiWidgets.DIVIDER);
        UiWidgets.horizontalLine(panelX + 1, panelX + panelW - 2, bodyBottom, UiWidgets.DIVIDER);

        // Scrollable body
        UiWidgets.enableScissor(minecraft, panelX + 1, bodyTop + 1, panelW - 2, Math.max(0, bodyBottom - bodyTop - 1));

        int guideY = bodyTop + 6 - scrollOffset;
        int guideH = 28;
        GuiElement.fill(innerX, guideY, innerX + bodyInnerW, guideY + guideH, 0x99122033);
        UiWidgets.outline(innerX, guideY, bodyInnerW, guideH, 0xFF233854);
        GuiElement.fill(innerX, guideY, innerX + 2, guideY + guideH, accent);

        String keyChip = Formatting.AQUA + "[" + KeybindHandler.getTranslateKeyName() + "]" + Formatting.RESET;
        String usageLine = I18n.translate("screen.anytranslation.guide.usage", keyChip);
        int guideTextMaxW = bodyInnerW - 14;
        if (textRenderer.getWidth(usageLine) <= guideTextMaxW) {
            textRenderer.draw(usageLine, innerX + 8, guideY + 4, UiWidgets.TEXT_PRIMARY);
        } else {
            String plainUsage = I18n.translate("screen.anytranslation.guide.usage", "[" + KeybindHandler.getTranslateKeyName() + "]");
            textRenderer.draw(UiWidgets.ellipsize(textRenderer, plainUsage, guideTextMaxW),
                    innerX + 8, guideY + 4, UiWidgets.TEXT_PRIMARY);
        }
        String rebindLine = UiWidgets.ellipsize(
                textRenderer, I18n.translate("screen.anytranslation.guide.rebind"), guideTextMaxW);
        textRenderer.draw(rebindLine, innerX + 8, guideY + 16, UiWidgets.TEXT_SECONDARY);

        // Section 1 header + input labels + arrow
        textRenderer.draw(I18n.translate("screen.anytranslation.section.language"),
                innerX, bodyTop + 40 - scrollOffset, UiWidgets.TEXT_ACCENT);

        if (sourceLangBox != null) {
            textRenderer.draw(I18n.translate("screen.anytranslation.source_lang"),
                    sourceLangBox.x, sourceLangBox.y - 10, UiWidgets.TEXT_SECONDARY);
            sourceLangBox.render();
        }
        if (targetLangButton != null) {
            textRenderer.draw(I18n.translate("screen.anytranslation.target_lang"),
                    targetLangButton.x, targetLangButton.y - 10, UiWidgets.TEXT_SECONDARY);
        }
        if (sourceLangBox != null && targetLangButton != null) {
            int arrowX = (sourceLangBox.x + sourceLangBox.getInnerWidth() + 8 + targetLangButton.x) / 2;
            int arrowY = sourceLangBox.y + (ROW_H - textRenderer.fontHeight) / 2 + 1;
            drawCenteredString(textRenderer, "->", arrowX, arrowY, accent);
        }

        // Section 2 header
        textRenderer.draw(I18n.translate("screen.anytranslation.section.options"),
                innerX, bodyTop + 85 - scrollOffset, UiWidgets.TEXT_ACCENT);

        boolean inBody = mouseY >= bodyTop && mouseY < bodyBottom;
        int bodyMouseX = inBody ? mouseX : -1;
        int bodyMouseY = inBody ? mouseY : -1;
        for (BodyWidget bw : bodyWidgets) {
            bw.widget.render(textRenderer, bodyMouseX, bodyMouseY);
        }

        // Scrollbar
        if (maxScroll > 0) {
            int trackX = panelX + panelW - 7;
            int trackTop = bodyTop + 4;
            int trackBottom = bodyBottom - 4;
            int trackH = Math.max(12, trackBottom - trackTop);
            GuiElement.fill(trackX, trackTop, trackX + 3, trackBottom, 0xFF1A2333);

            int viewH = bodyBottom - bodyTop;
            int thumbH = Math.max(16, (int) ((long) trackH * viewH / NATURAL_BODY_H));
            int thumbTravel = Math.max(1, trackH - thumbH);
            int thumbY = trackTop + (int) ((long) scrollOffset * thumbTravel / maxScroll);
            GuiElement.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, accent);
        }

        UiWidgets.disableScissor();

        for (Widget w : pinnedWidgets) {
            w.render(textRenderer, mouseX, mouseY);
        }
    }

    private static String targetLangButtonLabel(String configured) {
        if (TargetLanguage.isMinecraftDefault(configured)) {
            String resolved = TargetLanguage.getMinecraftTargetLang();
            return I18n.translate("screen.anytranslation.target_lang.minecraft",
                    TargetLanguage.displayNameForCode(resolved));
        }
        TargetLanguage.Option opt = TargetLanguage.findOption(configured);
        return opt != null ? opt.label() : configured;
    }
}
