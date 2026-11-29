package com.waddon.mappings;

import net.minecraft.text.MutableText;

public class LocalComponent {
    private final MutableText raw;

    public LocalComponent(MutableText raw) {
        this.raw = raw;
    }

    public static LocalComponent translatable(String str) {
        return new LocalComponent(ComponentHelper.translatable(str));
    }

    public static LocalComponent translatable(String key, Object... args) {
        return new LocalComponent(ComponentHelper.translatable(key, args));
    }

    public static LocalComponent literal(String str) {
        return new LocalComponent(ComponentHelper.literal(str));
    }

    public static LocalComponent empty() {
        return new LocalComponent(ComponentHelper.empty());
    }

    public MutableText getRaw() {
        return raw;
    }
}
