package com.anytranslation.gui;

import com.anytranslation.config.ModConfig;
import com.anytranslation.config.TooltipDisplayMode;
import com.anytranslation.handler.KeybindHandler;
import com.anytranslation.handler.TooltipTranslationHandler;
import com.anytranslation.translation.TranslationService;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ConfigScreen extends Screen {
    private static final int ROW_H = 22;
    private static final int BTN_W = 152;
    private static final int GAP = 8;

    private final Screen parent;
    private final ModConfig draft;

    private EditBox sourceLangBox;
    private EditBox targetLangBox;
    private EditBox outgoingLangBox;
    private EditBox apiKeyBox;
    private EditBox chatPrefixBox;

    private String statusMessage = "";
    private int statusTicks = 0;

    public ConfigScreen(Screen parent) {
        super(Component.translatable("screen.anytranslation.config.title"));
        this.parent = parent;
        this.draft = ModConfig.get().copy();
    }

    @Override
    protected void init() {
        clearWidgets();

        int centerX = width / 2;
        int leftX = centerX - BTN_W - GAP / 2;
        int rightX = centerX + GAP / 2;
        int y = Math.max(28, (height - 236) / 2);

        // Row 1: Global toggle & Provider
        addRenderableWidget(Button.builder(onOffLabel("screen.anytranslation.enabled", draft.enabled), btn -> {
            draft.enabled = !draft.enabled;
            btn.setMessage(onOffLabel("screen.anytranslation.enabled", draft.enabled));
        }).bounds(leftX, y, BTN_W, 20).build());

        addRenderableWidget(Button.builder(providerLabel(), btn -> {
            draft.provider = draft.provider.next();
            btn.setMessage(providerLabel());
        }).bounds(rightX, y, BTN_W, 20).build());
        y += ROW_H + 4;

        // Row 2: Source / Target / Outgoing Language inputs
        int fullW = BTN_W * 2 + GAP;
        int langW = (fullW - GAP * 2) / 3;
        int l1 = leftX;
        int l2 = leftX + langW + GAP;
        int l3 = leftX + (langW + GAP) * 2;

        y += 10;
        sourceLangBox = new EditBox(font, l1, y, langW, 18, Component.translatable("screen.anytranslation.source_lang"));
        sourceLangBox.setMaxLength(16);
        sourceLangBox.setValue(draft.sourceLang);
        sourceLangBox.setResponder(v -> draft.sourceLang = v);
        addRenderableWidget(sourceLangBox);

        targetLangBox = new EditBox(font, l2, y, langW, 18, Component.translatable("screen.anytranslation.target_lang"));
        targetLangBox.setMaxLength(16);
        targetLangBox.setValue(draft.targetLang);
        targetLangBox.setResponder(v -> draft.targetLang = v);
        addRenderableWidget(targetLangBox);

        outgoingLangBox = new EditBox(font, l3, y, langW, 18, Component.translatable("screen.anytranslation.outgoing_lang"));
        outgoingLangBox.setMaxLength(16);
        outgoingLangBox.setValue(draft.outgoingTargetLang);
        outgoingLangBox.setResponder(v -> draft.outgoingTargetLang = v);
        addRenderableWidget(outgoingLangBox);
        y += 24;

        // Row 3: Chat inline button & Player chat only
        addRenderableWidget(Button.builder(onOffLabel("screen.anytranslation.chat_enabled", draft.chatEnabled), btn -> {
            draft.chatEnabled = !draft.chatEnabled;
            btn.setMessage(onOffLabel("screen.anytranslation.chat_enabled", draft.chatEnabled));
        }).bounds(leftX, y, BTN_W, 20).build());

        addRenderableWidget(Button.builder(onOffLabel("screen.anytranslation.player_only", draft.chatTranslatePlayerOnly), btn -> {
            draft.chatTranslatePlayerOnly = !draft.chatTranslatePlayerOnly;
            btn.setMessage(onOffLabel("screen.anytranslation.player_only", draft.chatTranslatePlayerOnly));
        }).bounds(rightX, y, BTN_W, 20).build());
        y += ROW_H;

        // Row 4: Tooltip translation & Tooltip display mode
        addRenderableWidget(Button.builder(onOffLabel("screen.anytranslation.tooltip_enabled", draft.tooltipEnabled), btn -> {
            draft.tooltipEnabled = !draft.tooltipEnabled;
            btn.setMessage(onOffLabel("screen.anytranslation.tooltip_enabled", draft.tooltipEnabled));
        }).bounds(leftX, y, BTN_W, 20).build());

        addRenderableWidget(Button.builder(tooltipDisplayLabel(), btn -> {
            draft.tooltipDisplayMode = draft.tooltipDisplayMode.next();
            btn.setMessage(tooltipDisplayLabel());
        }).bounds(rightX, y, BTN_W, 20).build());
        y += ROW_H;

        // Row 5: Translate item name & Show key hint
        addRenderableWidget(Button.builder(onOffLabel("screen.anytranslation.tooltip_name", draft.tooltipTranslateName), btn -> {
            draft.tooltipTranslateName = !draft.tooltipTranslateName;
            btn.setMessage(onOffLabel("screen.anytranslation.tooltip_name", draft.tooltipTranslateName));
        }).bounds(leftX, y, BTN_W, 20).build());

        addRenderableWidget(Button.builder(onOffLabel("screen.anytranslation.tooltip_hint", draft.tooltipShowHint), btn -> {
            draft.tooltipShowHint = !draft.tooltipShowHint;
            btn.setMessage(onOffLabel("screen.anytranslation.tooltip_hint", draft.tooltipShowHint));
        }).bounds(rightX, y, BTN_W, 20).build());
        y += ROW_H;

        // Row 6: Smart skip (full width button)
        addRenderableWidget(Button.builder(onOffLabel("screen.anytranslation.skip_same_lang", draft.skipSameLanguage), btn -> {
            draft.skipSameLanguage = !draft.skipSameLanguage;
            btn.setMessage(onOffLabel("screen.anytranslation.skip_same_lang", draft.skipSameLanguage));
        }).bounds(leftX, y, fullW, 20).build());
        y += ROW_H + 12;

        // Row 7: DeepL API Key & Chat Prefix
        apiKeyBox = new EditBox(font, leftX, y, BTN_W, 18, Component.translatable("screen.anytranslation.deepl_key"));
        apiKeyBox.setMaxLength(128);
        apiKeyBox.setValue(draft.deeplApiKey);
        apiKeyBox.setResponder(v -> draft.deeplApiKey = v);
        addRenderableWidget(apiKeyBox);

        chatPrefixBox = new EditBox(font, rightX, y, BTN_W, 18, Component.translatable("screen.anytranslation.chat_prefix"));
        chatPrefixBox.setMaxLength(64);
        chatPrefixBox.setValue(draft.chatPrefix);
        chatPrefixBox.setResponder(v -> draft.chatPrefix = v);
        addRenderableWidget(chatPrefixBox);
        y += 28;

        // Row 8: Clear Cache / Cancel / Done
        int actionW = (fullW - GAP * 2) / 3;
        addRenderableWidget(Button.builder(Component.translatable("screen.anytranslation.clear_cache"), btn -> {
            TranslationService.get().clearCache();
            TooltipTranslationHandler.reset();
            statusMessage = Component.translatable("screen.anytranslation.cache_cleared").getString();
            statusTicks = 60;
        }).bounds(leftX, y, actionW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), btn -> onClose())
                .bounds(leftX + actionW + GAP, y, actionW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> saveAndClose())
                .bounds(leftX + (actionW + GAP) * 2, y, actionW, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (statusTicks > 0) {
            statusTicks--;
            if (statusTicks == 0) {
                statusMessage = "";
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int centerX = width / 2;
        int topY = Math.max(28, (height - 236) / 2);

        graphics.centeredText(font, title, centerX, Math.max(10, topY - 18), 0xFFFFFFFF);

        if (sourceLangBox != null) {
            graphics.text(font, Component.translatable("screen.anytranslation.source_lang"),
                    sourceLangBox.getX(), sourceLangBox.getY() - 10, 0xFFBBBBBB, false);
        }
        if (targetLangBox != null) {
            graphics.text(font, Component.translatable("screen.anytranslation.target_lang"),
                    targetLangBox.getX(), targetLangBox.getY() - 10, 0xFFBBBBBB, false);
        }
        if (outgoingLangBox != null) {
            graphics.text(font, Component.translatable("screen.anytranslation.outgoing_lang"),
                    outgoingLangBox.getX(), outgoingLangBox.getY() - 10, 0xFFBBBBBB, false);
        }
        if (apiKeyBox != null) {
            graphics.text(font, Component.translatable("screen.anytranslation.deepl_key"),
                    apiKeyBox.getX(), apiKeyBox.getY() - 10, 0xFFBBBBBB, false);
        }
        if (chatPrefixBox != null) {
            graphics.text(font, Component.translatable("screen.anytranslation.chat_prefix"),
                    chatPrefixBox.getX(), chatPrefixBox.getY() - 10, 0xFFBBBBBB, false);
        }

        if (!statusMessage.isEmpty()) {
            graphics.centeredText(font, Component.literal(statusMessage), centerX, height - 20, 0xFF55FFAA);
        } else {
            String footer = "Key: " + KeybindHandler.getTranslateKeyName()
                    + "  |  Cache: " + TranslationService.get().cacheSize() + " entries";
            graphics.centeredText(font, Component.literal(footer), centerX, height - 20, 0xFF888888);
        }
    }

    private void saveAndClose() {
        draft.sanitize();
        ModConfig target = ModConfig.get();
        target.enabled = draft.enabled;
        target.provider = draft.provider;
        target.sourceLang = draft.sourceLang;
        target.targetLang = draft.targetLang;
        target.outgoingTargetLang = draft.outgoingTargetLang;
        target.deeplApiKey = draft.deeplApiKey;
        target.chatEnabled = draft.chatEnabled;
        target.chatTranslatePlayerOnly = draft.chatTranslatePlayerOnly;
        target.chatPrefix = draft.chatPrefix;
        target.tooltipEnabled = draft.tooltipEnabled;
        target.tooltipDisplayMode = draft.tooltipDisplayMode;
        target.tooltipTranslateName = draft.tooltipTranslateName;
        target.tooltipShowHint = draft.tooltipShowHint;
        target.skipSameLanguage = draft.skipSameLanguage;
        TooltipTranslationHandler.reset();
        ModConfig.save();
        onClose();
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    private static Component onOffLabel(String key, boolean value) {
        return Component.translatable(key).append(": ").append(value ? "ON" : "OFF");
    }

    private Component providerLabel() {
        return Component.translatable("screen.anytranslation.provider")
                .append(": ")
                .append(draft.provider.displayName());
    }

    private Component tooltipDisplayLabel() {
        TooltipDisplayMode mode = draft.tooltipDisplayMode;
        return Component.translatable("screen.anytranslation.tooltip_display")
                .append(": ")
                .append(mode.id());
    }
}
