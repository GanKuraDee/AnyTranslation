package com.anytranslation.handler;

import net.minecraft.client.gui.ChatMessage;

public interface ChatMessageParentAccess {
    ChatMessage anytranslation$getParent();

    void anytranslation$setParent(ChatMessage parent);
}
