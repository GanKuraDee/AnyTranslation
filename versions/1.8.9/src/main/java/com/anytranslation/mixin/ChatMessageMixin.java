package com.anytranslation.mixin;

import com.anytranslation.handler.ChatMessageParentAccess;
import net.minecraft.client.gui.ChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChatMessage.class)
public class ChatMessageMixin implements ChatMessageParentAccess {
    @Unique
    private ChatMessage anytranslation$parent;

    @Override
    public ChatMessage anytranslation$getParent() {
        return anytranslation$parent;
    }

    @Override
    public void anytranslation$setParent(ChatMessage parent) {
        this.anytranslation$parent = parent;
    }
}
