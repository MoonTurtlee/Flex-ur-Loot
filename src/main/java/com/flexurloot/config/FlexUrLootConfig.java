package com.flexurloot.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FlexUrLootConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING = BUILDER
            .comment("Enable extra debug logging for FlexUrLoot.")
            .define("debugLogging", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private FlexUrLootConfig() {
    }
}
