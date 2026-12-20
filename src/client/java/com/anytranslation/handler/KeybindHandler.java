package com.anytranslation.handler;

import com.anytranslation.config.ModConfig;
import com.anytranslation.gui.ConfigScreen;
import com.anytranslation.gui.TargetLanguageScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;

public final class KeybindHandler {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("anytranslation", "general"));

    private static KeyMapping translateKey;
    private static KeyMapping openConfigKey;

    private static boolean openConfigNextTick = false;
    private static boolean translateKeyDown = false;

    private KeybindHandler() {
    }

    public static void register() {
        translateKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.anytranslation.tooltip_translate",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_LALT,
                CATEGORY
        ));

        openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.anytranslation.open_config",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            ScreenKeyboardEvents.afterKeyPress(screen).register((s, event) -> {
                if (translateKey == null || translateKey.isUnbound()) return;
                if (!translateKey.matches(event)) return;
                // Ignore OS key-repeat events while the translate key is held down.
                if (translateKeyDown) return;
                translateKeyDown = true;

                handleTranslateTrigger(client, s, isTypingKey(event));
            });

            ScreenKeyboardEvents.afterKeyRelease(screen).register((s, event) -> {
                if (translateKey != null && translateKey.matches(event)) {
                    translateKeyDown = false;
                }
            });

            ScreenMouseEvents.afterMouseClick(screen).register((s, event, handled) -> {
                if (translateKey != null && !translateKey.isUnbound() && translateKey.matchesMouse(event)) {
                    if (handleTranslateTrigger(client, s, false)) {
                        return true;
                    }
                }
                return handled;
            });

            ScreenEvents.remove(screen).register(s -> {
                translateKeyDown = false;
                TooltipTranslationHandler.reset();
            });
        });

        ClientTickEvents.END_CLIENT_TICK.register(KeybindHandler::onTick);
    }

    private static boolean handleTranslateTrigger(Minecraft client, Screen screen, boolean typingKey) {
        ModConfig config = ModConfig.get();
        if (!config.enabled || screen instanceof ConfigScreen || screen instanceof TargetLanguageScreen) return false;

        if (screen instanceof ChatScreen) {
            if (!config.chatEnabled) return false;
            if (typingKey && screen.getFocused() instanceof EditBox box && box.canConsumeInput()) {
                return false;
            }
            return ChatTranslationHandler.handleKeyPressAtCursor(client);
        }

        if (!config.tooltipEnabled) return false;
        if (typingKey && screen.getFocused() instanceof EditBox box && box.canConsumeInput()) {
            return false;
        }
        TooltipTranslationHandler.requestTrigger();
        return true;
    }

    private static boolean isTypingKey(KeyEvent event) {
        int key = event.key();
        // MC 26.3 uses SDL3 scancodes (KEY_A=4..KEY_Z=29, KEY_1=30..KEY_0=39, KEY_MINUS=45..KEY_SLASH=56).
        if (key >= InputConstants.KEY_A && key <= InputConstants.KEY_Z) return true;
        if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_0) return true;
        if (key >= InputConstants.KEY_MINUS && key <= InputConstants.KEY_SLASH) return true;
        if (key >= InputConstants.KEY_MULTIPLY && key <= InputConstants.KEY_NUMPADEQUALS) return true;
        return key == InputConstants.KEY_SPACE
                || key == InputConstants.KEY_RETURN
                || key == InputConstants.KEY_BACKSPACE
                || key == InputConstants.KEY_TAB
                || key == InputConstants.KEY_DELETE
                || key == InputConstants.KEY_LEFT
                || key == InputConstants.KEY_RIGHT
                || key == InputConstants.KEY_HOME
                || key == InputConstants.KEY_END
                || key == InputConstants.KEY_NUMPADCOMMA;
    }

    private static boolean isTranslateKeyPhysicallyDown() {
        if (translateKey == null || translateKey.isUnbound()) return false;
        InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(translateKey);
        if (bound.getType() != InputConstants.Type.KEYBOARD) return false;
        int code = bound.getValue();
        return code >= 0 && InputConstants.isKeyDown(code);
    }

    private static void onTick(Minecraft client) {
        if (!client.isWindowActive()
                || client.gui == null
                || client.gui.screen() == null
                || (translateKeyDown && !isTranslateKeyPhysicallyDown())) {
            translateKeyDown = false;
        }

        if (openConfigNextTick) {
            openConfigNextTick = false;
            if (client.gui != null && !(client.gui.screen() instanceof ConfigScreen)) {
                client.gui.setScreen(new ConfigScreen(client.gui.screen()));
            }
            return;
        }

        while (openConfigKey.consumeClick()) {
            if (client.gui != null && !(client.gui.screen() instanceof ConfigScreen)) {
                client.gui.setScreen(new ConfigScreen(client.gui.screen()));
            }
        }
    }

    public static void scheduleOpenConfig() {
        openConfigNextTick = true;
    }

    public static String getTranslateKeyName() {
        if (translateKey == null) return "Left Alt";
        return translateKey.getTranslatedKeyMessage().getString();
    }
}
