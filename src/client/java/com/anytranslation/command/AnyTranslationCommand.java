package com.anytranslation.command;

import com.anytranslation.config.ModConfig;
import com.anytranslation.config.TooltipDisplayMode;
import com.anytranslation.handler.ChatTranslationHandler;
import com.anytranslation.handler.KeybindHandler;
import com.anytranslation.handler.TooltipTranslationHandler;
import com.anytranslation.translation.TranslationProvider;
import com.anytranslation.translation.TranslationService;
import com.anytranslation.util.ComponentUtils;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;

public final class AnyTranslationCommand {
    private AnyTranslationCommand() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
            dispatcher.register(buildRootCommand("anytranslation"));
            dispatcher.register(buildRootCommand("at"));

            dispatcher.register(ClientCommands.literal("tr")
                    .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                String text = StringArgumentType.getString(ctx, "text");
                                ChatTranslationHandler.translateTextPreview(Minecraft.getInstance(), text);
                                return 1;
                            })));

            dispatcher.register(ClientCommands.literal("trs")
                    .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                String text = StringArgumentType.getString(ctx, "text");
                                ChatTranslationHandler.translateAndSend(Minecraft.getInstance(), text);
                                return 1;
                            })));
        });
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildRootCommand(String name) {
        return ClientCommands.literal(name)
                .executes(ctx -> {
                    KeybindHandler.scheduleOpenConfig();
                    return 1;
                })
                .then(ClientCommands.literal("config")
                        .executes(ctx -> {
                            KeybindHandler.scheduleOpenConfig();
                            return 1;
                        }))
                .then(ClientCommands.literal("toggle")
                        .executes(ctx -> {
                            ModConfig config = ModConfig.get();
                            config.enabled = !config.enabled;
                            if (!config.enabled) TooltipTranslationHandler.reset();
                            ModConfig.save();
                            ComponentUtils.addPrefixedMessage(Minecraft.getInstance(),
                                    "AnyTranslation: " + (config.enabled ? "ON" : "OFF"));
                            return 1;
                        }))
                .then(ClientCommands.literal("status")
                        .executes(ctx -> {
                            showStatus(Minecraft.getInstance());
                            return 1;
                        }))
                .then(ClientCommands.literal("chat")
                        .then(ClientCommands.literal("on").executes(ctx -> setChatEnabled(true)))
                        .then(ClientCommands.literal("off").executes(ctx -> setChatEnabled(false))))
                .then(ClientCommands.literal("tooltip")
                        .then(ClientCommands.literal("on").executes(ctx -> setTooltipEnabled(true)))
                        .then(ClientCommands.literal("off").executes(ctx -> setTooltipEnabled(false)))
                        .then(ClientCommands.literal("replace").executes(ctx -> setTooltipDisplay(TooltipDisplayMode.REPLACE)))
                        .then(ClientCommands.literal("append").executes(ctx -> setTooltipDisplay(TooltipDisplayMode.APPEND)))
                        .then(ClientCommands.literal("hint")
                                .then(ClientCommands.literal("on").executes(ctx -> setTooltipHint(true)))
                                .then(ClientCommands.literal("off").executes(ctx -> setTooltipHint(false)))))
                .then(ClientCommands.literal("lang")
                        .then(ClientCommands.argument("target", StringArgumentType.word())
                                .executes(ctx -> {
                                    String target = StringArgumentType.getString(ctx, "target");
                                    ModConfig.get().targetLang = target;
                                    TooltipTranslationHandler.reset();
                                    ModConfig.save();
                                    ComponentUtils.addPrefixedMessage(Minecraft.getInstance(),
                                            "Target language set to: " + target);
                                    return 1;
                                })))
                .then(ClientCommands.literal("outlang")
                        .then(ClientCommands.argument("target", StringArgumentType.word())
                                .executes(ctx -> {
                                    String target = StringArgumentType.getString(ctx, "target");
                                    ModConfig.get().outgoingTargetLang = target;
                                    ModConfig.save();
                                    ComponentUtils.addPrefixedMessage(Minecraft.getInstance(),
                                            "Outgoing language set to: " + target);
                                    return 1;
                                })))
                .then(ClientCommands.literal("provider")
                        .then(ClientCommands.argument("provider", StringArgumentType.word())
                                .executes(ctx -> {
                                    String raw = StringArgumentType.getString(ctx, "provider");
                                    TranslationProvider provider = TranslationProvider.fromId(raw);
                                    if (provider == null) {
                                        ComponentUtils.addPrefixedMessage(Minecraft.getInstance(),
                                                "Unknown provider: " + raw + " (google, deepl_free, deepl_pro, mymemory)");
                                        return 0;
                                    }
                                    ModConfig.get().provider = provider;
                                    TooltipTranslationHandler.reset();
                                    ModConfig.save();
                                    ComponentUtils.addPrefixedMessage(Minecraft.getInstance(),
                                            "Provider set to: " + provider.displayName());
                                    return 1;
                                })))
                .then(ClientCommands.literal("key")
                        .then(ClientCommands.argument("apiKey", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String key = StringArgumentType.getString(ctx, "apiKey").trim();
                                    ModConfig.get().deeplApiKey = key.equalsIgnoreCase("clear") ? "" : key;
                                    ModConfig.save();
                                    ComponentUtils.addPrefixedMessage(Minecraft.getInstance(),
                                            ModConfig.get().deeplApiKey.isEmpty()
                                                    ? "DeepL API key cleared."
                                                    : "DeepL API key saved.");
                                    return 1;
                                })))
                .then(ClientCommands.literal("tr")
                        .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String text = StringArgumentType.getString(ctx, "text");
                                    ChatTranslationHandler.translateTextPreview(Minecraft.getInstance(), text);
                                    return 1;
                                })))
                .then(ClientCommands.literal("send")
                        .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String text = StringArgumentType.getString(ctx, "text");
                                    ChatTranslationHandler.translateAndSend(Minecraft.getInstance(), text);
                                    return 1;
                                })))
                .then(ClientCommands.literal("click")
                        .then(ClientCommands.argument("id", IntegerArgumentType.integer(1))
                                .executes(ctx -> {
                                    int id = IntegerArgumentType.getInteger(ctx, "id");
                                    ChatTranslationHandler.translateStoredMessage(Minecraft.getInstance(), id);
                                    return 1;
                                })))
                .then(ClientCommands.literal("cache")
                        .then(ClientCommands.literal("clear")
                                .executes(ctx -> {
                                    TranslationService.get().clearCache();
                                    TooltipTranslationHandler.reset();
                                    ComponentUtils.addPrefixedMessage(Minecraft.getInstance(),
                                            "Translation cache cleared.");
                                    return 1;
                                })));
    }

    private static int setChatEnabled(boolean enabled) {
        ModConfig.get().chatEnabled = enabled;
        ModConfig.save();
        ComponentUtils.addPrefixedMessage(Minecraft.getInstance(), "Chat translation button: " + (enabled ? "ON" : "OFF"));
        return 1;
    }

    private static int setTooltipEnabled(boolean enabled) {
        ModConfig.get().tooltipEnabled = enabled;
        if (!enabled) TooltipTranslationHandler.reset();
        ModConfig.save();
        ComponentUtils.addPrefixedMessage(Minecraft.getInstance(), "Tooltip translation: " + (enabled ? "ON" : "OFF"));
        return 1;
    }

    private static int setTooltipDisplay(TooltipDisplayMode mode) {
        ModConfig.get().tooltipDisplayMode = mode;
        ModConfig.save();
        ComponentUtils.addPrefixedMessage(Minecraft.getInstance(), "Tooltip display: " + mode.id());
        return 1;
    }

    private static int setTooltipHint(boolean show) {
        ModConfig.get().tooltipShowHint = show;
        ModConfig.save();
        ComponentUtils.addPrefixedMessage(Minecraft.getInstance(), "Tooltip key hint: " + (show ? "ON" : "OFF"));
        return 1;
    }

    private static void showStatus(Minecraft client) {
        ModConfig c = ModConfig.get();
        String msg = "Enabled: " + (c.enabled ? "ON" : "OFF")
                + " | Provider: " + c.provider.displayName()
                + " | Lang: " + c.sourceLang + " -> " + c.targetLang + " (out: " + c.outgoingTargetLang + ")"
                + " | Chat [⇄]: " + (c.chatEnabled ? "ON" : "OFF")
                + " | Tooltip (" + KeybindHandler.getTranslateKeyName() + "): "
                + (c.tooltipEnabled ? c.tooltipDisplayMode.id() : "OFF")
                + " | Cache: " + TranslationService.get().cacheSize();
        ComponentUtils.addPrefixedMessage(client, msg);
    }
}
