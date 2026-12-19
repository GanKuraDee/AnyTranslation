package com.anytranslation.config;

import com.anytranslation.translation.TranslationProvider;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ModConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("AnyTranslation");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Path configPath = Path.of("config", "anytranslation", "config.json");
    private static ModConfig instance = new ModConfig();

    public boolean enabled = true;
    public TranslationProvider provider = TranslationProvider.GOOGLE;
    public String sourceLang = "auto";
    public String targetLang = "ja";
    public String outgoingTargetLang = "en";
    public String deeplApiKey = "";

    public boolean chatEnabled = true;
    public boolean chatTranslatePlayerOnly = false;
    public boolean chatSkipActionBar = true;
    public String chatPrefix = "§b[訳] §7";
    public int chatMaxLength = 400;

    public boolean tooltipEnabled = true;
    public TooltipDisplayMode tooltipDisplayMode = TooltipDisplayMode.REPLACE;
    public boolean tooltipTranslateName = true;
    public boolean tooltipShowHint = true;
    public int tooltipMaxLines = 60;

    public boolean skipSameLanguage = true;
    public boolean enableDiskCache = true;
    public int maxCacheEntries = 4000;
    public int requestTimeoutSeconds = 8;

    public static ModConfig get() {
        return instance;
    }

    public static void setConfigDir(Path dir) {
        configPath = dir.resolve("anytranslation").resolve("config.json");
    }

    public static Path getConfigDir() {
        return configPath.getParent();
    }

    public static void load() {
        try {
            if (Files.exists(configPath)) {
                String json = Files.readString(configPath, StandardCharsets.UTF_8);
                ModConfig loaded = GSON.fromJson(json, ModConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    instance = loaded;
                    LOGGER.info("Loaded AnyTranslation config from {}", configPath);
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to load AnyTranslation config, using defaults: {}", e.getMessage());
        }
        instance = new ModConfig();
        save();
    }

    public static void save() {
        try {
            instance.sanitize();
            Path parent = configPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(configPath, GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Failed to save AnyTranslation config to {}", configPath, e);
        }
    }

    public ModConfig copy() {
        return GSON.fromJson(GSON.toJson(this), ModConfig.class);
    }

    public void sanitize() {
        if (provider == null) provider = TranslationProvider.GOOGLE;
        if (sourceLang == null || sourceLang.isBlank()) sourceLang = "auto";
        if (targetLang == null || targetLang.isBlank()) targetLang = "ja";
        if (outgoingTargetLang == null || outgoingTargetLang.isBlank()) outgoingTargetLang = "en";
        if (deeplApiKey == null) deeplApiKey = "";
        if (chatPrefix == null) chatPrefix = "§b[訳] §7";
        if (tooltipDisplayMode == null) tooltipDisplayMode = TooltipDisplayMode.REPLACE;
        sourceLang = sourceLang.trim();
        targetLang = targetLang.trim();
        outgoingTargetLang = outgoingTargetLang.trim();
        deeplApiKey = deeplApiKey.trim();
        chatMaxLength = Math.clamp(chatMaxLength, 32, 2000);
        tooltipMaxLines = Math.clamp(tooltipMaxLines, 1, 100);
        maxCacheEntries = Math.clamp(maxCacheEntries, 100, 50000);
        requestTimeoutSeconds = Math.clamp(requestTimeoutSeconds, 2, 30);
    }
}
