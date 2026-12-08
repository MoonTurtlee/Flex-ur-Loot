package com.itemflex.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ItemFlexConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING = BUILDER
            .comment("Enable extra debug logging for ItemFlex.")
            .define("debugLogging", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ItemFlexConfig() {
    }
}
