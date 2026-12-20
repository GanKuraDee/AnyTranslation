package com.anytranslation.mixin;

import com.anytranslation.AnyTranslationClient;
import com.anytranslation.handler.KeybindHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void anytranslation$onTick(CallbackInfo ci) {
        KeybindHandler.onTick((Minecraft) (Object) this);
    }

    @Inject(method = "openScreen", at = @At("HEAD"))
    private void anytranslation$onOpenScreen(Screen screen, CallbackInfo ci) {
        KeybindHandler.onScreenChanged();
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void anytranslation$onStop(CallbackInfo ci) {
        AnyTranslationClient.onClientStop();
    }
}
