package com.anytranslation.mixin;

import com.anytranslation.AnyTranslationClient;
import net.minecraft.client.resource.language.Locale;
import net.minecraft.client.resource.manager.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Loads AnyTranslation's bundled 1.8.9 .lang files directly from the mod classpath
 * so translations work on Ornithe 1.8.9 without requiring OSL Resource Loader.
 */
@Mixin(Locale.class)
public class LocaleMixin {
    @Shadow
    Map<String, String> translations;

    @Inject(method = "reload", at = @At("RETURN"))
    private void anytranslation$onReload(ResourceManager resourceManager, List<String> languageCodes, CallbackInfo ci) {
        if (translations == null) return;
        anytranslation$loadBundledLang("en_US");
        if (languageCodes != null) {
            for (String code : languageCodes) {
                if (code == null || code.trim().isEmpty()) continue;
                String normalized = anytranslation$normalizeLangFileCode(code);
                if (!"en_US".equals(normalized)) {
                    anytranslation$loadBundledLang(normalized);
                }
            }
        }
    }

    @Unique
    private String anytranslation$normalizeLangFileCode(String code) {
        String trimmed = code.trim();
        int sep = trimmed.indexOf('_');
        if (sep > 0 && sep + 1 < trimmed.length()) {
            return trimmed.substring(0, sep).toLowerCase(java.util.Locale.ROOT)
                    + "_" + trimmed.substring(sep + 1).toUpperCase(java.util.Locale.ROOT);
        }
        return trimmed;
    }

    @Unique
    private void anytranslation$loadBundledLang(String langCode) {
        String path = "/assets/anytranslation/lang/" + langCode + ".lang";
        InputStream stream = AnyTranslationClient.class.getResourceAsStream(path);
        if (stream == null) return;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) == '#') continue;
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1);
                if (!key.isEmpty()) {
                    translations.put(key, value);
                }
            }
        } catch (Exception ignored) {
            // Keep fallback translations if reading fails.
        }
    }
}
