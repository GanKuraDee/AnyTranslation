package com.anytranslation.config;

import com.anytranslation.translation.TargetLanguage;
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
    public String sourceLang = "auto";
    public String targetLang = TargetLanguage.MINECRAFT_DEFAULT;

    public boolean chatEnabled = true;
    public boolean chatSkipActionBar = true;
    public int chatMaxLength = 400;

    public boolean tooltipEnabled = true;
    public boolean tooltipTranslateName = true;
    public boolean tooltipShowHint = true;
    public int tooltipMaxLines = 60;

    public boolean skipSameLanguage = true;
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

    public String getEffectiveTargetLang() {
        return TargetLanguage.resolveTargetLang(targetLang);
    }

    public ModConfig copy() {
        return GSON.fromJson(GSON.toJson(this), ModConfig.class);
    }

    public void sanitize() {
        if (sourceLang == null || sourceLang.isBlank()) sourceLang = "auto";
        sourceLang = sourceLang.trim();
        targetLang = TargetLanguage.normalizeConfigured(targetLang);
        chatMaxLength = Math.clamp(chatMaxLength, 32, 2000);
        tooltipMaxLines = Math.clamp(tooltipMaxLines, 1, 100);
        maxCacheEntries = Math.clamp(maxCacheEntries, 100, 50000);
        requestTimeoutSeconds = Math.clamp(requestTimeoutSeconds, 2, 30);
    }
}
