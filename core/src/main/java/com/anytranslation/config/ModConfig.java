package com.anytranslation.config;

import com.anytranslation.translation.TargetLanguage;
import com.anytranslation.util.ModLog;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Path configPath = Paths.get("config", "anytranslation", "config.json");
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
                String json = new String(Files.readAllBytes(configPath), StandardCharsets.UTF_8);
                ModConfig loaded = GSON.fromJson(json, ModConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    instance = loaded;
                    ModLog.info("Loaded AnyTranslation config from " + configPath);
                    return;
                }
            }
        } catch (Exception e) {
            ModLog.warn("Failed to load AnyTranslation config, using defaults: " + e.getMessage());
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
            Files.write(configPath, GSON.toJson(instance).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            ModLog.error("Failed to save AnyTranslation config to " + configPath, e);
        }
    }

    public String getEffectiveTargetLang() {
        return TargetLanguage.resolveTargetLang(targetLang);
    }

    public ModConfig copy() {
        return GSON.fromJson(GSON.toJson(this), ModConfig.class);
    }

    public void sanitize() {
        if (sourceLang == null || sourceLang.trim().isEmpty()) {
            sourceLang = "auto";
        }
        sourceLang = sourceLang.trim();
        targetLang = TargetLanguage.normalizeConfigured(targetLang);
        chatMaxLength = clamp(chatMaxLength, 32, 2000);
        tooltipMaxLines = clamp(tooltipMaxLines, 1, 100);
        maxCacheEntries = clamp(maxCacheEntries, 100, 50000);
        requestTimeoutSeconds = clamp(requestTimeoutSeconds, 2, 30);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
