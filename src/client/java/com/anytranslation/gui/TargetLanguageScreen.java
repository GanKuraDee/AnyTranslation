package com.anytranslation.gui;

import com.anytranslation.gui.UiWidgets.ButtonVariant;
import com.anytranslation.gui.UiWidgets.FlatButton;
import com.anytranslation.translation.TargetLanguage;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.Consumer;

public class TargetLanguageScreen extends Screen {
    private static final int PANEL_MAX_W = 320;
    private static final int PANEL_MAX_H = 264;
    private static final int PAD = 12;
    private static final int ITEM_HEIGHT = 20;

    private final Screen parent;
    private final Consumer<String> onSelect;
    private String selectedCode;
    private String searchQuery = "";

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    private EditBox searchBox;
    private LanguageList list;

    public TargetLanguageScreen(Screen parent, String currentCode, Consumer<String> onSelect) {
        super(Component.translatable("screen.anytranslation.target_lang.title"));
        this.parent = parent;
        this.selectedCode = TargetLanguage.normalizeConfigured(currentCode);
        this.onSelect = onSelect;
    }

    @Override
    protected void init() {
        clearWidgets();

        panelW = Math.min(PANEL_MAX_W, Math.max(220, width - 12));
        panelH = Math.min(PANEL_MAX_H, Math.max(120, height - 8));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        int innerX = panelX + PAD;
        int innerW = panelW - PAD * 2;

        searchBox = new EditBox(font, innerX, panelY + 36, innerW, 18,
                Component.translatable("screen.anytranslation.target_lang.search"));
        searchBox.setHint(Component.translatable("screen.anytranslation.target_lang.search")
                .withStyle(ChatFormatting.DARK_GRAY));
        searchBox.setValue(searchQuery);
        searchBox.setResponder(q -> {
            searchQuery = q;
            if (list != null) {
                list.refreshEntries(q);
            }
        });
        addRenderableWidget(searchBox);

        int listY = panelY + 60;
        int footerDividerY = panelY + panelH - 36;
        int listH = Math.max(40, footerDividerY - listY - 6);

        list = new LanguageList(minecraft, innerW, listH, listY, ITEM_HEIGHT);
        list.setX(innerX);
        list.refreshEntries(searchQuery);
        addRenderableWidget(list);

        int btnGap = 6;
        int doneW = 86;
        int cancelW = 78;
        int footerY = panelY + panelH - 28;

        addRenderableWidget(new FlatButton(
                panelX + panelW - PAD - doneW - btnGap - cancelW, footerY, cancelW, 20,
                Component.translatable("gui.cancel"),
                ButtonVariant.SECONDARY,
                this::onClose
        ));

        addRenderableWidget(new FlatButton(
                panelX + panelW - PAD - doneW, footerY, doneW, 20,
                Component.translatable("gui.done"),
                ButtonVariant.PRIMARY,
                this::confirmAndClose
        ));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiWidgets.drawCard(graphics, panelX, panelY, panelW, panelH, UiWidgets.ACCENT);

        int innerX = panelX + PAD;
        graphics.text(font, title, innerX, panelY + 11, UiWidgets.TEXT_PRIMARY, false);

        // Selected language preview badge in top-right header
        String resolved = TargetLanguage.resolveTargetLang(selectedCode);
        String badge = TargetLanguage.isMinecraftDefault(selectedCode) ? "MC (" + resolved + ")" : resolved;
        int badgeW = font.width(badge) + 8;
        int badgeX = panelX + panelW - PAD - badgeW;
        graphics.fill(badgeX, panelY + 8, badgeX + badgeW, panelY + 22, 0xFF1A2538);
        graphics.outline(badgeX, panelY + 8, badgeW, 14, 0xFF283A56);
        graphics.text(font, badge, badgeX + 4, panelY + 11, UiWidgets.TEXT_ACCENT, false);

        // Dividers
        graphics.horizontalLine(panelX + 1, panelX + panelW - 2, panelY + 28, UiWidgets.DIVIDER);
        graphics.horizontalLine(panelX + 1, panelX + panelW - 2, panelY + panelH - 36, UiWidgets.DIVIDER);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void confirmAndClose() {
        if (list != null && list.getSelected() != null) {
            selectedCode = list.getSelected().code;
        }
        onSelect.accept(selectedCode);
        onClose();
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    private final class LanguageList extends ObjectSelectionList<LanguageList.Entry> {
        LanguageList(Minecraft mc, int width, int height, int y, int itemHeight) {
            super(mc, width, height, y, itemHeight);
        }

        void refreshEntries(String query) {
            clearEntries();
            String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            Entry toSelect = null;

            String mcResolved = TargetLanguage.getMinecraftTargetLang();
            String mcResolvedName = TargetLanguage.displayNameForCode(mcResolved);
            Component mcLabel = Component.translatable(
                    "screen.anytranslation.target_lang.minecraft_option",
                    mcResolvedName + " (" + mcResolved + ")"
            );

            if (q.isEmpty()
                    || "minecraft".contains(q)
                    || "auto".contains(q)
                    || "default".contains(q)
                    || "自動".contains(q)
                    || mcResolved.toLowerCase(Locale.ROOT).contains(q)
                    || mcResolvedName.toLowerCase(Locale.ROOT).contains(q)
                    || mcLabel.getString().toLowerCase(Locale.ROOT).contains(q)) {
                Entry mcEntry = new Entry(TargetLanguage.MINECRAFT_DEFAULT, mcLabel);
                addEntry(mcEntry);
                if (TargetLanguage.isMinecraftDefault(selectedCode)) {
                    toSelect = mcEntry;
                }
            }

            boolean foundSelectedInList = TargetLanguage.isMinecraftDefault(selectedCode);
            for (TargetLanguage.Option opt : TargetLanguage.OPTIONS) {
                if (opt.code().equalsIgnoreCase(selectedCode)) {
                    foundSelectedInList = true;
                }
                if (!opt.matchesQuery(q)) continue;
                Entry entry = new Entry(opt.code(), Component.literal(opt.label()));
                addEntry(entry);
                if (opt.code().equalsIgnoreCase(selectedCode)) {
                    toSelect = entry;
                }
            }

            if (!foundSelectedInList && !selectedCode.isBlank()) {
                if (q.isEmpty() || selectedCode.toLowerCase(Locale.ROOT).contains(q)) {
                    Entry custom = new Entry(selectedCode, Component.literal(selectedCode));
                    addEntry(custom);
                    toSelect = custom;
                }
            }

            setSelected(toSelect);
            if (toSelect != null) {
                centerScrollOn(toSelect);
            } else {
                setScrollAmount(0.0);
            }
        }

        @Override
        protected void extractListBackground(GuiGraphicsExtractor graphics) {
            graphics.fill(getX(), getY(), getRight(), getBottom(), 0x8A0A0E16);
            graphics.outline(getX(), getY(), getWidth(), getHeight(), UiWidgets.ROW_BORDER);
        }

        @Override
        protected void extractListSeparators(GuiGraphicsExtractor graphics) {
            // Card border and container outline already frame the list cleanly.
        }

        @Override
        protected int scrollBarX() {
            return getRight() - 6;
        }

        @Override
        public int getRowWidth() {
            return Math.max(120, getWidth() - 14);
        }

        final class Entry extends ObjectSelectionList.Entry<Entry> {
            final String code;
            final Component label;

            Entry(String code, Component label) {
                this.code = code;
                this.label = label;
            }

            @Override
            public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
                boolean isSelected = LanguageList.this.getSelected() == this;
                int x = getContentX();
                int y = getContentY();
                int w = getContentWidth();
                int h = getContentHeight();

                if (isSelected) {
                    graphics.fill(x, y, x + w, y + h, 0xCC162E47);
                    graphics.fill(x, y, x + 2, y + h, UiWidgets.ACCENT);
                } else if (hovered) {
                    graphics.fill(x, y, x + w, y + h, 0x881F2A3D);
                }

                int textY = getContentYMiddle() - font.lineHeight / 2;
                int color = isSelected ? 0xFFFFFFFF : (hovered ? UiWidgets.TEXT_PRIMARY : 0xFFCBD5E1);
                String text = UiWidgets.ellipsize(font, label.getString(), w - 24);
                graphics.text(font, text, x + 8, textY, color, false);

                if (isSelected) {
                    String check = "✓";
                    graphics.text(font, check, x + w - font.width(check) - 6, textY, UiWidgets.ACCENT, false);
                }
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                LanguageList.this.setSelected(this);
                selectedCode = this.code;
                if (doubleClick) {
                    confirmAndClose();
                }
                return true;
            }

            @Override
            public boolean keyPressed(KeyEvent event) {
                if (event.isSelection()) {
                    LanguageList.this.setSelected(this);
                    selectedCode = this.code;
                    confirmAndClose();
                    return true;
                }
                return super.keyPressed(event);
            }

            @Override
            public Component getNarration() {
                return Component.translatable("narrator.select", label);
            }
        }
    }
}
