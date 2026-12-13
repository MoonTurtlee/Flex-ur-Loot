package com.flexurloot.config;

import java.util.Locale;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class FlexUrLootClientConfig {
    private static final boolean DEFAULT_FULLSCREEN_SHOWCASE = false;
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // --- Chat ---
    public static final ModConfigSpec.IntValue CHAT_ICON_SIZE;
    public static final ModConfigSpec.BooleanValue CHAT_SHOW_STACK_COUNT;
    public static final ModConfigSpec.BooleanValue CHAT_SHOW_DURABILITY_BAR;
    public static final ModConfigSpec.BooleanValue CHAT_SHOW_FLEX_EFFECTS;
    public static final ModConfigSpec.BooleanValue CHAT_SHOW_FULLSCREEN_SHOWCASE;
    public static final ModConfigSpec.BooleanValue CHAT_MENTION_SOUND;
    public static final ModConfigSpec.BooleanValue CHAT_MENTION_ACTIONBAR;

    // --- TrayBar ---
    public static final ModConfigSpec.BooleanValue SHOW_SELECTION_TRAY;
    public static final ModConfigSpec.EnumValue<TrayPosition> TRAY_POSITION;
    public static final ModConfigSpec.IntValue TRAY_MARGIN_Y;
    public static final ModConfigSpec.IntValue MAX_VISIBLE_TRAY_SLOTS;
    public static final ModConfigSpec.BooleanValue SHOW_OVERFLOW_BADGE;
    public static final ModConfigSpec.ConfigValue<String> ACCENT_COLOR;
    public static final ModConfigSpec.IntValue TRAY_OPACITY;
    public static final ModConfigSpec.BooleanValue SHOW_TRAY_BORDER;
    public static final ModConfigSpec.BooleanValue TRAY_SHOW_STACK_COUNT;
    public static final ModConfigSpec.BooleanValue TRAY_SHOW_DURABILITY_BAR;

    // --- Inventory Selection ---
    public static final ModConfigSpec.BooleanValue HIGHLIGHT_SELECTED_SLOTS;
    public static final ModConfigSpec.EnumValue<SlotHighlightStyle> SLOT_HIGHLIGHT_STYLE;
    public static final ModConfigSpec.ConfigValue<String> SLOT_HIGHLIGHT_COLOR;
    public static final ModConfigSpec.IntValue SLOT_HIGHLIGHT_OPACITY;
    public static final ModConfigSpec.BooleanValue PLAY_SOUND_FEEDBACK;

    static {
        BUILDER.comment("Visual settings for flexed item icons inside chat messages.").push("chat");
        CHAT_ICON_SIZE = BUILDER
                .comment("Rendered size (in pixels) of flexed item icons inside chat lines (6 to 12, default 8).")
                .defineInRange("chatIconSize", 8, 6, 12);
        CHAT_SHOW_STACK_COUNT = BUILDER
                .comment("Show the item stack count on flexed item icons in chat (client-only visual preference).")
                .define("chatShowStackCount", true);
        CHAT_SHOW_DURABILITY_BAR = BUILDER
                .comment("Show the durability bar on damaged flexed items in chat (client-only visual preference).")
                .define("chatShowDurabilityBar", true);
        CHAT_SHOW_FLEX_EFFECTS = BUILDER
                .comment("Render flashy animated visual effects around flexed items in chat (client-only visual preference).")
                .define("chatShowFlexEffects", true);
        CHAT_SHOW_FULLSCREEN_SHOWCASE = BUILDER
                .comment("Show HUD/full-screen animations for shared items, including chat replays. Off by default (client-only).")
                .define("chatShowFullscreenShowcase", DEFAULT_FULLSCREEN_SHOWCASE);
        CHAT_MENTION_SOUND = BUILDER
                .comment("Play a ping sound when another player mentions you with @name in chat.")
                .define("chatMentionSound", true);
        CHAT_MENTION_ACTIONBAR = BUILDER
                .comment("Show a subtle action bar notice when another player mentions you with @name in chat.")
                .define("chatMentionActionbar", true);
        BUILDER.pop();

        BUILDER.comment("Visual settings for the floating multi-item TrayBar.").push("traybar");
        SHOW_SELECTION_TRAY = BUILDER
                .comment("Show the floating multi-item TrayBar in inventory/container screens. When false, you can still select slots and press Enter to send.")
                .define("showSelectionTray", true);
        TRAY_POSITION = BUILDER
                .comment("Where to place the multi-item TrayBar on inventory/container screens.")
                .defineEnum("trayPosition", TrayPosition.BOTTOM);
        TRAY_MARGIN_Y = BUILDER
                .comment("Vertical margin (in pixels) between the screen edge and the TrayBar.")
                .defineInRange("trayMarginY", 8, 0, 64);
        MAX_VISIBLE_TRAY_SLOTS = BUILDER
                .comment("Maximum number of item icons shown at once in the TrayBar before grouping the rest under +N.")
                .defineInRange("maxVisibleTraySlots", 6, 1, 12);
        SHOW_OVERFLOW_BADGE = BUILDER
                .comment("Show the +N overflow indicator in the TrayBar when more items are selected than fit visually.")
                .define("showOverflowBadge", true);
        ACCENT_COLOR = BUILDER
                .comment("Hex RGB color (#RRGGBB) used for the TrayBar border and +N badge.")
                .define("accentColor", "#4CC9F0", FlexUrLootClientConfig::isValidHexColor);
        TRAY_OPACITY = BUILDER
                .comment("Background opacity percentage (0 to 100) for the TrayBar. 0 hides the background completely.")
                .defineInRange("trayOpacity", 78, 0, 100);
        SHOW_TRAY_BORDER = BUILDER
                .comment("Draw the accent border around the TrayBar.")
                .define("showTrayBorder", true);
        TRAY_SHOW_STACK_COUNT = BUILDER
                .comment("Show the item stack count on icons inside the TrayBar.")
                .define("trayShowStackCount", true);
        TRAY_SHOW_DURABILITY_BAR = BUILDER
                .comment("Show the durability bar on damaged icons inside the TrayBar.")
                .define("trayShowDurabilityBar", true);
        BUILDER.pop();

        BUILDER.comment("Visual and audio settings for selecting slots inside inventories and containers.").push("inventory");
        HIGHLIGHT_SELECTED_SLOTS = BUILDER
                .comment("Highlight selected slots inside inventories and containers.")
                .define("highlightSelectedSlots", true);
        SLOT_HIGHLIGHT_STYLE = BUILDER
                .comment("Visual style of selected slot highlights inside inventories/containers.")
                .defineEnum("slotHighlightStyle", SlotHighlightStyle.BORDER_AND_FILL);
        SLOT_HIGHLIGHT_COLOR = BUILDER
                .comment("Hex RGB color (#RRGGBB) used to highlight selected slots inside inventories/containers.")
                .define("slotHighlightColor", "#4CC9F0", FlexUrLootClientConfig::isValidHexColor);
        SLOT_HIGHLIGHT_OPACITY = BUILDER
                .comment("Fill tint opacity percentage (0 to 100) for highlighted inventory slots.")
                .defineInRange("slotHighlightOpacity", 28, 0, 100);
        PLAY_SOUND_FEEDBACK = BUILDER
                .comment("Play a subtle UI click sound when flexing or selecting items.")
                .define("playSoundFeedback", true);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    // Cached primitives refreshed on config load/reload/UI edit so render loops do zero TOML lookups or hex parsing
    private static volatile int cachedChatIconSize = 8;
    private static volatile boolean cachedChatShowStackCount = true;
    private static volatile boolean cachedChatShowDurabilityBar = true;
    private static volatile boolean cachedChatShowFlexEffects = true;
    private static volatile boolean cachedChatShowFullscreenShowcase = DEFAULT_FULLSCREEN_SHOWCASE;
    private static volatile boolean cachedChatMentionSound = true;
    private static volatile boolean cachedChatMentionActionbar = true;

    private static volatile boolean cachedShowSelectionTray = true;
    private static volatile TrayPosition cachedTrayPosition = TrayPosition.BOTTOM;
    private static volatile int cachedTrayMarginY = 8;
    private static volatile int cachedMaxVisibleTraySlots = 6;
    private static volatile boolean cachedShowOverflowBadge = true;
    private static volatile int cachedAccentRgb = 0x4CC9F0;
    private static volatile int cachedTrayOpacityPercent = 78;
    private static volatile boolean cachedShowTrayBorder = true;
    private static volatile boolean cachedTrayShowStackCount = true;
    private static volatile boolean cachedTrayShowDurabilityBar = true;

    private static volatile boolean cachedHighlightSelectedSlots = true;
    private static volatile SlotHighlightStyle cachedSlotHighlightStyle = SlotHighlightStyle.BORDER_AND_FILL;
    private static volatile int cachedSlotHighlightRgb = 0x4CC9F0;
    private static volatile int cachedSlotHighlightOpacityPercent = 28;
    private static volatile boolean cachedPlaySoundFeedback = true;

    private FlexUrLootClientConfig() {
    }

    public static void refreshCache() {
        if (!SPEC.isLoaded()) {
            return;
        }
        cachedChatIconSize = CHAT_ICON_SIZE.getAsInt();
        cachedChatShowStackCount = CHAT_SHOW_STACK_COUNT.getAsBoolean();
        cachedChatShowDurabilityBar = CHAT_SHOW_DURABILITY_BAR.getAsBoolean();
        cachedChatShowFlexEffects = CHAT_SHOW_FLEX_EFFECTS.getAsBoolean();
        cachedChatShowFullscreenShowcase = CHAT_SHOW_FULLSCREEN_SHOWCASE.getAsBoolean();
        cachedChatMentionSound = CHAT_MENTION_SOUND.getAsBoolean();
        cachedChatMentionActionbar = CHAT_MENTION_ACTIONBAR.getAsBoolean();

        cachedShowSelectionTray = SHOW_SELECTION_TRAY.getAsBoolean();
        cachedTrayPosition = TRAY_POSITION.get();
        cachedTrayMarginY = TRAY_MARGIN_Y.getAsInt();
        cachedMaxVisibleTraySlots = MAX_VISIBLE_TRAY_SLOTS.getAsInt();
        cachedShowOverflowBadge = SHOW_OVERFLOW_BADGE.getAsBoolean();
        cachedAccentRgb = parseHexRgb(ACCENT_COLOR.get(), 0x4CC9F0);
        cachedTrayOpacityPercent = TRAY_OPACITY.getAsInt();
        cachedShowTrayBorder = SHOW_TRAY_BORDER.getAsBoolean();
        cachedTrayShowStackCount = TRAY_SHOW_STACK_COUNT.getAsBoolean();
        cachedTrayShowDurabilityBar = TRAY_SHOW_DURABILITY_BAR.getAsBoolean();

        cachedHighlightSelectedSlots = HIGHLIGHT_SELECTED_SLOTS.getAsBoolean();
        cachedSlotHighlightStyle = SLOT_HIGHLIGHT_STYLE.get();
        cachedSlotHighlightRgb = parseHexRgb(SLOT_HIGHLIGHT_COLOR.get(), 0x4CC9F0);
        cachedSlotHighlightOpacityPercent = SLOT_HIGHLIGHT_OPACITY.getAsInt();
        cachedPlaySoundFeedback = PLAY_SOUND_FEEDBACK.getAsBoolean();
    }

    // --- Chat getters (O(1) cached field reads) ---
    public static int getChatIconSize() {
        return cachedChatIconSize;
    }

    public static boolean isChatShowStackCount() {
        return cachedChatShowStackCount;
    }

    public static boolean isChatShowDurabilityBar() {
        return cachedChatShowDurabilityBar;
    }

    public static boolean isChatShowFlexEffects() {
        return cachedChatShowFlexEffects;
    }

    public static boolean isChatShowFullscreenShowcase() {
        return cachedChatShowFullscreenShowcase;
    }

    public static boolean isChatMentionSound() {
        return cachedChatMentionSound;
    }

    public static boolean isChatMentionActionbar() {
        return cachedChatMentionActionbar;
    }

    // --- TrayBar getters ---
    public static boolean isShowSelectionTray() {
        return cachedShowSelectionTray;
    }

    public static TrayPosition getTrayPosition() {
        return cachedTrayPosition;
    }

    public static int getTrayMarginY() {
        return cachedTrayMarginY;
    }

    public static int getMaxVisibleTraySlots() {
        return cachedMaxVisibleTraySlots;
    }

    public static boolean isShowOverflowBadge() {
        return cachedShowOverflowBadge;
    }

    public static int getAccentRgb() {
        return cachedAccentRgb;
    }

    public static int getTrayOpacityPercent() {
        return cachedTrayOpacityPercent;
    }

    public static boolean isShowTrayBorder() {
        return cachedShowTrayBorder;
    }

    public static boolean isTrayShowStackCount() {
        return cachedTrayShowStackCount;
    }

    public static boolean isTrayShowDurabilityBar() {
        return cachedTrayShowDurabilityBar;
    }

    // --- Inventory getters ---
    public static boolean isHighlightSelectedSlots() {
        return cachedHighlightSelectedSlots;
    }

    public static SlotHighlightStyle getSlotHighlightStyle() {
        return cachedSlotHighlightStyle;
    }

    public static int getSlotHighlightRgb() {
        return cachedSlotHighlightRgb;
    }

    public static int getSlotHighlightOpacityPercent() {
        return cachedSlotHighlightOpacityPercent;
    }

    public static boolean isPlaySoundFeedback() {
        return cachedPlaySoundFeedback;
    }

    public static int withAlpha(int rgb, int alpha) {
        int clampedAlpha = Math.max(0, Math.min(255, alpha));
        return (clampedAlpha << 24) | (rgb & 0xFFFFFF);
    }

    public static boolean isValidHexColor(Object value) {
        if (!(value instanceof String str)) {
            return false;
        }
        String trimmed = str.trim();
        if (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.length() != 6) {
            return false;
        }
        for (int i = 0; i < 6; i++) {
            char c = trimmed.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) {
                return false;
            }
        }
        return true;
    }

    public static int parseHexRgb(String raw, int fallback) {
        if (raw == null) {
            return fallback;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        }
        try {
            return Integer.parseInt(trimmed.toUpperCase(Locale.ROOT), 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static void resetDefaults() {
        CHAT_ICON_SIZE.set(8);
        CHAT_SHOW_STACK_COUNT.set(true);
        CHAT_SHOW_DURABILITY_BAR.set(true);
        CHAT_SHOW_FLEX_EFFECTS.set(true);
        CHAT_SHOW_FULLSCREEN_SHOWCASE.set(DEFAULT_FULLSCREEN_SHOWCASE);
        CHAT_MENTION_SOUND.set(true);
        CHAT_MENTION_ACTIONBAR.set(true);

        SHOW_SELECTION_TRAY.set(true);
        TRAY_POSITION.set(TrayPosition.BOTTOM);
        TRAY_MARGIN_Y.set(8);
        MAX_VISIBLE_TRAY_SLOTS.set(6);
        SHOW_OVERFLOW_BADGE.set(true);
        ACCENT_COLOR.set("#4CC9F0");
        TRAY_OPACITY.set(78);
        SHOW_TRAY_BORDER.set(true);
        TRAY_SHOW_STACK_COUNT.set(true);
        TRAY_SHOW_DURABILITY_BAR.set(true);

        HIGHLIGHT_SELECTED_SLOTS.set(true);
        SLOT_HIGHLIGHT_STYLE.set(SlotHighlightStyle.BORDER_AND_FILL);
        SLOT_HIGHLIGHT_COLOR.set("#4CC9F0");
        SLOT_HIGHLIGHT_OPACITY.set(28);
        PLAY_SOUND_FEEDBACK.set(true);

        if (SPEC.isLoaded()) {
            SPEC.save();
            refreshCache();
        }
    }

    public enum TrayPosition {
        BOTTOM,
        TOP
    }

    public enum SlotHighlightStyle {
        BORDER_AND_FILL,
        BORDER_ONLY,
        FILL_ONLY
    }
}
