package com.anytranslation.mixin;

import com.anytranslation.handler.KeybindHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class ScreenMixin {
    @Shadow
    protected Minecraft minecraft;

    @Inject(method = "handleKeyboard", at = @At("TAIL"))
    private void anytranslation$onHandleKeyboard(CallbackInfo ci) {
        KeybindHandler.onScreenKeyEvent(
                minecraft,
                (Screen) (Object) this,
                Keyboard.getEventKey(),
                Keyboard.getEventKeyState(),
                Keyboard.isRepeatEvent()
        );
    }

    @Inject(method = "handleMouse", at = @At("TAIL"))
    private void anytranslation$onHandleMouse(CallbackInfo ci) {
        KeybindHandler.onScreenMouseEvent(
                minecraft,
                (Screen) (Object) this,
                Mouse.getEventButton(),
                Mouse.getEventButtonState()
        );
    }
}
