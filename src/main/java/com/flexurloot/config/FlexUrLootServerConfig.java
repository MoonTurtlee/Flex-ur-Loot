package com.flexurloot.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FlexUrLootServerConfig {
    public static final int DEFAULT_COOLDOWN_SECONDS = 2;
    public static final boolean DEFAULT_ALLOW_MULTI_ITEM_FLEX = true;
    public static final int DEFAULT_MAX_ITEMS_PER_MESSAGE = 6;
    public static final boolean DEFAULT_ENABLE_CHAT_PLACEHOLDER = true;
    public static final int DEFAULT_MAX_PLACEHOLDERS_PER_MESSAGE = 3;
    public static final boolean DEFAULT_ALLOW_FLEX_EFFECTS = true;
    public static final boolean DEFAULT_ALLOW_FLEX_SHOWCASE = true;
    public static final int DEFAULT_SHOWCASE_RADIUS_BLOCKS = 50;
    public static final boolean DEFAULT_ENABLE_CHAT_MENTIONS = true;
    public static final int DEFAULT_MAX_MENTIONS_PER_MESSAGE = 3;
    public static final int DEFAULT_MENTION_COOLDOWN_SECONDS = 5;
    public static final boolean DEFAULT_ALLOW_STORAGE_PREVIEW = true;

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
    public static final ModConfigSpec.BooleanValue ALLOW_STORAGE_PREVIEW;

    static {
        BUILDER.comment(
                "Flex ur Loot Server Configuration",
                "Balanced anti-spam limits are enabled by default (set any numeric limit to 0 for unlimited).",
                "",
                "Default balanced values:",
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
                "  mentionCooldownSeconds = 5",
                "  allowStoragePreview = true"
        ).push("limits");

        COOLDOWN_SECONDS = BUILDER
                .comment("Minimum seconds between shares per player. Default: 2 (0 = unlimited).")
                .defineInRange("cooldownSeconds", DEFAULT_COOLDOWN_SECONDS, 0, Integer.MAX_VALUE);

        ALLOW_MULTI_ITEM_FLEX = BUILDER
                .comment("Allow players to select multiple items and send them together in a single chat message. Default: true.")
                .define("allowMultiItemFlex", DEFAULT_ALLOW_MULTI_ITEM_FLEX);

        MAX_ITEMS_PER_MESSAGE = BUILDER
                .comment("Maximum number of items that can be shared together in a single chat message. Default: 6 (0 = unlimited).")
                .defineInRange("maxItemsPerMessage", DEFAULT_MAX_ITEMS_PER_MESSAGE, 0, Integer.MAX_VALUE);

        ENABLE_CHAT_PLACEHOLDER = BUILDER
                .comment("Replace item and Pokémon tokens in chat messages. Default: true.")
                .define("enableChatPlaceholder", DEFAULT_ENABLE_CHAT_PLACEHOLDER);

        MAX_PLACEHOLDERS_PER_MESSAGE = BUILDER
                .comment("Maximum number of tokens replaced in a single chat message. Default: 3 (0 = unlimited).")
                .defineInRange("maxPlaceholdersPerMessage", DEFAULT_MAX_PLACEHOLDERS_PER_MESSAGE, 0, Integer.MAX_VALUE);

        ALLOW_FLEX_EFFECTS = BUILDER
                .comment("Allow players to attach visual prestige effects (emerald, golden, flame, electric, cosmic) when flexing items. Default: true.")
                .define("allowFlexEffects", DEFAULT_ALLOW_FLEX_EFFECTS);

        ALLOW_FLEX_SHOWCASE = BUILDER
                .comment("Trigger the compact top-center HUD alert when a single emerald/golden/flame/electric/cosmic item is flexed near players. Default: true.")
                .define("allowFlexShowcase", DEFAULT_ALLOW_FLEX_SHOWCASE);

        SHOWCASE_RADIUS_BLOCKS = BUILDER
                .comment("Maximum distance in blocks from the flexing player to trigger the top-center HUD alert. Default: 50.")
                .defineInRange("showcaseRadiusBlocks", DEFAULT_SHOWCASE_RADIUS_BLOCKS, 1, 1000);

        ENABLE_CHAT_MENTIONS = BUILDER
                .comment("Highlight @player mentions in chat and notify mentioned players. Default: true.")
                .define("enableChatMentions", DEFAULT_ENABLE_CHAT_MENTIONS);

        MAX_MENTIONS_PER_MESSAGE = BUILDER
                .comment("Maximum number of @player mentions processed in a single chat message. Default: 3 (0 = unlimited).")
                .defineInRange("maxMentionsPerMessage", DEFAULT_MAX_MENTIONS_PER_MESSAGE, 0, Integer.MAX_VALUE);

        MENTION_COOLDOWN_SECONDS = BUILDER
                .comment("Minimum seconds between mention notification pings per sender. Default: 5 (0 = unlimited).")
                .defineInRange("mentionCooldownSeconds", DEFAULT_MENTION_COOLDOWN_SECONDS, 0, Integer.MAX_VALUE);

        ALLOW_STORAGE_PREVIEW = BUILDER
                .comment("Allow players to click shared backpacks, shulker boxes, bundles, and other storage items in chat to view a read-only snapshot of their contents. Default: true.")
                .define("allowStoragePreview", DEFAULT_ALLOW_STORAGE_PREVIEW);

        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private static volatile int cachedCooldownSeconds = DEFAULT_COOLDOWN_SECONDS;
    private static volatile boolean cachedAllowMultiItemFlex = DEFAULT_ALLOW_MULTI_ITEM_FLEX;
    private static volatile int cachedMaxItemsPerMessage = DEFAULT_MAX_ITEMS_PER_MESSAGE;
    private static volatile boolean cachedEnableChatPlaceholder = DEFAULT_ENABLE_CHAT_PLACEHOLDER;
    private static volatile int cachedMaxPlaceholdersPerMessage = DEFAULT_MAX_PLACEHOLDERS_PER_MESSAGE;
    private static volatile boolean cachedAllowFlexEffects = DEFAULT_ALLOW_FLEX_EFFECTS;
    private static volatile boolean cachedAllowFlexShowcase = DEFAULT_ALLOW_FLEX_SHOWCASE;
    private static volatile int cachedShowcaseRadiusBlocks = DEFAULT_SHOWCASE_RADIUS_BLOCKS;
    private static volatile boolean cachedEnableChatMentions = DEFAULT_ENABLE_CHAT_MENTIONS;
    private static volatile int cachedMaxMentionsPerMessage = DEFAULT_MAX_MENTIONS_PER_MESSAGE;
    private static volatile int cachedMentionCooldownSeconds = DEFAULT_MENTION_COOLDOWN_SECONDS;
    private static volatile boolean cachedAllowStoragePreview = DEFAULT_ALLOW_STORAGE_PREVIEW;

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
        cachedAllowStoragePreview = ALLOW_STORAGE_PREVIEW.getAsBoolean();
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

    public static boolean isStoragePreviewAllowed() {
        return cachedAllowStoragePreview;
    }

    public static void save() {
        if (SPEC.isLoaded()) {
            SPEC.save();
            refreshCache();
        }
    }

    public static void applyDefaultPreset() {
        COOLDOWN_SECONDS.set(DEFAULT_COOLDOWN_SECONDS);
        ALLOW_MULTI_ITEM_FLEX.set(DEFAULT_ALLOW_MULTI_ITEM_FLEX);
        MAX_ITEMS_PER_MESSAGE.set(DEFAULT_MAX_ITEMS_PER_MESSAGE);
        ENABLE_CHAT_PLACEHOLDER.set(DEFAULT_ENABLE_CHAT_PLACEHOLDER);
        MAX_PLACEHOLDERS_PER_MESSAGE.set(DEFAULT_MAX_PLACEHOLDERS_PER_MESSAGE);
        ALLOW_FLEX_EFFECTS.set(DEFAULT_ALLOW_FLEX_EFFECTS);
        ALLOW_FLEX_SHOWCASE.set(DEFAULT_ALLOW_FLEX_SHOWCASE);
        SHOWCASE_RADIUS_BLOCKS.set(DEFAULT_SHOWCASE_RADIUS_BLOCKS);
        ENABLE_CHAT_MENTIONS.set(DEFAULT_ENABLE_CHAT_MENTIONS);
        MAX_MENTIONS_PER_MESSAGE.set(DEFAULT_MAX_MENTIONS_PER_MESSAGE);
        MENTION_COOLDOWN_SECONDS.set(DEFAULT_MENTION_COOLDOWN_SECONDS);
        ALLOW_STORAGE_PREVIEW.set(DEFAULT_ALLOW_STORAGE_PREVIEW);
        save();
    }

    public static void applyUnlimitedPreset() {
        COOLDOWN_SECONDS.set(0);
        ALLOW_MULTI_ITEM_FLEX.set(true);
        MAX_ITEMS_PER_MESSAGE.set(0);
        ENABLE_CHAT_PLACEHOLDER.set(true);
        MAX_PLACEHOLDERS_PER_MESSAGE.set(0);
        ALLOW_FLEX_EFFECTS.set(true);
        ALLOW_FLEX_SHOWCASE.set(true);
        SHOWCASE_RADIUS_BLOCKS.set(DEFAULT_SHOWCASE_RADIUS_BLOCKS);
        ENABLE_CHAT_MENTIONS.set(true);
        MAX_MENTIONS_PER_MESSAGE.set(0);
        MENTION_COOLDOWN_SECONDS.set(0);
        ALLOW_STORAGE_PREVIEW.set(true);
        save();
    }

    public static void applyPublicPreset() {
        applyDefaultPreset();
    }
}
