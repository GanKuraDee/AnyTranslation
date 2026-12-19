package com.anytranslation;

import com.anytranslation.command.AnyTranslationCommand;
import com.anytranslation.config.ModConfig;
import com.anytranslation.handler.ChatTranslationHandler;
import com.anytranslation.handler.KeybindHandler;
import com.anytranslation.handler.TooltipTranslationHandler;
import com.anytranslation.translation.TranslationService;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AnyTranslationClient implements ClientModInitializer {
    public static final String MOD_ID = "anytranslation";
    public static final Logger LOGGER = LoggerFactory.getLogger("AnyTranslation");

    @Override
    public void onInitializeClient() {
        ModConfig.setConfigDir(FabricLoader.getInstance().getConfigDir());
        ModConfig.load();
        TranslationService.get().init(ModConfig.getConfigDir());

        KeybindHandler.register();
        ChatTranslationHandler.register();
        TooltipTranslationHandler.register();
        AnyTranslationCommand.register();

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            ModConfig.save();
            TranslationService.get().shutdown();
        });

        LOGGER.info("AnyTranslation initialized (provider={}, {} -> {}).",
                ModConfig.get().provider.displayName(),
                ModConfig.get().sourceLang,
                ModConfig.get().targetLang);
    }
}
