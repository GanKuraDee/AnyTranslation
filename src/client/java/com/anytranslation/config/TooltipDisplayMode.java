package com.anytranslation.config;

public enum TooltipDisplayMode {
    REPLACE("replace"),
    APPEND("append");

    private final String id;

    TooltipDisplayMode(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public TooltipDisplayMode next() {
        TooltipDisplayMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public static TooltipDisplayMode fromId(String value) {
        if (value == null) return null;
        for (TooltipDisplayMode mode : values()) {
            if (mode.id.equalsIgnoreCase(value) || mode.name().equalsIgnoreCase(value)) {
                return mode;
            }
        }
        return null;
    }
}
