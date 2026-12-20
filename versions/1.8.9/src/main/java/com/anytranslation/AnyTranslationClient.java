package com.anytranslation;

import com.anytranslation.config.ModConfig;
import com.anytranslation.handler.KeybindHandler;
import com.anytranslation.translation.TargetLanguage;
import com.anytranslation.translation.TranslationService;
import com.anytranslation.util.ModLog;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resource.language.Language;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class AnyTranslationClient implements ClientModInitializer {
    public static final String MOD_ID = "anytranslation";
    public static final Logger LOGGER = LogManager.getLogger("AnyTranslation");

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
                    Language lang = mc.getLanguageManager().getLanguage();
                    if (lang != null && lang.getCode() != null && !lang.getCode().trim().isEmpty()) {
                        return lang.getCode();
                    }
                }
                if (mc.options != null && mc.options.language != null && !mc.options.language.trim().isEmpty()) {
                    return mc.options.language;
                }
            }
            return "en_US";
        });

        ModConfig.setConfigDir(FabricLoader.getInstance().getConfigDir());
        ModConfig.load();
        TranslationService.get().init(ModConfig.getConfigDir());
        KeybindHandler.init();

        LOGGER.info("AnyTranslation initialized (Google Translate, {} -> {}).",
                ModConfig.get().sourceLang,
                ModConfig.get().getEffectiveTargetLang());
    }

    public static void onClientStop() {
        ModConfig.save();
        TranslationService.get().shutdown();
    }
}
