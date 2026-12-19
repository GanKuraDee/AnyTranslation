package com.anytranslation.translation;

public enum TranslationProvider {
    GOOGLE("google", "Google Translate", false),
    DEEPL_FREE("deepl_free", "DeepL (Free API)", true),
    DEEPL_PRO("deepl_pro", "DeepL (Pro API)", true),
    MYMEMORY("mymemory", "MyMemory", false);

    private final String id;
    private final String displayName;
    private final boolean requiresApiKey;

    TranslationProvider(String id, String displayName, boolean requiresApiKey) {
        this.id = id;
        this.displayName = displayName;
        this.requiresApiKey = requiresApiKey;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public boolean requiresApiKey() {
        return requiresApiKey;
    }

    public TranslationProvider next() {
        TranslationProvider[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public static TranslationProvider fromId(String value) {
        if (value == null) return null;
        for (TranslationProvider p : values()) {
            if (p.id.equalsIgnoreCase(value) || p.name().equalsIgnoreCase(value)) {
                return p;
            }
        }
        return null;
    }
}
