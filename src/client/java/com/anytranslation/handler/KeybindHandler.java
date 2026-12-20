package com.anytranslation.handler;

import com.anytranslation.config.ModConfig;
import com.anytranslation.gui.ConfigScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;

public final class KeybindHandler {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("anytranslation", "general"));

    private static KeyMapping translateKey;
    private static KeyMapping openConfigKey;

    private static boolean openConfigNextTick = false;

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
                ModConfig config = ModConfig.get();
                if (!config.enabled || !translateKey.matches(event)) return;

                if (s instanceof ChatScreen) {
                    if (!config.chatEnabled) return;
                    // Allow non-typing keys (such as Left Alt) even while the chat input box is focused.
                    if (s.getFocused() instanceof EditBox box && !box.getValue().isEmpty() && isTypingKey(event)) {
                        return;
                    }
                    ChatTranslationHandler.handleKeyPressAtCursor(client);
                    return;
                }

                if (!config.tooltipEnabled) return;
                if (s.getFocused() instanceof EditBox) return;
                TooltipTranslationHandler.requestTrigger();
            });

            ScreenEvents.remove(screen).register(s -> TooltipTranslationHandler.reset());
        });

        ClientTickEvents.END_CLIENT_TICK.register(KeybindHandler::onTick);
    }

    private static boolean isTypingKey(KeyEvent event) {
        int key = event.key();
        return key >= InputConstants.KEY_SPACE && key <= InputConstants.KEY_GRAVE;
    }

    private static void onTick(Minecraft client) {
        if (openConfigNextTick) {
            openConfigNextTick = false;
            client.gui.setScreen(new ConfigScreen(client.gui.screen()));
            return;
        }

        while (openConfigKey.consumeClick()) {
            client.gui.setScreen(new ConfigScreen(client.gui.screen()));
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
