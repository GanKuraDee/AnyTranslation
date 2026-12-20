package com.anytranslation.mixin;

import com.anytranslation.handler.ChatMessageParentAccess;
import com.anytranslation.handler.ChatTranslationAccess;
import com.anytranslation.handler.ChatTranslationHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatMessage;
import net.minecraft.client.gui.chat.ChatGui;
import net.minecraft.client.render.TextRenderUtils;
import net.minecraft.client.render.Window;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(ChatGui.class)
public abstract class ChatGuiMixin implements ChatTranslationAccess {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private List<ChatMessage> messages;

    @Shadow
    @Final
    private List<ChatMessage> trimmedMessages;

    @Shadow
    private int scroll;

    @Shadow
    public abstract int getWidth();

    @Shadow
    public abstract float getChatScale();

    @Shadow
    public abstract int getVisibleLineCount();

    @Unique
    private ChatMessage anytranslation$firstBeforeAdd;

    @Unique
    private int anytranslation$resetIndex = -1;

    @Inject(method = "clear", at = @At("HEAD"))
    private void anytranslation$onClear(CallbackInfo ci) {
        anytranslation$clearTracked();
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void anytranslation$onResetHead(CallbackInfo ci) {
        anytranslation$resetIndex = messages.size() - 1;
    }

    @Inject(method = "reset", at = @At("RETURN"))
    private void anytranslation$onResetReturn(CallbackInfo ci) {
        anytranslation$resetIndex = -1;
    }

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;IIZ)V", at = @At("HEAD"))
    private void anytranslation$onAddMessageHead(Text text, int messageId, int timeOfCreation, boolean refresh, CallbackInfo ci) {
        anytranslation$firstBeforeAdd = trimmedMessages.isEmpty() ? null : trimmedMessages.get(0);
    }

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;IIZ)V", at = @At("RETURN"))
    private void anytranslation$onAddMessageReturn(Text text, int messageId, int timeOfCreation, boolean refresh, CallbackInfo ci) {
        ChatMessage parent = null;
        if (refresh) {
            if (anytranslation$resetIndex >= 0 && anytranslation$resetIndex < messages.size()) {
                parent = messages.get(anytranslation$resetIndex--);
            }
        } else if (!messages.isEmpty()) {
            parent = messages.get(0);
        }

        if (parent != null) {
            for (int i = 0; i < trimmedMessages.size(); i++) {
                ChatMessage line = trimmedMessages.get(i);
                if (line == anytranslation$firstBeforeAdd) break;
                ((ChatMessageParentAccess) line).anytranslation$setParent(parent);
            }
        }
        anytranslation$firstBeforeAdd = null;
    }

    @Override
    public ChatMessage anytranslation$getMessageAt(int rawMouseX, int rawMouseY) {
        if (trimmedMessages.isEmpty()) return null;

        Window window = new Window(minecraft);
        int scaleFactor = window.getScale();
        float chatScale = getChatScale();
        if (scaleFactor <= 0 || chatScale <= 0.0F) return null;

        int x = MathHelper.floor((float) (rawMouseX / scaleFactor - 3) / chatScale);
        int y = MathHelper.floor((float) (rawMouseY / scaleFactor - 27) / chatScale);
        if (x < 0 || y < 0) return null;

        int maxWidth = MathHelper.floor((float) getWidth() / chatScale);
        int visibleLines = Math.min(getVisibleLineCount(), trimmedMessages.size());
        int fontH = minecraft.textRenderer.fontHeight;
        if (fontH <= 0 || x > maxWidth || y >= fontH * visibleLines + visibleLines) {
            return null;
        }

        int lineIndex = y / fontH + scroll;
        if (lineIndex < 0 || lineIndex >= trimmedMessages.size()) return null;

        ChatMessage line = trimmedMessages.get(lineIndex);
        return ((ChatMessageParentAccess) line).anytranslation$getParent();
    }

    @Override
    public boolean anytranslation$replaceMessage(ChatMessage target, Text newContent) {
        if (target == null || newContent == null) return false;
        int idx = -1;
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i) == target) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return false;

        ChatMessage replacement = new ChatMessage(target.getTimeOfCreation(), newContent, target.getId());
        messages.set(idx, replacement);
        ChatTranslationHandler.rebindMessage(target, replacement);
        ChatTranslationHandler.pruneTracked(messages);
        replaceTrimmedLines(target, replacement);
        return true;
    }

    @Unique
    private void replaceTrimmedLines(ChatMessage target, ChatMessage replacement) {
        int firstIdx = -1;
        int lastIdx = -1;
        for (int i = 0; i < trimmedMessages.size(); i++) {
            ChatMessage parent = ((ChatMessageParentAccess) trimmedMessages.get(i)).anytranslation$getParent();
            if (parent == target) {
                if (firstIdx < 0) firstIdx = i;
                lastIdx = i;
            } else if (firstIdx >= 0) {
                break;
            }
        }
        if (firstIdx < 0) return;

        float scale = getChatScale();
        int chatWidth = scale > 0.0F ? MathHelper.floor((float) getWidth() / scale) : getWidth();
        List<Text> wrapped = TextRenderUtils.wrapText(
                replacement.getText(), chatWidth, minecraft.textRenderer, false, false);

        List<ChatMessage> replacementLines = new ArrayList<>(wrapped.size());
        // trimmedMessages stores lines newest-first (reversed order of wrapText).
        for (int j = wrapped.size() - 1; j >= 0; j--) {
            ChatMessage line = new ChatMessage(replacement.getTimeOfCreation(), wrapped.get(j), replacement.getId());
            ((ChatMessageParentAccess) line).anytranslation$setParent(replacement);
            replacementLines.add(line);
        }

        int oldCount = lastIdx - firstIdx + 1;
        if (oldCount == replacementLines.size()) {
            for (int k = 0; k < oldCount; k++) {
                trimmedMessages.set(firstIdx + k, replacementLines.get(k));
            }
        } else {
            int delta = replacementLines.size() - oldCount;
            trimmedMessages.subList(firstIdx, lastIdx + 1).clear();
            trimmedMessages.addAll(firstIdx, replacementLines);
            if (scroll > 0 && firstIdx < scroll) {
                scroll += delta;
            }
            int maxScroll = Math.max(0, trimmedMessages.size() - getVisibleLineCount());
            scroll = Math.max(0, Math.min(maxScroll, scroll));
        }
    }

    @Override
    public void anytranslation$clearTracked() {
        ChatTranslationHandler.clearTrackedMessages();
    }
}
