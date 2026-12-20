package com.anytranslation.translation;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Supported target language catalog and Minecraft locale-to-Google-Translate code mapping.
 */
public final class TargetLanguage {
    public static final String MINECRAFT_DEFAULT = "minecraft";

    private static volatile Supplier<String> minecraftLocaleSupplier = new Supplier<String>() {
        @Override
        public String get() {
            return "en_us";
        }
    };

    public static final class Option {
        private final String code;
        private final String nativeName;
        private final String englishName;

        public Option(String code, String nativeName, String englishName) {
            this.code = code;
            this.nativeName = nativeName;
            this.englishName = englishName;
        }

        public String code() {
            return code;
        }

        public String nativeName() {
            return nativeName;
        }

        public String englishName() {
            return englishName;
        }

        public String label() {
            return nativeName + " (" + code + ")";
        }

        public boolean matchesQuery(String lowerQuery) {
            if (lowerQuery == null || lowerQuery.isEmpty()) return true;
            return code.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || nativeName.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || englishName.toLowerCase(Locale.ROOT).contains(lowerQuery);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Option)) return false;
            Option other = (Option) o;
            return Objects.equals(code, other.code)
                    && Objects.equals(nativeName, other.nativeName)
                    && Objects.equals(englishName, other.englishName);
        }

        @Override
        public int hashCode() {
            return Objects.hash(code, nativeName, englishName);
        }

        @Override
        public String toString() {
            return label();
        }
    }

    public static final List<Option> OPTIONS = Collections.unmodifiableList(Arrays.asList(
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
    ));

    private TargetLanguage() {
    }

    public static void setMinecraftLocaleSupplier(Supplier<String> supplier) {
        if (supplier != null) {
            minecraftLocaleSupplier = supplier;
        }
    }

    public static boolean isMinecraftDefault(String configured) {
        if (configured == null || configured.trim().isEmpty()) return true;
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
        if (code == null || code.trim().isEmpty()) return null;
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
            String rawLocale = minecraftLocaleSupplier.get();
            if (rawLocale != null && !rawLocale.trim().isEmpty()) {
                return mapMinecraftLocale(rawLocale);
            }
        } catch (Throwable ignored) {
            // Fallback to English if client language cannot be queried yet.
        }
        return "en";
    }

    /**
     * Maps a Minecraft language code (e.g. {@code ja_jp}, {@code zh_tw}, {@code en_us})
     * to a Google Translate target language code (e.g. {@code ja}, {@code zh-TW}, {@code en}).
     */
    public static String mapMinecraftLocale(String mcCode) {
        if (mcCode == null || mcCode.trim().isEmpty()) return "en";
        String lower = mcCode.trim().toLowerCase(Locale.ROOT).replace('-', '_');

        switch (lower) {
            case "zh_tw":
            case "zh_hk":
                return "zh-TW";
            case "zh_cn":
            case "zh_sg":
            case "lzh":
                return "zh-CN";
            case "enp":
            case "enws":
                return "en";
            case "nb_no":
            case "nn_no":
                return "no";
            case "fil_ph":
            case "tl_ph":
                return "tl";
            case "he_il":
            case "iw_il":
                return "he";
            case "in_id":
            case "id_id":
                return "id";
            case "sr_sp":
            case "sr_cs":
                return "sr";
            default:
                int sep = lower.indexOf('_');
                String primary = sep > 0 ? lower.substring(0, sep) : lower;
                if (primary.equals("zh")) {
                    return "zh-CN";
                }
                Option matched = findOption(primary);
                return matched != null ? matched.code() : primary;
        }
    }
}
