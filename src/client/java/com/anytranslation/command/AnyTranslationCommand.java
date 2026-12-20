package com.anytranslation.command;

import com.anytranslation.handler.KeybindHandler;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;

public final class AnyTranslationCommand {
    private AnyTranslationCommand() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
                dispatcher.register(ClientCommands.literal("anytranslation")
                        .executes(ctx -> {
                            KeybindHandler.scheduleOpenConfig();
                            return 1;
                        })));
    }
}
