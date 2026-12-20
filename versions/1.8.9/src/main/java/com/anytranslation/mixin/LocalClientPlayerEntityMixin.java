package com.anytranslation.mixin;

import com.anytranslation.handler.KeybindHandler;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalClientPlayerEntity.class)
public class LocalClientPlayerEntityMixin {
    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void anytranslation$onSendChat(String message, CallbackInfo ci) {
        if (message != null && message.trim().equalsIgnoreCase("/anytranslation")) {
            KeybindHandler.scheduleOpenConfig();
            ci.cancel();
        }
    }
}
