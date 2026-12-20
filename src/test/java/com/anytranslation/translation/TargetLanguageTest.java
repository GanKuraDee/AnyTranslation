package com.anytranslation.translation;

import com.anytranslation.config.ModConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TargetLanguageTest {
    @Test
    void mapsMinecraftLocaleCodesToGoogleTranslateCodes() {
        assertEquals("ja", TargetLanguage.mapMinecraftLocale("ja_jp"));
        assertEquals("en", TargetLanguage.mapMinecraftLocale("en_us"));
        assertEquals("en", TargetLanguage.mapMinecraftLocale("en_gb"));
        assertEquals("en", TargetLanguage.mapMinecraftLocale("en_pt"));
        assertEquals("zh-CN", TargetLanguage.mapMinecraftLocale("zh_cn"));
        assertEquals("zh-CN", TargetLanguage.mapMinecraftLocale("zh_sg"));
        assertEquals("zh-TW", TargetLanguage.mapMinecraftLocale("zh_tw"));
        assertEquals("zh-TW", TargetLanguage.mapMinecraftLocale("zh_hk"));
        assertEquals("ko", TargetLanguage.mapMinecraftLocale("ko_kr"));
        assertEquals("pt", TargetLanguage.mapMinecraftLocale("pt_br"));
        assertEquals("es", TargetLanguage.mapMinecraftLocale("es_mx"));
        assertEquals("no", TargetLanguage.mapMinecraftLocale("nb_no"));
        assertEquals("tl", TargetLanguage.mapMinecraftLocale("fil_ph"));
        assertEquals("he", TargetLanguage.mapMinecraftLocale("iw_il"));
        assertEquals("en", TargetLanguage.mapMinecraftLocale(""));
        assertEquals("en", TargetLanguage.mapMinecraftLocale(null));
    }

    @Test
    void normalizesConfiguredValuesAndDefaultsToMinecraft() {
        ModConfig defaults = new ModConfig();
        assertEquals(TargetLanguage.MINECRAFT_DEFAULT, defaults.targetLang);

        assertEquals(TargetLanguage.MINECRAFT_DEFAULT, TargetLanguage.normalizeConfigured(null));
        assertEquals(TargetLanguage.MINECRAFT_DEFAULT, TargetLanguage.normalizeConfigured(""));
        assertEquals(TargetLanguage.MINECRAFT_DEFAULT, TargetLanguage.normalizeConfigured("auto"));
        assertEquals(TargetLanguage.MINECRAFT_DEFAULT, TargetLanguage.normalizeConfigured("MINECRAFT"));
        assertEquals("zh-CN", TargetLanguage.normalizeConfigured("zh-cn"));
        assertEquals("zh-TW", TargetLanguage.normalizeConfigured("ZH-TW"));
        assertEquals("ja", TargetLanguage.normalizeConfigured("JA"));
        assertEquals("eo", TargetLanguage.normalizeConfigured("eo"));
    }

    @Test
    void matchesSearchQueriesByCodeNativeAndEnglishName() {
        TargetLanguage.Option ja = TargetLanguage.findOption("ja");
        assertNotNull(ja);
        assertTrue(ja.matchesQuery("ja"));
        assertTrue(ja.matchesQuery("日本"));
        assertTrue(ja.matchesQuery("japan"));
        assertFalse(ja.matchesQuery("korean"));
    }
}
