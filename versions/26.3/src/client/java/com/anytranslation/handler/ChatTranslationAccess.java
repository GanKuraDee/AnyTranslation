package com.anytranslation.handler;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

public interface ChatTranslationAccess {
    GuiMessage anytranslation$getMessageAt(double mouseX, double mouseY);

    boolean anytranslation$replaceMessage(GuiMessage target, Component newContent);

    void anytranslation$clearTracked();
}
