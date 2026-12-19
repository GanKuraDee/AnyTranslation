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
import net.minecraft.resources.Identifier;

public final class KeybindHandler {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("anytranslation", "general"));

    private static KeyMapping tooltipTranslateKey;
    private static KeyMapping openConfigKey;

    private static boolean openConfigNextTick = false;

    private KeybindHandler() {
    }

    public static void register() {
        tooltipTranslateKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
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
                if (tooltipTranslateKey == null || tooltipTranslateKey.isUnbound()) return;
                if (s.getFocused() instanceof EditBox) return;
                ModConfig config = ModConfig.get();
                if (!config.enabled || !config.tooltipEnabled) return;
                if (tooltipTranslateKey.matches(event)) {
                    TooltipTranslationHandler.requestTrigger();
                }
            });

            ScreenEvents.remove(screen).register(s -> TooltipTranslationHandler.reset());
        });

        ClientTickEvents.END_CLIENT_TICK.register(KeybindHandler::onTick);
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
        if (tooltipTranslateKey == null) return "Left Alt";
        return tooltipTranslateKey.getTranslatedKeyMessage().getString();
    }
}
