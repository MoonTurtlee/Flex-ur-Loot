package com.flexurloot.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FlexUrLootServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue COOLDOWN_SECONDS;
    public static final ModConfigSpec.BooleanValue ALLOW_MULTI_ITEM_FLEX;
    public static final ModConfigSpec.IntValue MAX_ITEMS_PER_MESSAGE;
    public static final ModConfigSpec.BooleanValue ENABLE_CHAT_PLACEHOLDER;
    public static final ModConfigSpec.IntValue MAX_PLACEHOLDERS_PER_MESSAGE;
    public static final ModConfigSpec.BooleanValue ALLOW_FLEX_EFFECTS;
    public static final ModConfigSpec.BooleanValue ALLOW_FLEX_SHOWCASE;
    public static final ModConfigSpec.IntValue SHOWCASE_RADIUS_BLOCKS;
    public static final ModConfigSpec.BooleanValue ENABLE_CHAT_MENTIONS;
    public static final ModConfigSpec.IntValue MAX_MENTIONS_PER_MESSAGE;
    public static final ModConfigSpec.IntValue MENTION_COOLDOWN_SECONDS;

    static {
        BUILDER.comment(
                "Flex ur Loot Server Configuration",
                "All limits are disabled (0 = unlimited) by default for singleplayer and private servers.",
                "",
                "Recommended values for public multiplayer servers:",
                "  cooldownSeconds = 2",
                "  allowMultiItemFlex = true",
                "  maxItemsPerMessage = 6",
                "  enableChatPlaceholder = true",
                "  maxPlaceholdersPerMessage = 3",
                "  allowFlexEffects = true",
                "  allowFlexShowcase = true",
                "  showcaseRadiusBlocks = 50",
                "  enableChatMentions = true",
                "  maxMentionsPerMessage = 3",
                "  mentionCooldownSeconds = 5"
        ).push("limits");

        COOLDOWN_SECONDS = BUILDER
                .comment("Minimum seconds between shares per player. 0 = unlimited (default). Recommended for public servers: 2.")
                .defineInRange("cooldownSeconds", 0, 0, Integer.MAX_VALUE);

        ALLOW_MULTI_ITEM_FLEX = BUILDER
                .comment("Allow players to select multiple items and send them together in a single chat message. Default: true.")
                .define("allowMultiItemFlex", true);

        MAX_ITEMS_PER_MESSAGE = BUILDER
                .comment("Maximum number of items that can be shared together in a single chat message. 0 = unlimited (default). Recommended for public servers: 6.")
                .defineInRange("maxItemsPerMessage", 0, 0, Integer.MAX_VALUE);

        ENABLE_CHAT_PLACEHOLDER = BUILDER
                .comment("Replace item and Pokémon tokens in chat messages. Default: true.")
                .define("enableChatPlaceholder", true);

        MAX_PLACEHOLDERS_PER_MESSAGE = BUILDER
                .comment("Maximum number of tokens replaced in a single chat message. 0 = unlimited (default). Recommended for public servers: 3.")
                .defineInRange("maxPlaceholdersPerMessage", 0, 0, Integer.MAX_VALUE);

        ALLOW_FLEX_EFFECTS = BUILDER
                .comment("Allow players to attach flashy visual effects (emerald, golden, flame, electric, cosmic) when flexing items. Default: true.")
                .define("allowFlexEffects", true);

        ALLOW_FLEX_SHOWCASE = BUILDER
                .comment("Trigger the HUD/full-screen showcase animation when a single emerald/golden/flame/electric/cosmic item is flexed near players. Default: true.")
                .define("allowFlexShowcase", true);

        SHOWCASE_RADIUS_BLOCKS = BUILDER
                .comment("Maximum distance in blocks from the flexing player to trigger the full-screen showcase animation. Default: 50.")
                .defineInRange("showcaseRadiusBlocks", 50, 1, 1000);

        ENABLE_CHAT_MENTIONS = BUILDER
                .comment("Highlight @player mentions in chat and notify mentioned players. Default: true.")
                .define("enableChatMentions", true);

        MAX_MENTIONS_PER_MESSAGE = BUILDER
                .comment("Maximum number of @player mentions processed in a single chat message. 0 = unlimited (default). Recommended for public servers: 3.")
                .defineInRange("maxMentionsPerMessage", 0, 0, Integer.MAX_VALUE);

        MENTION_COOLDOWN_SECONDS = BUILDER
                .comment("Minimum seconds between mention notification pings per sender. 0 = unlimited (default). Recommended for public servers: 5.")
                .defineInRange("mentionCooldownSeconds", 0, 0, Integer.MAX_VALUE);

        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private static volatile int cachedCooldownSeconds = 0;
    private static volatile boolean cachedAllowMultiItemFlex = true;
    private static volatile int cachedMaxItemsPerMessage = 0;
    private static volatile boolean cachedEnableChatPlaceholder = true;
    private static volatile int cachedMaxPlaceholdersPerMessage = 0;
    private static volatile boolean cachedAllowFlexEffects = true;
    private static volatile boolean cachedAllowFlexShowcase = true;
    private static volatile int cachedShowcaseRadiusBlocks = 50;
    private static volatile boolean cachedEnableChatMentions = true;
    private static volatile int cachedMaxMentionsPerMessage = 0;
    private static volatile int cachedMentionCooldownSeconds = 0;

    private FlexUrLootServerConfig() {
    }

    public static void refreshCache() {
        if (!SPEC.isLoaded()) {
            return;
        }
        cachedCooldownSeconds = COOLDOWN_SECONDS.getAsInt();
        cachedAllowMultiItemFlex = ALLOW_MULTI_ITEM_FLEX.getAsBoolean();
        cachedMaxItemsPerMessage = MAX_ITEMS_PER_MESSAGE.getAsInt();
        cachedEnableChatPlaceholder = ENABLE_CHAT_PLACEHOLDER.getAsBoolean();
        cachedMaxPlaceholdersPerMessage = MAX_PLACEHOLDERS_PER_MESSAGE.getAsInt();
        cachedAllowFlexEffects = ALLOW_FLEX_EFFECTS.getAsBoolean();
        cachedAllowFlexShowcase = ALLOW_FLEX_SHOWCASE.getAsBoolean();
        cachedShowcaseRadiusBlocks = SHOWCASE_RADIUS_BLOCKS.getAsInt();
        cachedEnableChatMentions = ENABLE_CHAT_MENTIONS.getAsBoolean();
        cachedMaxMentionsPerMessage = MAX_MENTIONS_PER_MESSAGE.getAsInt();
        cachedMentionCooldownSeconds = MENTION_COOLDOWN_SECONDS.getAsInt();
    }

    public static int getCooldownSeconds() {
        return cachedCooldownSeconds;
    }

    public static boolean isMultiItemFlexAllowed() {
        return cachedAllowMultiItemFlex;
    }

    public static int getMaxItemsPerMessage() {
        return cachedMaxItemsPerMessage;
    }

    public static boolean isChatPlaceholderEnabled() {
        return cachedEnableChatPlaceholder;
    }

    public static int getMaxPlaceholdersPerMessage() {
        return cachedMaxPlaceholdersPerMessage;
    }

    public static boolean isFlexEffectsAllowed() {
        return cachedAllowFlexEffects;
    }

    public static boolean isFlexShowcaseAllowed() {
        return cachedAllowFlexShowcase;
    }

    public static int getShowcaseRadiusBlocks() {
        return cachedShowcaseRadiusBlocks;
    }

    public static boolean isChatMentionsEnabled() {
        return cachedEnableChatMentions;
    }

    public static int getMaxMentionsPerMessage() {
        return cachedMaxMentionsPerMessage;
    }

    public static int getMentionCooldownSeconds() {
        return cachedMentionCooldownSeconds;
    }

    public static void save() {
        if (SPEC.isLoaded()) {
            SPEC.save();
            refreshCache();
        }
    }

    public static void applyUnlimitedPreset() {
        COOLDOWN_SECONDS.set(0);
        ALLOW_MULTI_ITEM_FLEX.set(true);
        MAX_ITEMS_PER_MESSAGE.set(0);
        ENABLE_CHAT_PLACEHOLDER.set(true);
        MAX_PLACEHOLDERS_PER_MESSAGE.set(0);
        ALLOW_FLEX_EFFECTS.set(true);
        ALLOW_FLEX_SHOWCASE.set(true);
        SHOWCASE_RADIUS_BLOCKS.set(50);
        ENABLE_CHAT_MENTIONS.set(true);
        MAX_MENTIONS_PER_MESSAGE.set(0);
        MENTION_COOLDOWN_SECONDS.set(0);
        save();
    }

    public static void applyPublicPreset() {
        COOLDOWN_SECONDS.set(2);
        ALLOW_MULTI_ITEM_FLEX.set(true);
        MAX_ITEMS_PER_MESSAGE.set(6);
        ENABLE_CHAT_PLACEHOLDER.set(true);
        MAX_PLACEHOLDERS_PER_MESSAGE.set(3);
        ALLOW_FLEX_EFFECTS.set(true);
        ALLOW_FLEX_SHOWCASE.set(true);
        SHOWCASE_RADIUS_BLOCKS.set(50);
        ENABLE_CHAT_MENTIONS.set(true);
        MAX_MENTIONS_PER_MESSAGE.set(3);
        MENTION_COOLDOWN_SECONDS.set(5);
        save();
    }
}
