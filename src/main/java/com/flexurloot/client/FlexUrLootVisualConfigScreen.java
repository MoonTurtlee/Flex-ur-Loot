package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.FlexEffect;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class FlexUrLootVisualConfigScreen extends Screen {
    private static final int PANEL_WIDTH = 340;
    private static final int PANEL_PADDING_X = 10;
    private static final int COL_GAP = 8;
    private static final int COL_WIDTH = (PANEL_WIDTH - PANEL_PADDING_X * 2 - COL_GAP) / 2; // 156
    private static final int ROW_HEIGHT = 17;
    private static final int ROW_STEP = 20;

    private static final int PREVIEW_Y = 17;
    private static final int PREVIEW_HEIGHT = 56;
    private static final int TAB_Y = 77;
    private static final int TAB_HEIGHT = 17;
    private static final int PANEL_Y = TAB_Y + TAB_HEIGHT; // 94
    private static final int PANEL_HEIGHT = 112;           // 94..206
    private static final int CONTENT_START_Y = PANEL_Y + 6;
    private static final int PREVIEW_SIMULATED_TOTAL = 12;

    private static final int PANEL_BG = 0xCC14161D;
    private static final int PANEL_BORDER = 0xFF4A5268;
    private static final int TAB_INACTIVE_BG = 0x990D0F15;
    private static final int TAB_HOVER_BG = 0xBB1B1F2B;

    private static final List<ColorPreset> COLOR_PRESETS = List.of(
            new ColorPreset("cyan", "#4CC9F0"),
            new ColorPreset("gold", "#FFD166"),
            new ColorPreset("emerald", "#3DDC97"),
            new ColorPreset("amethyst", "#B57BFF"),
            new ColorPreset("ruby", "#FF5C77"),
            new ColorPreset("silver", "#E6ECF5")
    );

    private final ModContainer modContainer;
    private final Screen parent;
    private final List<ItemStack> previewItems;
    private ConfigTab activeTab = ConfigTab.CHAT;

    public FlexUrLootVisualConfigScreen(ModContainer modContainer, Screen parent) {
        super(Component.translatable("gui.flexurloot.visual_config.title"));
        this.modContainer = modContainer;
        this.parent = parent;
        this.previewItems = createPreviewItems();
    }

    private static List<ItemStack> createPreviewItems() {
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        ItemStack apples = new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 16);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.setDamageValue(950);
        ItemStack chest = new ItemStack(Items.CHEST);
        ItemStack bow = new ItemStack(Items.BOW);
        ItemStack enderPearl = new ItemStack(Items.ENDER_PEARL, 8);
        ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
        ItemStack elytra = new ItemStack(Items.ELYTRA);
        elytra.setDamageValue(180);
        ItemStack diamond = new ItemStack(Items.DIAMOND, 32);
        ItemStack beacon = new ItemStack(Items.BEACON);
        return List.of(sword, apples, pickaxe, chest, bow, enderPearl, totem, elytra, diamond, beacon);
    }

    private int panelWidth() {
        return Math.min(PANEL_WIDTH, this.width - 16);
    }

    private int panelX() {
        return (this.width - panelWidth()) / 2;
    }

    @Override
    protected void init() {
        int panelW = panelWidth();
        int panelLeft = panelX();

        // 3 clear folder-style navigation tabs connected to the settings panel
        int tabGap = 3;
        int tabWidth = (panelW - tabGap * 2) / 3;
        int lastTabWidth = panelW - tabWidth * 2 - tabGap * 2;

        addRenderableWidget(new TabHeaderButton(
                panelLeft, TAB_Y, tabWidth, TAB_HEIGHT,
                Component.translatable("gui.flexurloot.visual_config.tab.chat"),
                ConfigTab.CHAT
        ));
        addRenderableWidget(new TabHeaderButton(
                panelLeft + tabWidth + tabGap, TAB_Y, tabWidth, TAB_HEIGHT,
                Component.translatable("gui.flexurloot.visual_config.tab.tray"),
                ConfigTab.TRAYBAR
        ));
        addRenderableWidget(new TabHeaderButton(
                panelLeft + (tabWidth + tabGap) * 2, TAB_Y, lastTabWidth, TAB_HEIGHT,
                Component.translatable("gui.flexurloot.visual_config.tab.inventory"),
                ConfigTab.INVENTORY
        ));

        int colW = Math.min(COL_WIDTH, (panelW - PANEL_PADDING_X * 2 - COL_GAP) / 2);
        int leftColX = panelLeft + (panelW - (colW * 2 + COL_GAP)) / 2;
        int rightColX = leftColX + colW + COL_GAP;

        switch (this.activeTab) {
            case CHAT -> initChatTab(leftColX, rightColX, colW, CONTENT_START_Y);
            case TRAYBAR -> initTrayTab(leftColX, rightColX, colW, CONTENT_START_Y);
            case INVENTORY -> initInventoryTab(leftColX, rightColX, colW, CONTENT_START_Y);
        }

        // Footer buttons
        int footerY = Math.max(PANEL_Y + PANEL_HEIGHT + 6, this.height - 26);
        int guideW = 58;
        int resetW = 78;
        int advancedW = 112;
        int doneW = 74;
        int footerGap = 6;
        int footerTotalW = guideW + footerGap + resetW + footerGap + advancedW + footerGap + doneW;
        int footerX = (this.width - footerTotalW) / 2;

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.flexurloot.visual_config.guide"),
                        button -> {
                            saveConfig();
                            if (this.minecraft != null) {
                                this.minecraft.setScreen(new FlexUrLootGuideScreen(this));
                            }
                        })
                .bounds(footerX, footerY, guideW, 20)
                .build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.flexurloot.visual_config.reset"),
                        button -> openResetConfirmDialog())
                .bounds(footerX + guideW + footerGap, footerY, resetW, 20)
                .build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.flexurloot.visual_config.all_configs"),
                        button -> {
                            saveConfig();
                            if (this.minecraft != null) {
                                this.minecraft.setScreen(new ConfigurationScreen(this.modContainer, this));
                            }
                        })
                .bounds(footerX + guideW + footerGap + resetW + footerGap, footerY, advancedW, 20)
                .build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.done"),
                        button -> this.onClose())
                .bounds(footerX + guideW + footerGap + resetW + footerGap + advancedW + footerGap, footerY, doneW, 20)
                .build());
    }

    private void openResetConfirmDialog() {
        if (this.minecraft == null) {
            return;
        }
        Component title = Component.translatable("gui.flexurloot.visual_config.reset_confirm.title")
                .withStyle(ChatFormatting.BOLD, ChatFormatting.RED);
        Component message = Component.translatable("gui.flexurloot.visual_config.reset_confirm.message");
        Component yesLabel = Component.translatable("gui.flexurloot.visual_config.reset_confirm.yes")
                .withStyle(ChatFormatting.RED);
        Component noLabel = Component.translatable("gui.cancel");

        this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                FlexUrLootClientConfig.resetDefaults();
                FlexSelectionTray.playClick(0.95F);
            }
            if (this.minecraft != null) {
                this.minecraft.setScreen(this);
            }
        }, title, message, yesLabel, noLabel));
    }

    private static <T> void setAndRefresh(ModConfigSpec.ConfigValue<T> target, T value) {
        target.set(value);
        FlexUrLootClientConfig.refreshCache();
    }

    private void initChatTab(int leftColX, int rightColX, int colW, int startY) {
        // Row 1: Icon Size | Stack Count
        addRenderableWidget(new IntRangeSlider(
                leftColX, startY, colW, ROW_HEIGHT,
                "gui.flexurloot.visual_config.chat_icon_size", "px",
                6, 12, FlexUrLootClientConfig.getChatIconSize(),
                v -> setAndRefresh(FlexUrLootClientConfig.CHAT_ICON_SIZE, v)
        ));

        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isChatShowStackCount())
                .create(
                        rightColX, startY, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_stack_count"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.CHAT_SHOW_STACK_COUNT, value)
                ));

        // Row 2: Durability Bar | Show Flex Effects
        int row2Y = startY + ROW_STEP;
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isChatShowDurabilityBar())
                .create(
                        leftColX, row2Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_durability"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.CHAT_SHOW_DURABILITY_BAR, value)
                ));

        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isChatShowFlexEffects())
                .create(
                        rightColX, row2Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_effects"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.CHAT_SHOW_FLEX_EFFECTS, value)
                ));

        // Row 3: Top HUD Alerts Toggle | Mention Sound Toggle
        int row3Y = startY + ROW_STEP * 2;
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isChatShowHudShowcase())
                .create(
                        leftColX, row3Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.hud_showcase"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.CHAT_SHOW_HUD_SHOWCASE, value)
                ));

        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isChatMentionSound())
                .create(
                        rightColX, row3Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.mention_sound"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.CHAT_MENTION_SOUND, value)
                ));

        // Row 4: Top Mention Banner Toggle
        int row4Y = startY + ROW_STEP * 3;
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isChatShowMentionBanner())
                .create(
                        leftColX, row4Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.mention_banner"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.CHAT_SHOW_MENTION_BANNER, value)
                ));
    }

    private void initTrayTab(int leftColX, int rightColX, int colW, int startY) {
        // Row 1: Show TrayBar | Position
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isShowSelectionTray())
                .create(
                        leftColX, startY, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_tray"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.SHOW_SELECTION_TRAY, value)
                ));

        addRenderableWidget(CycleButton.<FlexUrLootClientConfig.TrayPosition>builder(pos ->
                        Component.translatable("gui.flexurloot.visual_config.position." + pos.name().toLowerCase()))
                .withValues(FlexUrLootClientConfig.TrayPosition.values())
                .withInitialValue(FlexUrLootClientConfig.getTrayPosition())
                .create(
                        rightColX, startY, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.tray_position"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.TRAY_POSITION, value)
                ));

        // Row 2: Accent Color | Background Opacity
        int row2Y = startY + ROW_STEP;
        addRenderableWidget(CycleButton.<ColorPreset>builder(preset ->
                        Component.translatable("gui.flexurloot.visual_config.color." + preset.id()))
                .withValues(COLOR_PRESETS)
                .withInitialValue(findPresetByRgb(FlexUrLootClientConfig.getAccentRgb()))
                .create(
                        leftColX, row2Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.accent_color"),
                        (button, preset) -> setAndRefresh(FlexUrLootClientConfig.ACCENT_COLOR, preset.hex())
                ));

        addRenderableWidget(new IntRangeSlider(
                rightColX, row2Y, colW, ROW_HEIGHT,
                "gui.flexurloot.visual_config.tray_opacity", "%",
                0, 100, FlexUrLootClientConfig.getTrayOpacityPercent(),
                v -> setAndRefresh(FlexUrLootClientConfig.TRAY_OPACITY, v)
        ));

        // Row 3: Border | Margin Y
        int row3Y = startY + ROW_STEP * 2;
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isShowTrayBorder())
                .create(
                        leftColX, row3Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_border"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.SHOW_TRAY_BORDER, value)
                ));

        addRenderableWidget(new IntRangeSlider(
                rightColX, row3Y, colW, ROW_HEIGHT,
                "gui.flexurloot.visual_config.tray_margin_y", "px",
                0, 64, FlexUrLootClientConfig.getTrayMarginY(),
                v -> setAndRefresh(FlexUrLootClientConfig.TRAY_MARGIN_Y, v)
        ));

        // Row 4: Visible Slots | +N Indicator
        int row4Y = startY + ROW_STEP * 3;
        addRenderableWidget(new IntRangeSlider(
                leftColX, row4Y, colW, ROW_HEIGHT,
                "gui.flexurloot.visual_config.visible_slots", "",
                1, 12, FlexUrLootClientConfig.getMaxVisibleTraySlots(),
                v -> setAndRefresh(FlexUrLootClientConfig.MAX_VISIBLE_TRAY_SLOTS, v)
        ));

        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isShowOverflowBadge())
                .create(
                        rightColX, row4Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_overflow"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.SHOW_OVERFLOW_BADGE, value)
                ));

        // Row 5: Stack Count | Durability Bar (for TrayBar icons)
        int row5Y = startY + ROW_STEP * 4;
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isTrayShowStackCount())
                .create(
                        leftColX, row5Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_stack_count"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.TRAY_SHOW_STACK_COUNT, value)
                ));

        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isTrayShowDurabilityBar())
                .create(
                        rightColX, row5Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.show_durability"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.TRAY_SHOW_DURABILITY_BAR, value)
                ));
    }

    private void initInventoryTab(int leftColX, int rightColX, int colW, int startY) {
        // Row 1: Highlight Slots | Highlight Style
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isHighlightSelectedSlots())
                .create(
                        leftColX, startY, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.highlight_slots"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.HIGHLIGHT_SELECTED_SLOTS, value)
                ));

        addRenderableWidget(CycleButton.<FlexUrLootClientConfig.SlotHighlightStyle>builder(style ->
                        Component.translatable("gui.flexurloot.visual_config.slot_style." + style.name().toLowerCase()))
                .withValues(FlexUrLootClientConfig.SlotHighlightStyle.values())
                .withInitialValue(FlexUrLootClientConfig.getSlotHighlightStyle())
                .create(
                        rightColX, startY, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.slot_style"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.SLOT_HIGHLIGHT_STYLE, value)
                ));

        // Row 2: Highlight Color | Fill Opacity
        int row2Y = startY + ROW_STEP;
        addRenderableWidget(CycleButton.<ColorPreset>builder(preset ->
                        Component.translatable("gui.flexurloot.visual_config.color." + preset.id()))
                .withValues(COLOR_PRESETS)
                .withInitialValue(findPresetByRgb(FlexUrLootClientConfig.getSlotHighlightRgb()))
                .create(
                        leftColX, row2Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.slot_color"),
                        (button, preset) -> setAndRefresh(FlexUrLootClientConfig.SLOT_HIGHLIGHT_COLOR, preset.hex())
                ));

        addRenderableWidget(new IntRangeSlider(
                rightColX, row2Y, colW, ROW_HEIGHT,
                "gui.flexurloot.visual_config.slot_opacity", "%",
                0, 100, FlexUrLootClientConfig.getSlotHighlightOpacityPercent(),
                v -> setAndRefresh(FlexUrLootClientConfig.SLOT_HIGHLIGHT_OPACITY, v)
        ));

        // Row 3: Click Sound Feedback
        int row3Y = startY + ROW_STEP * 2;
        addRenderableWidget(CycleButton.onOffBuilder(FlexUrLootClientConfig.isPlaySoundFeedback())
                .create(
                        leftColX, row3Y, colW, ROW_HEIGHT,
                        Component.translatable("gui.flexurloot.visual_config.sound_feedback"),
                        (button, value) -> setAndRefresh(FlexUrLootClientConfig.PLAY_SOUND_FEEDBACK, value)
                ));
    }

    private void switchTab(ConfigTab tab) {
        if (this.activeTab != tab) {
            this.activeTab = tab;
            this.rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        // Settings panel card behind the tab controls
        int panelW = panelWidth();
        int panelLeft = panelX();
        guiGraphics.fill(panelLeft, PANEL_Y, panelLeft + panelW, PANEL_Y + PANEL_HEIGHT, PANEL_BG);
        FlexSelectionTray.drawBorder(guiGraphics, panelLeft, PANEL_Y, panelW, PANEL_HEIGHT, PANEL_BORDER);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 5, 0xFFFFFF);
        renderLivePreview(guiGraphics);

        if (this.activeTab == ConfigTab.CHAT) {
            Component clientNote = Component.translatable("gui.flexurloot.visual_config.chat_client_note");
            guiGraphics.drawCenteredString(this.font, clientNote, this.width / 2, PANEL_Y + PANEL_HEIGHT - 16, 0x8F98AD);
        }
    }

    private void renderLivePreview(GuiGraphics guiGraphics) {
        int cardWidth = panelWidth();
        int cardX = panelX();
        int cardY = PREVIEW_Y;
        int activeAccent = FlexUrLootClientConfig.withAlpha(getActiveTabAccentRgb(), 0xFF);

        // Outer preview container
        guiGraphics.fill(cardX, cardY, cardX + cardWidth, cardY + PREVIEW_HEIGHT, 0xB80E1016);
        FlexSelectionTray.drawBorder(guiGraphics, cardX, cardY, cardWidth, PREVIEW_HEIGHT, 0xFF3A4052);

        // --- Chat preview (top left) ---
        Component chatLabel = Component.translatable("gui.flexurloot.visual_config.preview_chat");
        int chatRowY = cardY + 7;
        int chatLabelX = cardX + 8;
        int chatLabelColor = this.activeTab == ConfigTab.CHAT ? activeAccent : 0xA8B0C2;
        guiGraphics.drawString(this.font, chatLabel, chatLabelX, chatRowY, chatLabelColor, false);

        boolean showEffects = FlexUrLootClientConfig.isChatShowFlexEffects();

        int chatBoxX = chatLabelX + this.font.width(chatLabel) + 6;
        String playerPrefix = "<Steve> ";
        int prefixWidth = this.font.width(playerPrefix);

        float iconsTotalAdvance = 0.0F;
        for (int i = 0; i < 3; i++) {
            FlexEffect resolved = showEffects ? FlexEffect.AUTO.resolveFor(this.previewItems.get(i)) : FlexEffect.NONE;
            iconsTotalAdvance += ChatItemRenderer.advanceFor(resolved);
        }
        int chatBoxWidth = prefixWidth + Math.round(iconsTotalAdvance) + 8;

        guiGraphics.fill(chatBoxX - 3, chatRowY - 1, chatBoxX + chatBoxWidth, chatRowY + 8, 0x80000000);
        if (this.activeTab == ConfigTab.CHAT) {
            FlexSelectionTray.drawBorder(guiGraphics, chatBoxX - 4, chatRowY - 2, chatBoxWidth + 5, 11, activeAccent);
        }
        guiGraphics.drawString(this.font, playerPrefix, chatBoxX, chatRowY, 0xFFFFFF, true);

        int iconSize = FlexUrLootClientConfig.getChatIconSize();
        boolean chatShowCount = FlexUrLootClientConfig.isChatShowStackCount();
        boolean chatShowDurability = FlexUrLootClientConfig.isChatShowDurabilityBar();
        float cursorX = chatBoxX + prefixWidth;
        for (int i = 0; i < 3; i++) {
            ItemStack item = this.previewItems.get(i);
            FlexEffect resolved = showEffects ? FlexEffect.AUTO.resolveFor(item) : FlexEffect.NONE;
            float advance = ChatItemRenderer.advanceFor(resolved);
            ChatItemRenderer.renderChatIcon(
                    guiGraphics, this.font, item,
                    cursorX, chatRowY, iconSize, chatShowCount, chatShowDurability,
                    resolved, advance
            );
            cursorX += advance;
        }

        // --- Inventory slot preview (top right) ---
        int sampleSlotX = cardX + cardWidth - 24;
        int sampleSlotY = cardY + 4;
        Component slotLabel = Component.translatable("gui.flexurloot.visual_config.preview_slot");
        int slotLabelColor = this.activeTab == ConfigTab.INVENTORY ? activeAccent : 0xA8B0C2;
        guiGraphics.drawString(
                this.font,
                slotLabel,
                sampleSlotX - this.font.width(slotLabel) - 6,
                chatRowY,
                slotLabelColor,
                false
        );

        guiGraphics.fill(sampleSlotX - 1, sampleSlotY - 1, sampleSlotX + 17, sampleSlotY + 17, 0xFF8B8B8B);
        guiGraphics.fill(sampleSlotX, sampleSlotY, sampleSlotX + 16, sampleSlotY + 16, 0xFF555555);
        guiGraphics.renderFakeItem(this.previewItems.get(3), sampleSlotX, sampleSlotY);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 180.0F);
        FlexSelectionTray.drawConfiguredSlotHighlight(guiGraphics, sampleSlotX, sampleSlotY);
        guiGraphics.pose().popPose();

        // --- TrayBar preview (bottom center) ---
        int trayY = cardY + PREVIEW_HEIGHT - FlexSelectionTray.TRAY_HEIGHT - 4;
        if (FlexUrLootClientConfig.isShowSelectionTray()) {
            FlexSelectionTray.renderTrayPreview(
                    guiGraphics,
                    this.font,
                    cardX + cardWidth / 2,
                    trayY,
                    cardWidth - 16,
                    this.previewItems,
                    PREVIEW_SIMULATED_TOTAL
            );
        } else {
            Component hiddenText = Component.translatable("gui.flexurloot.visual_config.tray_hidden_hint");
            guiGraphics.drawCenteredString(this.font, hiddenText, cardX + cardWidth / 2, trayY + 8, 0x8F98AD);
        }
    }

    private int getActiveTabAccentRgb() {
        return this.activeTab == ConfigTab.INVENTORY
                ? FlexUrLootClientConfig.getSlotHighlightRgb()
                : FlexUrLootClientConfig.getAccentRgb();
    }

    private ColorPreset findPresetByRgb(int rgb) {
        for (ColorPreset preset : COLOR_PRESETS) {
            if (FlexUrLootClientConfig.parseHexRgb(preset.hex(), -1) == rgb) {
                return preset;
            }
        }
        return COLOR_PRESETS.getFirst();
    }

    private void saveConfig() {
        if (FlexUrLootClientConfig.SPEC.isLoaded()) {
            FlexUrLootClientConfig.SPEC.save();
            FlexUrLootClientConfig.refreshCache();
        }
    }

    @Override
    public void onClose() {
        saveConfig();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private enum ConfigTab {
        CHAT,
        TRAYBAR,
        INVENTORY
    }

    private record ColorPreset(String id, String hex) {
    }

    private final class TabHeaderButton extends AbstractButton {
        private final ConfigTab tab;

        private TabHeaderButton(int x, int y, int width, int height, Component label, ConfigTab tab) {
            super(x, y, width, height, label);
            this.tab = tab;
        }

        @Override
        public void onPress() {
            switchTab(this.tab);
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = activeTab == this.tab;
            int accentColor = FlexUrLootClientConfig.withAlpha(
                    this.tab == ConfigTab.INVENTORY
                            ? FlexUrLootClientConfig.getSlotHighlightRgb()
                            : FlexUrLootClientConfig.getAccentRgb(),
                    0xFF
            );

            int x = getX();
            int y = selected ? getY() : getY() + 2;
            int w = getWidth();
            int h = selected ? getHeight() + 1 : getHeight() - 2;

            int bgColor = selected ? PANEL_BG : (isHoveredOrFocused() ? TAB_HOVER_BG : TAB_INACTIVE_BG);
            guiGraphics.fill(x, y, x + w, y + h, bgColor);

            if (selected) {
                // Top accent bar + left/right borders, open bottom to merge into settings panel
                guiGraphics.fill(x, y, x + w, y + 2, accentColor);
                guiGraphics.fill(x, y + 2, x + 1, y + h, PANEL_BORDER);
                guiGraphics.fill(x + w - 1, y + 2, x + w, y + h, PANEL_BORDER);
            } else {
                // Recessed tab border
                guiGraphics.fill(x, y, x + w, y + 1, 0xFF33394A);
                guiGraphics.fill(x, y + 1, x + 1, y + h, 0xFF33394A);
                guiGraphics.fill(x + w - 1, y + 1, x + w, y + h, 0xFF33394A);
            }

            int textColor = selected ? 0xFFFFFF : (isHoveredOrFocused() ? 0xE2E8F4 : 0x9AA3B5);
            int textY = y + (h - font.lineHeight) / 2 + (selected ? 1 : 0);
            guiGraphics.drawCenteredString(font, getMessage(), x + w / 2, textY, textColor);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private static final class IntRangeSlider extends AbstractSliderButton {
        private final String translationKey;
        private final String unit;
        private final int min;
        private final int max;
        private final IntConsumer onValueChanged;

        private IntRangeSlider(
                int x,
                int y,
                int width,
                int height,
                String translationKey,
                String unit,
                int min,
                int max,
                int initialValue,
                IntConsumer onValueChanged
        ) {
            super(x, y, width, height, Component.empty(), normalize(initialValue, min, max));
            this.translationKey = translationKey;
            this.unit = unit;
            this.min = min;
            this.max = max;
            this.onValueChanged = onValueChanged;
            updateMessage();
        }

        private static double normalize(int value, int min, int max) {
            return Mth.clamp((double) (value - min) / (double) Math.max(1, max - min), 0.0, 1.0);
        }

        private int currentIntValue() {
            return Mth.clamp((int) Math.round(this.min + this.value * (this.max - this.min)), this.min, this.max);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable(this.translationKey, currentIntValue() + this.unit));
        }

        @Override
        protected void applyValue() {
            this.onValueChanged.accept(currentIntValue());
        }
    }
}
