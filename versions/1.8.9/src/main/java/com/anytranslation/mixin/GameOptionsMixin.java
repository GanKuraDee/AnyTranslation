package com.anytranslation.mixin;

import com.anytranslation.handler.KeybindHandler;
import net.minecraft.client.options.GameOptions;
import net.minecraft.client.options.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameOptions.class)
public class GameOptionsMixin {
    @Shadow
    public KeyBinding[] keyBindings;

    @Unique
    private boolean anytranslation$keysAdded = false;

    @Inject(method = "load", at = @At("HEAD"))
    private void anytranslation$onLoad(CallbackInfo ci) {
        if (!anytranslation$keysAdded && keyBindings != null) {
            keyBindings = KeybindHandler.appendKeyBindings(keyBindings);
            anytranslation$keysAdded = true;
        }
    }
}
