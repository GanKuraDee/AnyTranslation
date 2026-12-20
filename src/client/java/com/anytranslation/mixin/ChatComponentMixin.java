package com.anytranslation.mixin;

import com.anytranslation.handler.ChatTranslationAccess;
import com.anytranslation.handler.ChatTranslationHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements ChatTranslationAccess {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private List<GuiMessage> allMessages;

    @Shadow
    @Final
    private List<GuiMessage.Line> trimmedMessages;

    @Shadow
    private int chatScrollbarPos;

    @Shadow
    public abstract int getLinesPerPage();

    @Shadow
    private int getLineHeight() {
        throw new AssertionError();
    }

    @Shadow
    private int getWidth() {
        throw new AssertionError();
    }

    @Shadow
    private double getScale() {
        throw new AssertionError();
    }

    @Shadow
    private void refreshTrimmedMessages() {
    }

    @Inject(method = "clearMessages", at = @At("HEAD"))
    private void anytranslation$onClearMessages(boolean clearHistory, CallbackInfo ci) {
        anytranslation$clearTracked();
    }

    @Override
    public GuiMessage anytranslation$getMessageAt(double mouseX, double mouseY) {
        if (trimmedMessages.isEmpty()) return null;

        double scale = getScale();
        if (scale <= 0.0) return null;

        int screenHeight = minecraft.getWindow().getGuiScaledHeight();
        double chatWidth = Mth.ceil((float) getWidth() / (float) scale);
        double chatBottomY = Mth.floor((float) (screenHeight - 40) / (float) scale);
        int lineHeight = getLineHeight();
        if (lineHeight <= 0) return null;

        double chatX = mouseX / scale - 4.0;
        double chatY = mouseY / scale;
        if (chatX < -4.0 || chatX > chatWidth + 8.0) return null;

        double relY = chatBottomY - chatY;
        if (relY < 0.0) return null;

        int lineIndex = Mth.floor(relY / lineHeight);
        int visibleLines = Math.min(getLinesPerPage(), trimmedMessages.size() - chatScrollbarPos);
        if (lineIndex < 0 || lineIndex >= visibleLines) return null;

        int trimmedIndex = lineIndex + chatScrollbarPos;
        if (trimmedIndex < 0 || trimmedIndex >= trimmedMessages.size()) return null;

        return trimmedMessages.get(trimmedIndex).parent();
    }

    @Override
    public boolean anytranslation$replaceMessage(GuiMessage target, Component newContent) {
        if (target == null || newContent == null) return false;
        int idx = -1;
        for (int i = 0; i < allMessages.size(); i++) {
            if (allMessages.get(i) == target) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return false;

        GuiMessage replacement = new GuiMessage(
                target.addedTime(),
                newContent,
                target.signature(),
                target.source(),
                target.tag()
        );
        allMessages.set(idx, replacement);
        ChatTranslationHandler.rebindMessage(target, replacement);
        refreshTrimmedMessages();
        return true;
    }

    @Override
    public void anytranslation$clearTracked() {
        ChatTranslationHandler.clearTrackedMessages();
    }
}
