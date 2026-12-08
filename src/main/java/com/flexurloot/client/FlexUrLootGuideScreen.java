package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.ItemPrestigeEvaluator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

public final class FlexUrLootGuideScreen extends Screen {
    private static final int MAX_PANEL_WIDTH = 430;
    private static final int STRIP_Y = 17;
    private static final int STRIP_HEIGHT = 22;
    private static final int TAB_Y = 43;
    private static final int TAB_HEIGHT = 17;
    private static final int PANEL_Y = TAB_Y + TAB_HEIGHT; // 60
    private static final int PANEL_HEIGHT = 152;           // 60..212
    private static final int ROW_HEIGHT = 23;
    private static final int ROW_STEP = 24;

    private static final int PANEL_BG = 0xCC14161D;
    private static final int CARD_BG = 0x991A1E2A;
    private static final int PANEL_BORDER = 0xFF4A5268;
    private static final int TAB_INACTIVE_BG = 0x990D0F15;
    private static final int TAB_HOVER_BG = 0xBB1B1F2B;

    @Nullable
    private final Screen parent;
    private GuideTab activeTab = GuideTab.TIERS;
    private final List<TierEntry> tierEntries;
    private final List<FactorEntry> factorEntries;

    public FlexUrLootGuideScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.flexurloot.guide.title"));
        this.parent = parent;
        this.tierEntries = createTierEntries();
        this.factorEntries = createFactorEntries();
    }

    public static void openFromServer() {
        Minecraft.getInstance().setScreen(new FlexUrLootGuideScreen(null));
    }

    private static List<TierEntry> createTierEntries() {
        return List.of(
                new TierEntry(FlexEffect.NONE, new ItemStack(Items.IRON_SWORD), "0–19",
                        "gui.flexurloot.guide.tier.none.name", "gui.flexurloot.guide.tier.none.hud", "gui.flexurloot.guide.tier.none.desc"),
                new TierEntry(FlexEffect.EMERALD, new ItemStack(Items.TOTEM_OF_UNDYING), "20–39",
                        "gui.flexurloot.guide.tier.emerald.name", "gui.flexurloot.guide.tier.emerald.hud", "gui.flexurloot.guide.tier.emerald.desc"),
                new TierEntry(FlexEffect.GOLDEN, new ItemStack(Items.ELYTRA), "40–61",
                        "gui.flexurloot.guide.tier.golden.name", "gui.flexurloot.guide.tier.golden.hud", "gui.flexurloot.guide.tier.golden.desc"),
                new TierEntry(FlexEffect.FLAME, new ItemStack(Items.BEACON), "62–84",
                        "gui.flexurloot.guide.tier.flame.name", "gui.flexurloot.guide.tier.flame.hud", "gui.flexurloot.guide.tier.flame.desc"),
                new TierEntry(FlexEffect.ELECTRIC, new ItemStack(Items.MACE), "85–109",
                        "gui.flexurloot.guide.tier.electric.name", "gui.flexurloot.guide.tier.electric.hud", "gui.flexurloot.guide.tier.electric.desc"),
                new TierEntry(FlexEffect.COSMIC, new ItemStack(Items.DRAGON_EGG), "110+",
                        "gui.flexurloot.guide.tier.cosmic.name", "gui.flexurloot.guide.tier.cosmic.hud", "gui.flexurloot.guide.tier.cosmic.desc")
        );
    }

    private static List<FactorEntry> createFactorEntries() {
        return List.of(
                new FactorEntry(new ItemStack(Items.NETHERITE_INGOT), 0x66E3FF,
                        "gui.flexurloot.guide.factor.base.title", "gui.flexurloot.guide.factor.base.desc"),
                new FactorEntry(new ItemStack(Items.ENCHANTED_BOOK), 0xC77DFF,
                        "gui.flexurloot.guide.factor.enchants.title", "gui.flexurloot.guide.factor.enchants.desc"),
                new FactorEntry(new ItemStack(Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE), 0x4CE8FF,
                        "gui.flexurloot.guide.factor.trims.title", "gui.flexurloot.guide.factor.trims.desc"),
                new FactorEntry(new ItemStack(Items.DIAMOND_BLOCK, 64), 0xFFD166,
                        "gui.flexurloot.guide.factor.stacks.title", "gui.flexurloot.guide.factor.stacks.desc"),
                new FactorEntry(new ItemStack(Items.SHULKER_BOX), 0x2EE59D,
                        "gui.flexurloot.guide.factor.containers.title", "gui.flexurloot.guide.factor.containers.desc"),
                new FactorEntry(new ItemStack(Items.CHEST), 0xFF9F1C,
                        "gui.flexurloot.guide.factor.controls.title", "gui.flexurloot.guide.factor.controls.desc")
        );
    }

    private int panelWidth() {
        return Math.min(MAX_PANEL_WIDTH, this.width - 16);
    }

    private int panelX() {
        return (this.width - panelWidth()) / 2;
    }

    @Override
    protected void init() {
        int panelW = panelWidth();
        int panelLeft = panelX();

        int tabGap = 4;
        int tabW = (panelW - tabGap) / 2;
        int rightTabW = panelW - tabW - tabGap;

        addRenderableWidget(new GuideTabButton(
                panelLeft, TAB_Y, tabW, TAB_HEIGHT,
                Component.translatable("gui.flexurloot.guide.tab.tiers"),
                GuideTab.TIERS
        ));
        addRenderableWidget(new GuideTabButton(
                panelLeft + tabW + tabGap, TAB_Y, rightTabW, TAB_HEIGHT,
                Component.translatable("gui.flexurloot.guide.tab.how"),
                GuideTab.HOW_TO_SCORE
        ));

        int footerY = Math.max(PANEL_Y + PANEL_HEIGHT + 5, this.height - 24);
        int btnW = 110;
        addRenderableWidget(Button.builder(
                        Component.translatable(this.parent != null ? "gui.back" : "gui.done"),
                        button -> this.onClose())
                .bounds((this.width - btnW) / 2, footerY, btnW, 20)
                .build());
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        int panelW = panelWidth();
        int panelLeft = panelX();
        guiGraphics.fill(panelLeft, PANEL_Y, panelLeft + panelW, PANEL_Y + PANEL_HEIGHT, PANEL_BG);
        FlexSelectionTray.drawBorder(guiGraphics, panelLeft, PANEL_Y, panelW, PANEL_HEIGHT, PANEL_BORDER);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 5, 0xFFFFFF);
        renderHeldItemStrip(guiGraphics);

        if (this.activeTab == GuideTab.TIERS) {
            renderTiersTab(guiGraphics);
        } else {
            renderFactorsTab(guiGraphics);
        }
    }

    private void renderHeldItemStrip(GuiGraphics guiGraphics) {
        int panelW = panelWidth();
        int x = panelX();
        int y = STRIP_Y;

        guiGraphics.fill(x, y, x + panelW, y + STRIP_HEIGHT, 0xB80E1016);
        FlexSelectionTray.drawBorder(guiGraphics, x, y, panelW, STRIP_HEIGHT, 0xFF3A4052);

        ItemStack held = resolveHeldItem();
        if (held.isEmpty()) {
            Component intro = Component.translatable("gui.flexurloot.guide.intro");
            drawFittedString(guiGraphics, intro, x + panelW * 0.5F, y + 7, panelW - 14, 0xB8C2D6, true, false);
            return;
        }

        int score = ItemPrestigeEvaluator.evaluateScore(held);
        FlexEffect resolved = ItemPrestigeEvaluator.evaluateEffect(held);
        int tierRgb = resolved.previewRgb();

        // Left colored bar
        guiGraphics.fill(x + 1, y + 1, x + 3, y + STRIP_HEIGHT - 1, FlexUrLootClientConfig.withAlpha(tierRgb, 0xFF));

        // Live animated held item icon
        float iconX = x + 7.0F;
        float iconY = y + 6.5F;
        ChatItemRenderer.renderChatIcon(
                guiGraphics, this.font, held,
                iconX, iconY, 10, true, true,
                resolved, 14.0F
        );

        int textStartX = x + 25;
        Component tierName = Component.translatable("gui.flexurloot.guide.tier." + resolved.id() + ".name");
        Component nextHint = buildNextTierHint(score);
        int rightW = this.font.width(nextHint);

        // Right-aligned next-tier hint
        guiGraphics.drawString(this.font, nextHint, x + panelW - rightW - 7, y + 7, 0x9AA5BA, false);

        // Left-aligned held item summary: <Item> · <score> pts → <Tier> (scaled cleanly if needed, never chopped)
        String scoreSuffix = " · " + score + " pts → ";
        int availableLeftW = Math.max(60, (panelW - 38) - rightW);
        Component line = held.getHoverName().copy().withStyle(held.getRarity().getStyleModifier())
                .append(Component.literal(scoreSuffix).withStyle(ChatFormatting.GRAY))
                .append(tierName.copy().withStyle(s -> s.withColor(tierRgb)));
        drawFittedString(guiGraphics, line, textStartX, y + 7, availableLeftW, 0xFFFFFF, false, true);
    }

    private static Component buildNextTierHint(int score) {
        if (score >= ItemPrestigeEvaluator.THRESHOLD_COSMIC) {
            return Component.translatable("gui.flexurloot.guide.max_tier").withStyle(ChatFormatting.LIGHT_PURPLE);
        }
        int needed;
        String nextKey;
        if (score < ItemPrestigeEvaluator.THRESHOLD_EMERALD) {
            needed = ItemPrestigeEvaluator.THRESHOLD_EMERALD - score;
            nextKey = "gui.flexurloot.guide.tier.emerald.name";
        } else if (score < ItemPrestigeEvaluator.THRESHOLD_GOLDEN) {
            needed = ItemPrestigeEvaluator.THRESHOLD_GOLDEN - score;
            nextKey = "gui.flexurloot.guide.tier.golden.name";
        } else if (score < ItemPrestigeEvaluator.THRESHOLD_FLAME) {
            needed = ItemPrestigeEvaluator.THRESHOLD_FLAME - score;
            nextKey = "gui.flexurloot.guide.tier.flame.name";
        } else if (score < ItemPrestigeEvaluator.THRESHOLD_ELECTRIC) {
            needed = ItemPrestigeEvaluator.THRESHOLD_ELECTRIC - score;
            nextKey = "gui.flexurloot.guide.tier.electric.name";
        } else {
            needed = ItemPrestigeEvaluator.THRESHOLD_COSMIC - score;
            nextKey = "gui.flexurloot.guide.tier.cosmic.name";
        }
        return Component.translatable("gui.flexurloot.guide.next_tier", needed, Component.translatable(nextKey));
    }

    private void renderTiersTab(GuiGraphics guiGraphics) {
        int panelW = panelWidth();
        int left = panelX() + 6;
        int cardW = panelW - 12;
        int startY = PANEL_Y + 4;

        for (int i = 0; i < this.tierEntries.size(); i++) {
            TierEntry entry = this.tierEntries.get(i);
            int rowY = startY + i * ROW_STEP;
            int rgb = entry.effect.previewRgb();

            guiGraphics.fill(left, rowY, left + cardW, rowY + ROW_HEIGHT, CARD_BG);
            guiGraphics.fill(left, rowY, left + 2, rowY + ROW_HEIGHT, FlexUrLootClientConfig.withAlpha(rgb, 0xFF));

            // Live animated icon demonstrating the tier's real chat effect
            ChatItemRenderer.renderChatIcon(
                    guiGraphics, this.font, entry.sampleIcon,
                    left + 6.0F, rowY + 7.0F, 10, false, false,
                    entry.effect, 14.0F
            );

            int textX = left + 24;
            Component nameComp = Component.translatable(entry.nameKey);
            Component rangeComp = Component.literal(" (" + entry.scoreRange + " pts)").withStyle(ChatFormatting.GRAY);
            guiGraphics.drawString(this.font, nameComp, textX, rowY + 3, FlexUrLootClientConfig.withAlpha(rgb, 0xFF), true);
            guiGraphics.drawString(this.font, rangeComp, textX + this.font.width(nameComp), rowY + 3, 0x9AA5BA, false);

            // Right-aligned HUD scope badge
            Component hudBadge = Component.translatable(entry.hudKey);
            int badgeColor = entry.effect == FlexEffect.COSMIC ? 0xF48CFF : (entry.effect.hasShowcase() ? 0xB8E6FF : 0x7E879A);
            guiGraphics.drawString(this.font, hudBadge, left + cardW - this.font.width(hudBadge) - 5, rowY + 3, badgeColor, false);

            // Second line: full examples, auto-fitted so text is never cut off
            Component desc = Component.translatable(entry.descKey);
            drawFittedString(guiGraphics, desc, textX, rowY + 13, cardW - 30, 0xC6CEDE, false, false);
        }
    }

    private void renderFactorsTab(GuiGraphics guiGraphics) {
        int panelW = panelWidth();
        int left = panelX() + 6;
        int cardW = panelW - 12;
        int startY = PANEL_Y + 4;

        for (int i = 0; i < this.factorEntries.size(); i++) {
            FactorEntry entry = this.factorEntries.get(i);
            int rowY = startY + i * ROW_STEP;

            guiGraphics.fill(left, rowY, left + cardW, rowY + ROW_HEIGHT, CARD_BG);
            guiGraphics.fill(left, rowY, left + 2, rowY + ROW_HEIGHT, FlexUrLootClientConfig.withAlpha(entry.accentRgb, 0xFF));

            // Crisp uniformly scaled item icon (uniform Z keeps 3D block normals bright)
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(left + 6.0F, rowY + 4.5F, 50.0F);
            guiGraphics.pose().scale(0.875F, 0.875F, 0.875F);
            guiGraphics.renderFakeItem(entry.icon, 0, 0);
            guiGraphics.pose().popPose();

            int textX = left + 24;
            Component titleComp = Component.translatable(entry.titleKey);
            guiGraphics.drawString(this.font, titleComp, textX, rowY + 3, FlexUrLootClientConfig.withAlpha(entry.accentRgb, 0xFF), true);

            Component desc = Component.translatable(entry.descKey);
            drawFittedString(guiGraphics, desc, textX, rowY + 13, cardW - 30, 0xCBD3E3, false, false);
        }
    }

    /**
     * Draws a single-line Component at full 1.0 scale when it fits, or smoothly scales it down
     * to fit cleanly inside maxWidth so characters are never cut off mid-word.
     */
    private void drawFittedString(
            GuiGraphics guiGraphics,
            Component text,
            float anchorX,
            float y,
            int maxWidth,
            int color,
            boolean centered,
            boolean dropShadow
    ) {
        int rawWidth = this.font.width(text);
        if (rawWidth <= 0 || maxWidth <= 0) {
            return;
        }
        float scale = rawWidth > maxWidth ? Math.max(0.65F, maxWidth / (float) rawWidth) : 1.0F;
        float drawnWidth = rawWidth * scale;
        float drawX = centered ? anchorX - drawnWidth * 0.5F : anchorX;
        float drawY = y + (this.font.lineHeight * (1.0F - scale)) * 0.5F;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(drawX, drawY, 0.0F);
        if (scale < 1.0F) {
            guiGraphics.pose().scale(scale, scale, 1.0F);
        }
        guiGraphics.drawString(this.font, text, 0, 0, color, dropShadow);
        guiGraphics.pose().popPose();
    }

    private ItemStack resolveHeldItem() {
        if (this.minecraft == null || this.minecraft.player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack main = this.minecraft.player.getMainHandItem();
        return main.isEmpty() ? this.minecraft.player.getOffhandItem() : main;
    }

    private void switchTab(GuideTab tab) {
        if (this.activeTab != tab) {
            this.activeTab = tab;
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private enum GuideTab {
        TIERS,
        HOW_TO_SCORE
    }

    private record TierEntry(
            FlexEffect effect,
            ItemStack sampleIcon,
            String scoreRange,
            String nameKey,
            String hudKey,
            String descKey
    ) {
    }

    private record FactorEntry(
            ItemStack icon,
            int accentRgb,
            String titleKey,
            String descKey
    ) {
    }

    private final class GuideTabButton extends AbstractButton {
        private final GuideTab tab;

        private GuideTabButton(int x, int y, int width, int height, Component label, GuideTab tab) {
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
            int accentColor = FlexUrLootClientConfig.withAlpha(FlexUrLootClientConfig.getAccentRgb(), 0xFF);

            int x = getX();
            int y = selected ? getY() : getY() + 2;
            int w = getWidth();
            int h = selected ? getHeight() + 1 : getHeight() - 2;

            int bgColor = selected ? PANEL_BG : (isHoveredOrFocused() ? TAB_HOVER_BG : TAB_INACTIVE_BG);
            guiGraphics.fill(x, y, x + w, y + h, bgColor);

            if (selected) {
                guiGraphics.fill(x, y, x + w, y + 2, accentColor);
                guiGraphics.fill(x, y + 2, x + 1, y + h, PANEL_BORDER);
                guiGraphics.fill(x + w - 1, y + 2, x + w, y + h, PANEL_BORDER);
            } else {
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
}
