package com.flexurloot.flex;

import com.flexurloot.FlexUrLoot;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public enum FlexEffect {
    AUTO("auto", FlexUrLoot.id("icon"), 0x66E3FF),
    NONE("none", FlexUrLoot.id("icon"), 0xA0A8B8),
    EMERALD("emerald", FlexUrLoot.id("icon_emerald"), 0x2EE59D),
    GOLDEN("golden", FlexUrLoot.id("icon_golden"), 0xFFD166),
    FLAME("flame", FlexUrLoot.id("icon_flame"), 0xFF7B29),
    ELECTRIC("electric", FlexUrLoot.id("icon_electric"), 0x4CE8FF),
    COSMIC("cosmic", FlexUrLoot.id("icon_cosmic"), 0xC77DFF);

    private static final FlexEffect[] VALUES = values();
    private static final Map<String, FlexEffect> BY_ID = new HashMap<>(VALUES.length * 2);
    private static final Map<ResourceLocation, FlexEffect> BY_FONT = new HashMap<>(VALUES.length * 2);

    static {
        for (FlexEffect effect : VALUES) {
            BY_ID.put(effect.id, effect);
            if (effect != AUTO) {
                BY_FONT.put(effect.fontId, effect);
            }
        }
    }

    private final String id;
    private final ResourceLocation fontId;
    private final int previewRgb;

    FlexEffect(String id, ResourceLocation fontId, int previewRgb) {
        this.id = id;
        this.fontId = fontId;
        this.previewRgb = previewRgb;
    }

    public String id() {
        return this.id;
    }

    public ResourceLocation fontId() {
        return this.fontId;
    }

    public int previewRgb() {
        return this.previewRgb;
    }

    public boolean isAnimated() {
        return this != NONE && this != AUTO;
    }

    public boolean hasShowcase() {
        return this.isAnimated();
    }

    public boolean hasFullScreenShowcase() {
        return this == COSMIC;
    }

    public FlexEffect next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    public FlexEffect resolveFor(ItemStack stack) {
        if (this != AUTO) {
            return this;
        }
        return resolveAutoFor(stack);
    }

    public static FlexEffect resolveAutoFor(ItemStack stack) {
        return ItemPrestigeEvaluator.evaluateEffect(stack);
    }

    public static FlexEffect fromId(String raw) {
        if (raw == null || raw.isBlank()) {
            return AUTO;
        }
        return BY_ID.getOrDefault(raw.trim().toLowerCase(Locale.ROOT), NONE);
    }

    public static FlexEffect fromFont(ResourceLocation font) {
        if (font == null || !FlexUrLoot.MOD_ID.equals(font.getNamespace())) {
            return null;
        }
        return BY_FONT.get(font);
    }
}
