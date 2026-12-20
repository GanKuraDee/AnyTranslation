package com.anytranslation;

import com.anytranslation.command.AnyTranslationCommand;
import com.anytranslation.config.ModConfig;
import com.anytranslation.handler.ChatTranslationHandler;
import com.anytranslation.handler.KeybindHandler;
import com.anytranslation.handler.TooltipTranslationHandler;
import com.anytranslation.translation.TargetLanguage;
import com.anytranslation.translation.TranslationService;
import com.anytranslation.util.ModLog;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AnyTranslationClient implements ClientModInitializer {
    public static final String MOD_ID = "anytranslation";
    public static final Logger LOGGER = LoggerFactory.getLogger("AnyTranslation");

    @Override
    public void onInitializeClient() {
        ModLog.setBackend(new ModLog.Backend() {
            @Override
            public void info(String message) {
                LOGGER.info(message);
            }

            @Override
            public void warn(String message) {
                LOGGER.warn(message);
            }

            @Override
            public void error(String message, Throwable error) {
                LOGGER.error(message, error);
            }
        });

        TargetLanguage.setMinecraftLocaleSupplier(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                if (mc.getLanguageManager() != null) {
                    String selected = mc.getLanguageManager().getSelected();
                    if (selected != null && !selected.isBlank()) {
                        return selected;
                    }
                }
                if (mc.options != null && mc.options.languageCode != null && !mc.options.languageCode.isBlank()) {
                    return mc.options.languageCode;
                }
            }
            return "en_us";
        });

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

        LOGGER.info("AnyTranslation initialized (Google Translate, {} -> {}).",
                ModConfig.get().sourceLang,
                ModConfig.get().getEffectiveTargetLang());
    }
}
