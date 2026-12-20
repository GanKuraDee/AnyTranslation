package com.anytranslation.handler;

import net.minecraft.client.gui.ChatMessage;
import net.minecraft.text.Text;

public interface ChatTranslationAccess {
    ChatMessage anytranslation$getMessageAt(int rawMouseX, int rawMouseY);

    boolean anytranslation$replaceMessage(ChatMessage target, Text newContent);

    void anytranslation$clearTracked();
}
