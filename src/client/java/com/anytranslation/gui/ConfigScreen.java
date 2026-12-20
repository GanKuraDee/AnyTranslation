package com.anytranslation.gui;

import com.anytranslation.config.ModConfig;
import com.anytranslation.gui.UiWidgets.ButtonVariant;
import com.anytranslation.gui.UiWidgets.FlatButton;
import com.anytranslation.gui.UiWidgets.MasterToggleButton;
import com.anytranslation.gui.UiWidgets.ToggleRowButton;
import com.anytranslation.handler.KeybindHandler;
import com.anytranslation.handler.TooltipTranslationHandler;
import com.anytranslation.translation.TargetLanguage;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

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

    private record BodyWidget(AbstractWidget widget, int contentY) {
    }

    private final Screen parent;

    private final List<AbstractWidget> pinnedWidgets = new ArrayList<>();
    private final List<BodyWidget> bodyWidgets = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int bodyTop;
    private int bodyBottom;
    private int scrollOffset = 0;
    private int maxScroll = 0;

    private EditBox sourceLangBox;
    private FlatButton targetLangButton;

    public ConfigScreen(Screen parent) {
        super(Component.translatable("screen.anytranslation.config.title"));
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
    protected void init() {
        clearWidgets();
        pinnedWidgets.clear();
        bodyWidgets.clear();

        ModConfig cfg = config();

        panelW = Math.min(PANEL_MAX_W, Math.max(PANEL_MIN_W, width - 12));
        panelH = Math.min(NATURAL_PANEL_H, Math.max(110, height - 8));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        bodyTop = panelY + HEADER_H;
        bodyBottom = panelY + panelH - FOOTER_H;
        int bodyViewH = Math.max(20, bodyBottom - bodyTop);
        maxScroll = Math.max(0, NATURAL_BODY_H - bodyViewH);
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);

        int innerX = panelX + PAD;
        int innerW = panelW - PAD * 2 - (maxScroll > 0 ? 6 : 0);

        // Pinned Header: Master ON/OFF pill on right
        int masterW = 48;
        addPinnedWidget(new MasterToggleButton(
                panelX + panelW - PAD - masterW,
                panelY + 6,
                masterW,
                16,
                Component.translatable("screen.anytranslation.enabled"),
                () -> cfg.enabled,
                () -> {
                    cfg.enabled = !cfg.enabled;
                    applyImmediateChange(true);
                }
        ));

        // Scrollable Body: Section 1 (Source -> Target language, placed below guide box)
        int arrowGap = 16;
        int langColW = (innerW - arrowGap) / 2;
        int rightLangX = innerX + langColW + arrowGap;
        int rightLangW = innerW - langColW - arrowGap;
        int langContentY = 60;

        sourceLangBox = new EditBox(font, innerX, bodyTop + langContentY, langColW, ROW_H,
                Component.translatable("screen.anytranslation.source_lang"));
        sourceLangBox.setMaxLength(16);
        sourceLangBox.setValue(cfg.sourceLang);
        sourceLangBox.setResponder(v -> {
            cfg.sourceLang = (v == null || v.isBlank()) ? "auto" : v.trim();
            TooltipTranslationHandler.reset();
        });
        addBodyWidget(sourceLangBox, langContentY);

        targetLangButton = new FlatButton(
                rightLangX, bodyTop + langContentY, rightLangW, ROW_H,
                targetLangButtonLabel(cfg.targetLang),
                ButtonVariant.SELECTOR,
                () -> {
                    if (minecraft != null) {
                        minecraft.gui.setScreen(new TargetLanguageScreen(
                                this, cfg.targetLang, chosen -> {
                                    cfg.targetLang = TargetLanguage.normalizeConfigured(chosen);
                                    applyImmediateChange(true);
                                }));
                    }
                }
        );
        addBodyWidget(targetLangButton, langContentY);

        // Scrollable Body: Section 2 (Translation option toggles)
        int optContentY = 96;

        addBodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, innerW, ROW_H,
                Component.translatable("screen.anytranslation.chat_enabled"),
                () -> cfg.chatEnabled,
                () -> !cfg.enabled,
                () -> {
                    cfg.chatEnabled = !cfg.chatEnabled;
                    applyImmediateChange(false);
                }
        ), optContentY);
        optContentY += ROW_H + ROW_GAP;

        addBodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, innerW, ROW_H,
                Component.translatable("screen.anytranslation.tooltip_enabled"),
                () -> cfg.tooltipEnabled,
                () -> !cfg.enabled,
                () -> {
                    cfg.tooltipEnabled = !cfg.tooltipEnabled;
                    applyImmediateChange(true);
                }
        ), optContentY);
        optContentY += ROW_H + ROW_GAP;

        int subGap = 6;
        int halfW = (innerW - subGap) / 2;
        int rightHalfW = innerW - halfW - subGap;

        addBodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, halfW, ROW_H,
                Component.translatable("screen.anytranslation.tooltip_name"),
                () -> cfg.tooltipTranslateName,
                () -> !cfg.enabled || !cfg.tooltipEnabled,
                () -> {
                    cfg.tooltipTranslateName = !cfg.tooltipTranslateName;
                    applyImmediateChange(true);
                }
        ), optContentY);

        addBodyWidget(new ToggleRowButton(
                innerX + halfW + subGap, bodyTop + optContentY, rightHalfW, ROW_H,
                Component.translatable("screen.anytranslation.tooltip_hint"),
                () -> cfg.tooltipShowHint,
                () -> !cfg.enabled || !cfg.tooltipEnabled,
                () -> {
                    cfg.tooltipShowHint = !cfg.tooltipShowHint;
                    applyImmediateChange(false);
                }
        ), optContentY);
        optContentY += ROW_H + ROW_GAP;

        addBodyWidget(new ToggleRowButton(
                innerX, bodyTop + optContentY, innerW, ROW_H,
                Component.translatable("screen.anytranslation.skip_same_lang"),
                () -> cfg.skipSameLanguage,
                () -> !cfg.enabled,
                () -> {
                    cfg.skipSameLanguage = !cfg.skipSameLanguage;
                    applyImmediateChange(true);
                }
        ), optContentY);

        // Pinned Footer: Single centered Done button
        int footerY = bodyBottom + 6;
        int doneW = Math.min(140, panelW - PAD * 2);

        addPinnedWidget(new FlatButton(
                panelX + (panelW - doneW) / 2, footerY, doneW, 20,
                Component.translatable("gui.done"),
                ButtonVariant.PRIMARY,
                this::onClose
        ));

        syncBodyPositions();
    }

    private <T extends AbstractWidget> T addPinnedWidget(T widget) {
        pinnedWidgets.add(widget);
        return addWidget(widget);
    }

    private <T extends AbstractWidget> T addBodyWidget(T widget, int contentY) {
        bodyWidgets.add(new BodyWidget(widget, contentY));
        return addWidget(widget);
    }

    private void syncBodyPositions() {
        for (BodyWidget bw : bodyWidgets) {
            bw.widget().setY(bodyTop + bw.contentY() - scrollOffset);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll > 0
                && mouseX >= panelX && mouseX <= panelX + panelW
                && mouseY >= bodyTop && mouseY <= bodyBottom) {
            int next = Mth.clamp(scrollOffset - (int) Math.round(scrollY * 14.0), 0, maxScroll);
            if (next != scrollOffset) {
                scrollOffset = next;
                syncBodyPositions();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // Pinned header/footer widgets always take priority
        for (AbstractWidget widget : pinnedWidgets) {
            if (widget.mouseClicked(event, doubleClick)) {
                setFocused(widget);
                return true;
            }
        }
        // Ignore clicks on body widgets outside the visible scrollable viewport
        if (event.y() < bodyTop || event.y() >= bodyBottom) {
            setFocused(null);
            return false;
        }
        for (BodyWidget bw : bodyWidgets) {
            if (bw.widget().mouseClicked(event, doubleClick)) {
                setFocused(bw.widget());
                return true;
            }
        }
        setFocused(null);
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        ModConfig cfg = config();
        int accent = cfg.enabled ? UiWidgets.ACCENT : UiWidgets.ACCENT_MUTED;
        UiWidgets.drawCard(graphics, panelX, panelY, panelW, panelH, accent);

        int innerX = panelX + PAD;
        int bodyInnerW = panelW - PAD * 2 - (maxScroll > 0 ? 6 : 0);

        // Header title & live translation route badge
        int titleY = panelY + 10;
        graphics.text(font, title, innerX, titleY, UiWidgets.TEXT_PRIMARY, false);

        String srcPreview = (cfg.sourceLang == null || cfg.sourceLang.isBlank()) ? "auto" : cfg.sourceLang.trim();
        String tgtPreview = TargetLanguage.resolveTargetLang(cfg.targetLang);
        String routeBadge = srcPreview + " → " + tgtPreview;
        int badgeX = innerX + font.width(title) + 8;
        int masterLeft = panelX + panelW - PAD - 48 - 8;
        int badgeW = font.width(routeBadge) + 8;
        if (badgeX + badgeW <= masterLeft) {
            graphics.fill(badgeX, panelY + 7, badgeX + badgeW, panelY + 21, 0xFF1A2538);
            graphics.outline(badgeX, panelY + 7, badgeW, 14, 0xFF283A56);
            graphics.text(font, routeBadge, badgeX + 4, titleY, UiWidgets.TEXT_ACCENT, false);
        }

        // Header & Footer dividers
        graphics.horizontalLine(panelX + 1, panelX + panelW - 2, bodyTop, UiWidgets.DIVIDER);
        graphics.horizontalLine(panelX + 1, panelX + panelW - 2, bodyBottom, UiWidgets.DIVIDER);

        // Scrollable middle body (clipped cleanly inside [bodyTop, bodyBottom])
        graphics.enableScissor(panelX + 1, bodyTop + 1, panelX + panelW - 1, bodyBottom);

        int guideY = bodyTop + 6 - scrollOffset;
        int guideH = 28;
        graphics.fill(innerX, guideY, innerX + bodyInnerW, guideY + guideH, 0x99122033);
        graphics.outline(innerX, guideY, bodyInnerW, guideH, 0xFF233854);
        graphics.fill(innerX, guideY, innerX + 2, guideY + guideH, accent);

        Component keyChip = Component.literal("[" + KeybindHandler.getTranslateKeyName() + "]")
                .withStyle(ChatFormatting.AQUA);
        Component usageLine = Component.translatable("screen.anytranslation.guide.usage", keyChip);
        int guideTextMaxW = bodyInnerW - 14;
        if (font.width(usageLine) <= guideTextMaxW) {
            graphics.text(font, usageLine, innerX + 8, guideY + 4, UiWidgets.TEXT_PRIMARY, false);
        } else {
            graphics.text(font, UiWidgets.ellipsize(font, usageLine.getString(), guideTextMaxW),
                    innerX + 8, guideY + 4, UiWidgets.TEXT_PRIMARY, false);
        }
        String rebindLine = UiWidgets.ellipsize(
                font,
                Component.translatable("screen.anytranslation.guide.rebind").getString(),
                guideTextMaxW
        );
        graphics.text(font, rebindLine, innerX + 8, guideY + 16, UiWidgets.TEXT_SECONDARY, false);

        // Section 1 header + input labels + center arrow
        graphics.text(font, Component.translatable("screen.anytranslation.section.language"),
                innerX, bodyTop + 40 - scrollOffset, UiWidgets.TEXT_ACCENT, false);

        if (sourceLangBox != null) {
            graphics.text(font, Component.translatable("screen.anytranslation.source_lang"),
                    sourceLangBox.getX(), sourceLangBox.getY() - 10, UiWidgets.TEXT_SECONDARY, false);
        }
        if (targetLangButton != null) {
            graphics.text(font, Component.translatable("screen.anytranslation.target_lang"),
                    targetLangButton.getX(), targetLangButton.getY() - 10, UiWidgets.TEXT_SECONDARY, false);
        }
        if (sourceLangBox != null && targetLangButton != null) {
            int arrowX = (sourceLangBox.getX() + sourceLangBox.getWidth() + targetLangButton.getX()) / 2;
            int arrowY = sourceLangBox.getY() + (sourceLangBox.getHeight() - font.lineHeight) / 2 + 1;
            graphics.centeredText(font, "→", arrowX, arrowY, accent);
        }

        // Section 2 header
        graphics.text(font, Component.translatable("screen.anytranslation.section.options"),
                innerX, bodyTop + 85 - scrollOffset, UiWidgets.TEXT_ACCENT, false);

        // Body widgets (mask hover when pointer is outside scrollable viewport)
        boolean inBody = mouseY >= bodyTop && mouseY < bodyBottom;
        int bodyMouseX = inBody ? mouseX : -1;
        int bodyMouseY = inBody ? mouseY : -1;
        for (BodyWidget bw : bodyWidgets) {
            bw.widget().extractRenderState(graphics, bodyMouseX, bodyMouseY, partialTick);
        }

        // Compact scrollbar when vertical scrolling is active
        if (maxScroll > 0) {
            int trackX = panelX + panelW - 7;
            int trackTop = bodyTop + 4;
            int trackBottom = bodyBottom - 4;
            int trackH = Math.max(12, trackBottom - trackTop);
            graphics.fill(trackX, trackTop, trackX + 3, trackBottom, 0xFF1A2333);

            int viewH = bodyBottom - bodyTop;
            int thumbH = Math.max(16, (int) ((long) trackH * viewH / NATURAL_BODY_H));
            int thumbTravel = Math.max(1, trackH - thumbH);
            int thumbY = trackTop + (int) ((long) scrollOffset * thumbTravel / maxScroll);
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, accent);
        }

        graphics.disableScissor();

        // Render pinned header/footer widgets cleanly on top
        for (AbstractWidget widget : pinnedWidgets) {
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void onClose() {
        ModConfig.save();
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    private static Component targetLangButtonLabel(String configured) {
        if (TargetLanguage.isMinecraftDefault(configured)) {
            String resolved = TargetLanguage.getMinecraftTargetLang();
            return Component.translatable("screen.anytranslation.target_lang.minecraft",
                    TargetLanguage.displayNameForCode(resolved));
        }
        TargetLanguage.Option opt = TargetLanguage.findOption(configured);
        return Component.literal(opt != null ? opt.label() : configured);
    }
}
