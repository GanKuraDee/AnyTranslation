package com.anytranslation.mixin;

import com.anytranslation.handler.TooltipTranslationHandler;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ItemStack.class)
public class ItemStackMixin {
    @Inject(method = "getTooltip", at = @At("RETURN"))
    private void anytranslation$onGetTooltip(
            PlayerEntity player, boolean advanced, CallbackInfoReturnable<List<String>> cir) {
        List<String> lines = cir.getReturnValue();
        if (lines != null && !lines.isEmpty()) {
            TooltipTranslationHandler.onTooltip(lines);
        }
    }
}
