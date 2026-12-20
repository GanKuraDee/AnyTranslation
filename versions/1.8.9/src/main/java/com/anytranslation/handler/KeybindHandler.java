package com.anytranslation.handler;

import com.anytranslation.config.ModConfig;
import com.anytranslation.gui.ConfigScreen;
import com.anytranslation.gui.TargetLanguageScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.ChatScreen;
import net.minecraft.client.options.GameOptions;
import net.minecraft.client.options.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class KeybindHandler {
    private static final String CATEGORY = "key.category.anytranslation.general";

    private static KeyBinding translateKey;
    private static KeyBinding openConfigKey;

    private static boolean openConfigNextTick = false;
    private static boolean translateKeyDown = false;

    private KeybindHandler() {
    }

    public static synchronized void init() {
        if (translateKey == null) {
            translateKey = new KeyBinding("key.anytranslation.tooltip_translate", Keyboard.KEY_LMENU, CATEGORY);
        }
        if (openConfigKey == null) {
            openConfigKey = new KeyBinding("key.anytranslation.open_config", Keyboard.KEY_NONE, CATEGORY);
        }
    }

    public static KeyBinding[] appendKeyBindings(KeyBinding[] existing) {
        init();
        List<KeyBinding> list = new ArrayList<>(Arrays.asList(existing));
        if (!list.contains(translateKey)) {
            list.add(translateKey);
        }
        if (!list.contains(openConfigKey)) {
            list.add(openConfigKey);
        }
        return list.toArray(new KeyBinding[0]);
    }

    public static void onScreenKeyEvent(Minecraft client, Screen screen, int keyCode, boolean pressed, boolean repeat) {
        if (translateKey == null) return;
        int bound = translateKey.getKeyCode();
        if (bound <= 0 || bound != keyCode) return;

        if (!pressed) {
            translateKeyDown = false;
            return;
        }
        if (repeat || translateKeyDown) return;
        translateKeyDown = true;

        handleTranslateTrigger(client, screen, isTypingKey(keyCode));
    }

    public static void onScreenMouseEvent(Minecraft client, Screen screen, int button, boolean pressed) {
        if (translateKey == null || !pressed || button < 0) return;
        int bound = translateKey.getKeyCode();
        if (bound >= 0) return;
        if (bound == button - 100) {
            handleTranslateTrigger(client, screen, false);
        }
    }

    public static void onScreenChanged() {
        translateKeyDown = false;
        TooltipTranslationHandler.reset();
    }

    private static boolean handleTranslateTrigger(Minecraft client, Screen screen, boolean typingKey) {
        ModConfig config = ModConfig.get();
        if (!config.enabled || screen instanceof ConfigScreen || screen instanceof TargetLanguageScreen) {
            return false;
        }

        if (screen instanceof ChatScreen) {
            if (!config.chatEnabled) return false;
            if (typingKey) return false;
            return ChatTranslationHandler.handleKeyPressAtCursor(client);
        }

        if (!config.tooltipEnabled) return false;
        if (typingKey) return false;
        TooltipTranslationHandler.requestTrigger();
        return true;
    }

    private static boolean isTypingKey(int key) {
        if (key == Keyboard.KEY_SPACE
                || key == Keyboard.KEY_RETURN
                || key == Keyboard.KEY_BACK
                || key == Keyboard.KEY_TAB
                || key == Keyboard.KEY_DELETE
                || key == Keyboard.KEY_LEFT
                || key == Keyboard.KEY_RIGHT
                || key == Keyboard.KEY_HOME
                || key == Keyboard.KEY_END) {
            return true;
        }
        // LWJGL 2 printable keys: 1..0, -, =, Q..], A..`, Z../, numpad
        if (key >= Keyboard.KEY_1 && key <= Keyboard.KEY_EQUALS) return true;
        if (key >= Keyboard.KEY_Q && key <= Keyboard.KEY_RBRACKET) return true;
        if (key >= Keyboard.KEY_A && key <= Keyboard.KEY_GRAVE) return true;
        if (key >= Keyboard.KEY_BACKSLASH && key <= Keyboard.KEY_SLASH) return true;
        if (key >= Keyboard.KEY_NUMPAD7 && key <= Keyboard.KEY_DECIMAL) return true;
        return key == Keyboard.KEY_NUMPADENTER || key == Keyboard.KEY_NUMPADEQUALS || key == Keyboard.KEY_DIVIDE;
    }

    private static boolean isTranslateKeyPhysicallyDown() {
        if (translateKey == null) return false;
        int bound = translateKey.getKeyCode();
        if (bound == 0) return false;
        if (bound > 0) {
            return Keyboard.isKeyDown(bound);
        }
        int btn = bound + 100;
        return btn >= 0 && btn < Mouse.getButtonCount() && Mouse.isButtonDown(btn);
    }

    public static void onTick(Minecraft client) {
        if (client == null) return;
        if (!Display.isActive()
                || client.screen == null
                || (translateKeyDown && !isTranslateKeyPhysicallyDown())) {
            translateKeyDown = false;
        }

        if (openConfigNextTick) {
            openConfigNextTick = false;
            if (!(client.screen instanceof ConfigScreen)) {
                client.openScreen(new ConfigScreen(client.screen));
            }
            return;
        }

        if (openConfigKey != null) {
            while (openConfigKey.consumeClick()) {
                if (!(client.screen instanceof ConfigScreen)) {
                    client.openScreen(new ConfigScreen(client.screen));
                }
            }
        }
    }

    public static void scheduleOpenConfig() {
        openConfigNextTick = true;
    }

    public static String getTranslateKeyName() {
        if (translateKey == null) return "LALT";
        String name = GameOptions.getKeyName(translateKey.getKeyCode());
        if ("LMENU".equalsIgnoreCase(name)) return "Left Alt";
        if ("RMENU".equalsIgnoreCase(name)) return "Right Alt";
        return name;
    }
}
