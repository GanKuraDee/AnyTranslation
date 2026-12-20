package com.anytranslation.gui;

import com.anytranslation.gui.UiWidgets.ButtonVariant;
import com.anytranslation.gui.UiWidgets.FlatButton;
import com.anytranslation.translation.TargetLanguage;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class TargetLanguageScreen extends Screen {
    private static final int PANEL_MAX_W = 320;
    private static final int PANEL_MAX_H = 264;
    private static final int PAD = 12;
    private static final int ITEM_H = 20;

    private static final class Entry {
        final String code;
        final String label;

        Entry(String code, String label) {
            this.code = code;
            this.label = label;
        }
    }

    private final Screen parent;
    private final Consumer<String> onSelect;
    private String selectedCode;
    private String searchQuery = "";

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private int scrollOffset = 0;
    private int maxScroll = 0;

    private TextFieldWidget searchBox;
    private FlatButton cancelButton;
    private FlatButton doneButton;
    private final List<Entry> entries = new ArrayList<>();

    private long lastClickTimeMs = 0L;
    private String lastClickedCode = null;

    public TargetLanguageScreen(Screen parent, String currentCode, Consumer<String> onSelect) {
        this.parent = parent;
        this.selectedCode = TargetLanguage.normalizeConfigured(currentCode);
        this.onSelect = onSelect;
    }

    @Override
    public void init() {
        Keyboard.enableRepeatEvents(true);

        panelW = Math.min(PANEL_MAX_W, Math.max(220, width - 12));
        panelH = Math.min(PANEL_MAX_H, Math.max(120, height - 8));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        int innerX = panelX + PAD;
        int innerW = panelW - PAD * 2;

        searchBox = new TextFieldWidget(0, textRenderer, innerX, panelY + 34, innerW, 18);
        searchBox.setText(searchQuery);

        listX = innerX;
        listY = panelY + 58;
        int footerDividerY = panelY + panelH - 36;
        listW = innerW;
        listH = Math.max(36, footerDividerY - listY - 6);

        int btnGap = 6;
        int doneW = 86;
        int cancelW = 78;
        int footerY = panelY + panelH - 28;

        cancelButton = new FlatButton(
                panelX + panelW - PAD - doneW - btnGap - cancelW, footerY, cancelW, 20,
                I18n.translate("gui.cancel"),
                ButtonVariant.SECONDARY,
                () -> minecraft.openScreen(parent)
        );
        doneButton = new FlatButton(
                panelX + panelW - PAD - doneW, footerY, doneW, 20,
                I18n.translate("gui.done"),
                ButtonVariant.PRIMARY,
                this::confirmAndClose
        );

        refreshEntries(searchQuery, true);
    }

    private void refreshEntries(String query, boolean centerOnSelected) {
        entries.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        int selectedIdx = -1;

        String mcResolved = TargetLanguage.getMinecraftTargetLang();
        String mcResolvedName = TargetLanguage.displayNameForCode(mcResolved);
        String mcLabel = I18n.translate(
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
                || mcLabel.toLowerCase(Locale.ROOT).contains(q)) {
            if (TargetLanguage.isMinecraftDefault(selectedCode)) {
                selectedIdx = entries.size();
            }
            entries.add(new Entry(TargetLanguage.MINECRAFT_DEFAULT, mcLabel));
        }

        boolean foundSelectedInList = TargetLanguage.isMinecraftDefault(selectedCode);
        for (TargetLanguage.Option opt : TargetLanguage.OPTIONS) {
            if (opt.code().equalsIgnoreCase(selectedCode)) {
                foundSelectedInList = true;
            }
            if (!opt.matchesQuery(q)) continue;
            if (opt.code().equalsIgnoreCase(selectedCode)) {
                selectedIdx = entries.size();
            }
            entries.add(new Entry(opt.code(), opt.label()));
        }

        if (!foundSelectedInList && !selectedCode.trim().isEmpty()) {
            if (q.isEmpty() || selectedCode.toLowerCase(Locale.ROOT).contains(q)) {
                selectedIdx = entries.size();
                entries.add(new Entry(selectedCode, selectedCode));
            }
        }

        int totalH = entries.size() * ITEM_H;
        maxScroll = Math.max(0, totalH - listH);
        if (centerOnSelected && selectedIdx >= 0) {
            int targetCenter = selectedIdx * ITEM_H - (listH - ITEM_H) / 2;
            scrollOffset = Math.max(0, Math.min(maxScroll, targetCenter));
        } else {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        }
    }

    @Override
    public void removed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void tick() {
        if (searchBox != null) {
            searchBox.tick();
        }
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && maxScroll > 0) {
            int delta = wheel > 0 ? -ITEM_H : ITEM_H;
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + delta));
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (cancelButton != null && cancelButton.mouseClicked(minecraft, mouseX, mouseY, button)) return;
        if (doneButton != null && doneButton.mouseClicked(minecraft, mouseX, mouseY, button)) return;

        if (searchBox != null) {
            searchBox.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0 && mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + listH) {
            int idx = (mouseY - listY + scrollOffset) / ITEM_H;
            if (idx >= 0 && idx < entries.size()) {
                Entry clicked = entries.get(idx);
                UiWidgets.playClickSound(minecraft);
                long now = System.currentTimeMillis();
                boolean doubleClick = clicked.code.equalsIgnoreCase(lastClickedCode) && (now - lastClickTimeMs) < 350L;
                lastClickedCode = clicked.code;
                lastClickTimeMs = now;
                selectedCode = clicked.code;
                if (doubleClick) {
                    confirmAndClose();
                }
            }
        }
    }

    @Override
    protected void keyPressed(char chr, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            minecraft.openScreen(parent);
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            confirmAndClose();
            return;
        }
        if (searchBox != null && searchBox.isFocused()) {
            searchBox.keyPressed(chr, keyCode);
            String q = searchBox.getText();
            if (!q.equals(searchQuery)) {
                searchQuery = q;
                refreshEntries(searchQuery, false);
            }
        }
    }

    private void confirmAndClose() {
        onSelect.accept(selectedCode);
        minecraft.openScreen(parent);
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTick) {
        renderBackground();
        UiWidgets.drawCard(panelX, panelY, panelW, panelH, UiWidgets.ACCENT);

        int innerX = panelX + PAD;
        textRenderer.draw(I18n.translate("screen.anytranslation.target_lang.title"),
                innerX, panelY + 11, UiWidgets.TEXT_PRIMARY);

        String resolved = TargetLanguage.resolveTargetLang(selectedCode);
        String badge = TargetLanguage.isMinecraftDefault(selectedCode) ? "MC (" + resolved + ")" : resolved;
        int badgeW = textRenderer.getWidth(badge) + 8;
        int badgeX = panelX + panelW - PAD - badgeW;
        GuiElement.fill(badgeX, panelY + 8, badgeX + badgeW, panelY + 22, 0xFF1A2538);
        UiWidgets.outline(badgeX, panelY + 8, badgeW, 14, 0xFF283A56);
        textRenderer.draw(badge, badgeX + 4, panelY + 11, UiWidgets.TEXT_ACCENT);

        UiWidgets.horizontalLine(panelX + 1, panelX + panelW - 2, panelY + 28, UiWidgets.DIVIDER);
        UiWidgets.horizontalLine(panelX + 1, panelX + panelW - 2, panelY + panelH - 36, UiWidgets.DIVIDER);

        if (searchBox != null) {
            searchBox.render();
            if (searchBox.getText().isEmpty() && !searchBox.isFocused()) {
                textRenderer.draw(I18n.translate("screen.anytranslation.target_lang.search"),
                        searchBox.x + 5, searchBox.y + 5, UiWidgets.TEXT_MUTED);
            }
        }

        // List container
        GuiElement.fill(listX, listY, listX + listW, listY + listH, 0x8A0A0E16);
        UiWidgets.outline(listX, listY, listW, listH, UiWidgets.ROW_BORDER);

        UiWidgets.enableScissor(minecraft, listX + 1, listY + 1, Math.max(0, listW - 2), Math.max(0, listH - 2));

        int rowW = listW - (maxScroll > 0 ? 8 : 2);
        for (int i = 0; i < entries.size(); i++) {
            int rowY = listY + i * ITEM_H - scrollOffset;
            if (rowY + ITEM_H < listY || rowY > listY + listH) continue;

            Entry entry = entries.get(i);
            boolean isSelected = entry.code.equalsIgnoreCase(selectedCode);
            boolean hovered = mouseX >= listX && mouseX < listX + rowW
                    && mouseY >= Math.max(listY, rowY) && mouseY < Math.min(listY + listH, rowY + ITEM_H);

            if (isSelected) {
                GuiElement.fill(listX + 1, rowY, listX + 1 + rowW, rowY + ITEM_H, 0xCC162E47);
                GuiElement.fill(listX + 1, rowY, listX + 3, rowY + ITEM_H, UiWidgets.ACCENT);
            } else if (hovered) {
                GuiElement.fill(listX + 1, rowY, listX + 1 + rowW, rowY + ITEM_H, 0x881F2A3D);
            }

            int textY = rowY + (ITEM_H - textRenderer.fontHeight) / 2 + 1;
            int color = isSelected ? 0xFFFFFFFF : (hovered ? UiWidgets.TEXT_PRIMARY : 0xFFCBD5E1);
            String text = UiWidgets.ellipsize(textRenderer, entry.label, rowW - 22);
            textRenderer.draw(text, listX + 9, textY, color);

            if (isSelected) {
                String check = "*";
                textRenderer.draw(check, listX + rowW - textRenderer.getWidth(check) - 5, textY, UiWidgets.ACCENT);
            }
        }

        if (maxScroll > 0) {
            int trackX = listX + listW - 5;
            int trackTop = listY + 3;
            int trackBottom = listY + listH - 3;
            int trackH = Math.max(12, trackBottom - trackTop);
            GuiElement.fill(trackX, trackTop, trackX + 3, trackBottom, 0xFF1A2333);

            int totalH = entries.size() * ITEM_H;
            int thumbH = Math.max(16, (int) ((long) trackH * listH / totalH));
            int thumbTravel = Math.max(1, trackH - thumbH);
            int thumbY = trackTop + (int) ((long) scrollOffset * thumbTravel / maxScroll);
            GuiElement.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, UiWidgets.ACCENT);
        }

        UiWidgets.disableScissor();

        if (cancelButton != null) cancelButton.render(textRenderer, mouseX, mouseY);
        if (doneButton != null) doneButton.render(textRenderer, mouseX, mouseY);
    }
}
