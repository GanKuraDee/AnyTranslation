package com.anytranslation.translation;

import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.Locale;

/**
 * Supported target language catalog and Minecraft locale-to-Google-Translate code mapping.
 */
public final class TargetLanguage {
    public static final String MINECRAFT_DEFAULT = "minecraft";

    public record Option(String code, String nativeName, String englishName) {
        public String label() {
            return nativeName + " (" + code + ")";
        }

        public boolean matchesQuery(String lowerQuery) {
            if (lowerQuery.isEmpty()) return true;
            return code.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || nativeName.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || englishName.toLowerCase(Locale.ROOT).contains(lowerQuery);
        }
    }

    public static final List<Option> OPTIONS = List.of(
            new Option("ja", "日本語", "Japanese"),
            new Option("en", "English", "English"),
            new Option("zh-CN", "简体中文", "Chinese Simplified"),
            new Option("zh-TW", "繁體中文", "Chinese Traditional"),
            new Option("ko", "한국어", "Korean"),
            new Option("es", "Español", "Spanish"),
            new Option("fr", "Français", "French"),
            new Option("de", "Deutsch", "German"),
            new Option("pt", "Português", "Portuguese"),
            new Option("ru", "Русский", "Russian"),
            new Option("it", "Italiano", "Italian"),
            new Option("nl", "Nederlands", "Dutch"),
            new Option("pl", "Polski", "Polish"),
            new Option("tr", "Türkçe", "Turkish"),
            new Option("uk", "Українська", "Ukrainian"),
            new Option("vi", "Tiếng Việt", "Vietnamese"),
            new Option("th", "ไทย", "Thai"),
            new Option("id", "Bahasa Indonesia", "Indonesian"),
            new Option("ar", "العربية", "Arabic"),
            new Option("hi", "हिन्दी", "Hindi"),
            new Option("sv", "Svenska", "Swedish"),
            new Option("cs", "Čeština", "Czech"),
            new Option("hu", "Magyar", "Hungarian"),
            new Option("fi", "Suomi", "Finnish"),
            new Option("da", "Dansk", "Danish"),
            new Option("no", "Norsk", "Norwegian"),
            new Option("el", "Ελληνικά", "Greek"),
            new Option("he", "עברית", "Hebrew"),
            new Option("ro", "Română", "Romanian"),
            new Option("ms", "Bahasa Melayu", "Malay"),
            new Option("tl", "Filipino", "Filipino Tagalog")
    );

    private TargetLanguage() {
    }

    public static boolean isMinecraftDefault(String configured) {
        if (configured == null || configured.isBlank()) return true;
        String lower = configured.trim().toLowerCase(Locale.ROOT);
        return lower.equals(MINECRAFT_DEFAULT) || lower.equals("auto");
    }

    public static String normalizeConfigured(String raw) {
        if (isMinecraftDefault(raw)) {
            return MINECRAFT_DEFAULT;
        }
        String trimmed = raw.trim();
        Option found = findOption(trimmed);
        return found != null ? found.code() : trimmed;
    }

    public static Option findOption(String code) {
        if (code == null || code.isBlank()) return null;
        String trimmed = code.trim();
        for (Option opt : OPTIONS) {
            if (opt.code().equalsIgnoreCase(trimmed)) {
                return opt;
            }
        }
        return null;
    }

    public static String displayNameForCode(String code) {
        Option opt = findOption(code);
        return opt != null ? opt.nativeName() : code;
    }

    public static String resolveTargetLang(String configured) {
        if (isMinecraftDefault(configured)) {
            return getMinecraftTargetLang();
        }
        return normalizeConfigured(configured);
    }

    public static String getMinecraftTargetLang() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                if (mc.getLanguageManager() != null) {
                    String selected = mc.getLanguageManager().getSelected();
                    if (selected != null && !selected.isBlank()) {
                        return mapMinecraftLocale(selected);
                    }
                }
                if (mc.options != null && mc.options.languageCode != null && !mc.options.languageCode.isBlank()) {
                    return mapMinecraftLocale(mc.options.languageCode);
                }
            }
        } catch (Throwable ignored) {
            // Headless unit test environment without initialized Minecraft client.
        }
        return "en";
    }

    /**
     * Maps a Minecraft language code (e.g. {@code ja_jp}, {@code zh_tw}, {@code en_us})
     * to a Google Translate target language code (e.g. {@code ja}, {@code zh-TW}, {@code en}).
     */
    public static String mapMinecraftLocale(String mcCode) {
        if (mcCode == null || mcCode.isBlank()) return "en";
        String lower = mcCode.trim().toLowerCase(Locale.ROOT).replace('-', '_');

        return switch (lower) {
            case "zh_tw", "zh_hk" -> "zh-TW";
            case "zh_cn", "zh_sg", "lzh" -> "zh-CN";
            case "enp", "enws" -> "en";
            case "nb_no", "nn_no" -> "no";
            case "fil_ph", "tl_ph" -> "tl";
            case "he_il", "iw_il" -> "he";
            case "in_id", "id_id" -> "id";
            case "sr_sp", "sr_cs" -> "sr";
            default -> {
                int sep = lower.indexOf('_');
                String primary = sep > 0 ? lower.substring(0, sep) : lower;
                if (primary.equals("zh")) {
                    yield "zh-CN";
                }
                Option matched = findOption(primary);
                yield matched != null ? matched.code() : primary;
            }
        };
    }
}
