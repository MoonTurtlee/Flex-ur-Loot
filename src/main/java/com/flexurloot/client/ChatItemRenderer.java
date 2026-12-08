package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.FlexUrLootFormatter;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class ChatItemRenderer {
    public static final float NORMAL_ADVANCE = 10.0F;
    public static final float FLASHY_ADVANCE = 12.0F;
    private static final int MIN_VISIBLE_ALPHA = 4;
    private static final int FULL_ALPHA_THRESHOLD = 252;
    private static final int MAX_LINE_CACHE_SIZE = 512;

    private static final IconEntry[] EMPTY_ICONS = new IconEntry[0];

    // Render-thread weak cache keyed by immutable chat line FormattedCharSequence:
    // plain chat lines hit EMPTY_ICONS in O(1) with zero character scanning or allocations.
    private static final WeakHashMap<FormattedCharSequence, IconEntry[]> LINE_CACHE = new WeakHashMap<>(128);
    private static final LineScanner SCANNER = new LineScanner();

    private ChatItemRenderer() {
    }

    public static void clearCache() {
        LINE_CACHE.clear();
    }

    public static float advanceFor(FlexEffect effect) {
        return effect != null && effect.isAnimated() ? FLASHY_ADVANCE : NORMAL_ADVANCE;
    }

    public static void renderLineIcons(
            GuiGraphics guiGraphics,
            Font font,
            FormattedCharSequence text,
            int x,
            int y,
            int color
    ) {
        int alpha = (color >>> 24) & 0xFF;
        if (alpha <= MIN_VISIBLE_ALPHA) {
            return;
        }

        IconEntry[] icons = getOrScanLineIcons(font, text);
        if (icons.length == 0) {
            return;
        }

        int iconSize = FlexUrLootClientConfig.getChatIconSize();
        boolean showCount = FlexUrLootClientConfig.isChatShowStackCount();
        boolean showDurability = FlexUrLootClientConfig.isChatShowDurabilityBar();
        boolean showEffects = FlexUrLootClientConfig.isChatShowFlexEffects();

        boolean hasAnimated = false;
        if (showEffects) {
            for (IconEntry entry : icons) {
                if (entry.effect.isAnimated()) {
                    hasAnimated = true;
                    break;
                }
            }
        }

        double t = hasAnimated ? ChatEffectRenderer.currentTimeSeconds() : 0.0;
        boolean fading = alpha < FULL_ALPHA_THRESHOLD;
        float fadeAlpha = fading ? (alpha / 255.0F) : 1.0F;

        // Pass 1: ONE single batched GPU draw call for all animated backdrops on this chat line
        if (hasAnimated) {
            if (fading) {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, fadeAlpha);
            }
            try {
                SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
                    for (IconEntry entry : icons) {
                        if (entry.effect.isAnimated()) {
                            float slotX = x + entry.xOffset;
                            float cx = slotX + entry.advance * 0.5F;
                            float cy = y + 3.5F;
                            float phase = ChatEffectRenderer.phaseOffset(slotX, y);
                            ChatEffectRenderer.emitBackdrop(b, pose, entry.effect, cx, cy, iconSize, t, phase);
                        }
                    }
                });
            } finally {
                if (fading) {
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                }
            }
        }

        // Pass 2: Render all item icons on this chat line (with true translucent fade when chat fades)
        for (IconEntry entry : icons) {
            FlexEffect effect = showEffects ? entry.effect : FlexEffect.NONE;
            float slotX = x + entry.xOffset;
            float cx = slotX + entry.advance * 0.5F;
            float cy = y + 3.5F;
            float phase = effect.isAnimated() ? ChatEffectRenderer.phaseOffset(slotX, y) : 0.0F;

            float scaleMult = effect.isAnimated() ? ChatEffectRenderer.computeScaleMultiplier(effect, t, phase) : 1.0F;
            float animOffsetX = effect.isAnimated() ? ChatEffectRenderer.computeOffsetX(effect, t, phase) : 0.0F;
            float animOffsetY = effect.isAnimated() ? ChatEffectRenderer.computeOffsetY(effect, t, phase) : 0.0F;

            float effectiveSize = iconSize * scaleMult;
            float scale = effectiveSize / 16.0F;
            float drawX = cx - effectiveSize * 0.5F + animOffsetX;
            float drawY = cy - effectiveSize * 0.5F + animOffsetY;

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(drawX, drawY, 0.0F);
            guiGraphics.pose().scale(scale, scale, scale);
            if (fading) {
                renderFadingItem(guiGraphics, entry.stack, fadeAlpha);
                renderItemDecorationsFading(guiGraphics, font, entry.stack, 0, 0, showCount, showDurability, alpha);
            } else {
                guiGraphics.renderFakeItem(entry.stack, 0, 0);
                renderItemDecorationsConfigured(guiGraphics, font, entry.stack, 0, 0, showCount, showDurability);
            }
            guiGraphics.pose().popPose();
        }

        // Pass 3: ONE single batched GPU draw call for all animated overlays on this chat line
        if (hasAnimated) {
            if (fading) {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, fadeAlpha);
            }
            try {
                SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
                    for (IconEntry entry : icons) {
                        if (entry.effect.isAnimated()) {
                            float slotX = x + entry.xOffset;
                            float cx = slotX + entry.advance * 0.5F;
                            float cy = y + 3.5F;
                            float phase = ChatEffectRenderer.phaseOffset(slotX, y);
                            ChatEffectRenderer.emitOverlay(b, pose, entry.effect, cx, cy, iconSize, t, phase);
                        }
                    }
                });
            } finally {
                if (fading) {
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                }
            }
        }
    }

    public static void renderChatIcon(
            GuiGraphics guiGraphics,
            Font font,
            ItemStack stack,
            float slotX,
            float lineY,
            int iconSize,
            boolean showCount,
            boolean showDurability,
            FlexEffect effect,
            float slotAdvance
    ) {
        FlexEffect resolved = effect == null ? FlexEffect.NONE : effect.resolveFor(stack);
        double t = resolved.isAnimated() ? ChatEffectRenderer.currentTimeSeconds() : 0.0;
        float phase = resolved.isAnimated() ? ChatEffectRenderer.phaseOffset(slotX, lineY) : 0.0F;

        float cx = slotX + slotAdvance * 0.5F;
        float cy = lineY + 3.5F;

        if (resolved.isAnimated()) {
            ChatEffectRenderer.renderBackdrop(guiGraphics, resolved, cx, cy, iconSize, t, phase);
        }

        float scaleMult = resolved.isAnimated() ? ChatEffectRenderer.computeScaleMultiplier(resolved, t, phase) : 1.0F;
        float animOffsetX = resolved.isAnimated() ? ChatEffectRenderer.computeOffsetX(resolved, t, phase) : 0.0F;
        float animOffsetY = resolved.isAnimated() ? ChatEffectRenderer.computeOffsetY(resolved, t, phase) : 0.0F;

        float effectiveSize = iconSize * scaleMult;
        float scale = effectiveSize / 16.0F;
        float drawX = cx - effectiveSize * 0.5F + animOffsetX;
        float drawY = cy - effectiveSize * 0.5F + animOffsetY;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(drawX, drawY, 0.0F);
        guiGraphics.pose().scale(scale, scale, scale);
        guiGraphics.renderFakeItem(stack, 0, 0);
        renderItemDecorationsConfigured(guiGraphics, font, stack, 0, 0, showCount, showDurability);
        guiGraphics.pose().popPose();

        if (resolved.isAnimated()) {
            ChatEffectRenderer.renderOverlay(guiGraphics, resolved, cx, cy, iconSize, t, phase);
        }
    }

    public static void renderItemDecorationsConfigured(
            GuiGraphics guiGraphics,
            Font font,
            ItemStack stack,
            int x,
            int y,
            boolean showCount,
            boolean showDurability
    ) {
        if (stack.isEmpty()) {
            return;
        }
        if (showCount && showDurability) {
            guiGraphics.renderItemDecorations(font, stack, x, y);
        } else if (showDurability) {
            guiGraphics.renderItemDecorations(font, stack, x, y, "");
        } else if (showCount && stack.getCount() > 1) {
            String countText = String.valueOf(stack.getCount());
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
            guiGraphics.drawString(font, countText, x + 19 - 2 - font.width(countText), y + 9, 0xFFFFFF, true);
            guiGraphics.pose().popPose();
        }
    }

    private static IconEntry[] getOrScanLineIcons(Font font, FormattedCharSequence text) {
        IconEntry[] cached = LINE_CACHE.get(text);
        if (cached != null) {
            return cached;
        }

        if (LINE_CACHE.size() >= MAX_LINE_CACHE_SIZE) {
            LINE_CACHE.clear();
        }

        IconEntry[] scanned = SCANNER.scan(font, text);
        LINE_CACHE.put(text, scanned);
        return scanned;
    }

    private static final class LineScanner implements FormattedCharSink {
        private final List<IconEntry> out = new ArrayList<>(4);
        private final StringBuilder runBuffer = new StringBuilder(64);
        private Font font;
        private float cursorX;
        private Style runStyle;
        private boolean quickFound;
        private boolean quickMode;

        IconEntry[] scan(Font font, FormattedCharSequence text) {
            // Fast 1st pass: check for \uE000 without allocating anything
            this.quickMode = true;
            this.quickFound = false;
            text.accept(this);
            if (!this.quickFound) {
                return EMPTY_ICONS;
            }

            // Full measurement pass (runs ONCE per flexed chat line, then cached forever)
            this.quickMode = false;
            this.font = font;
            this.cursorX = 0.0F;
            this.runStyle = null;
            this.out.clear();
            this.runBuffer.setLength(0);
            try {
                text.accept(this);
                return this.out.isEmpty() ? EMPTY_ICONS : this.out.toArray(new IconEntry[0]);
            } finally {
                this.out.clear();
                this.runBuffer.setLength(0);
                this.font = null;
                this.runStyle = null;
            }
        }

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            if (this.quickMode) {
                if (codePoint == FlexUrLootFormatter.ICON_CHAR && FlexUrLootFormatter.isIconStyle(style)) {
                    this.quickFound = true;
                    return false;
                }
                return true;
            }

            if (this.runStyle != null && !this.runStyle.equals(style) && !this.runBuffer.isEmpty()) {
                this.cursorX += this.font.getSplitter().stringWidth(FormattedCharSequence.forward(this.runBuffer.toString(), this.runStyle));
                this.runBuffer.setLength(0);
            }
            this.runStyle = style;

            if (codePoint == FlexUrLootFormatter.ICON_CHAR) {
                FlexEffect effect = FlexUrLootFormatter.getIconEffect(style);
                if (effect != null) {
                    if (!this.runBuffer.isEmpty()) {
                        this.cursorX += this.font.getSplitter().stringWidth(FormattedCharSequence.forward(this.runBuffer.toString(), style));
                        this.runBuffer.setLength(0);
                    }
                    HoverEvent hoverEvent = style.getHoverEvent();
                    if (hoverEvent != null) {
                        HoverEvent.ItemStackInfo info = hoverEvent.getValue(HoverEvent.Action.SHOW_ITEM);
                        if (info != null) {
                            ItemStack stack = info.getItemStack();
                            if (!stack.isEmpty()) {
                                this.out.add(new IconEntry(this.cursorX, stack, effect, advanceFor(effect)));
                            }
                        }
                    }
                }
            }

            this.runBuffer.appendCodePoint(codePoint);
            return true;
        }
    }

    private static void renderFadingItem(GuiGraphics guiGraphics, ItemStack stack, float fadeAlpha) {
        if (stack.isEmpty() || fadeAlpha <= 0.015F) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getItemRenderer().getModel(stack, minecraft.level, null, 0);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(8.0F, 8.0F, 150.0F);
        guiGraphics.pose().scale(16.0F, -16.0F, 16.0F);

        boolean flatLight = !model.usesBlockLight();
        if (flatLight) {
            Lighting.setupForFlatItems();
        }
        guiGraphics.flush();
        try {
            TranslucentAlphaBufferSource alphaBuffer = new TranslucentAlphaBufferSource(guiGraphics.bufferSource(), fadeAlpha);
            minecraft.getItemRenderer().render(
                    stack,
                    ItemDisplayContext.GUI,
                    false,
                    guiGraphics.pose(),
                    alphaBuffer,
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    model
            );
            guiGraphics.flush();
        } finally {
            if (flatLight) {
                Lighting.setupFor3DItems();
            }
            guiGraphics.pose().popPose();
        }
    }

    private static void renderItemDecorationsFading(
            GuiGraphics guiGraphics,
            Font font,
            ItemStack stack,
            int x,
            int y,
            boolean showCount,
            boolean showDurability,
            int alpha
    ) {
        if (stack.isEmpty() || alpha <= MIN_VISIBLE_ALPHA) {
            return;
        }
        int alphaMask = alpha << 24;
        if (showDurability && stack.isBarVisible()) {
            int barWidth = stack.getBarWidth();
            int barColor = stack.getBarColor();
            int barX = x + 2;
            int barY = y + 13;
            guiGraphics.fill(RenderType.guiOverlay(), barX, barY, barX + 13, barY + 2, alphaMask);
            guiGraphics.fill(RenderType.guiOverlay(), barX, barY, barX + barWidth, barY + 1, alphaMask | (barColor & 0xFFFFFF));
        }
        if (showCount && stack.getCount() > 1) {
            String countText = String.valueOf(stack.getCount());
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
            guiGraphics.drawString(font, countText, x + 19 - 2 - font.width(countText), y + 9, alphaMask | 0xFFFFFF, true);
            guiGraphics.pose().popPose();
        }
    }

    /**
     * Remaps solid/cutout item render layers to translucent layers and scales vertex alpha (plus RGB for
     * additive glint layers) so 3D chat item icons fade smoothly in sync with the chat line text.
     */
    private static final class TranslucentAlphaBufferSource implements MultiBufferSource {
        private final MultiBufferSource delegate;
        private final float alphaScale;

        private TranslucentAlphaBufferSource(MultiBufferSource delegate, float alphaScale) {
            this.delegate = delegate;
            this.alphaScale = alphaScale;
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            boolean isGlint = type == RenderType.glint()
                    || type == RenderType.glintTranslucent()
                    || type == RenderType.entityGlint()
                    || type == RenderType.entityGlintDirect()
                    || type == RenderType.armorEntityGlint();
            RenderType targetType = remapToTranslucent(type);
            return new AlphaVertexConsumer(this.delegate.getBuffer(targetType), this.alphaScale, isGlint);
        }

        private static RenderType remapToTranslucent(RenderType type) {
            if (type == Sheets.cutoutBlockSheet()
                    || type == Sheets.solidBlockSheet()
                    || type == RenderType.cutout()
                    || type == RenderType.cutoutMipped()
                    || type == RenderType.solid()) {
                return Sheets.translucentItemSheet();
            }
            if (type == Sheets.chestSheet()) {
                return RenderType.entityTranslucent(Sheets.CHEST_SHEET);
            }
            if (type == Sheets.shulkerBoxSheet()) {
                return RenderType.entityTranslucent(Sheets.SHULKER_SHEET);
            }
            if (type == Sheets.shieldSheet()) {
                return RenderType.entityTranslucent(Sheets.SHIELD_SHEET);
            }
            if (type == Sheets.bannerSheet()) {
                return RenderType.entityTranslucent(Sheets.BANNER_SHEET);
            }
            if (type == Sheets.bedSheet()) {
                return RenderType.entityTranslucent(Sheets.BED_SHEET);
            }
            if (type == Sheets.signSheet() || type == Sheets.hangingSignSheet()) {
                return RenderType.entityTranslucent(Sheets.SIGN_SHEET);
            }
            return type;
        }
    }

    private static final class AlphaVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final float alphaScale;
        private final boolean scaleRgb;

        private AlphaVertexConsumer(VertexConsumer delegate, float alphaScale, boolean scaleRgb) {
            this.delegate = delegate;
            this.alphaScale = alphaScale;
            this.scaleRgb = scaleRgb;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.delegate.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            int outA = Math.round(alpha * this.alphaScale);
            if (this.scaleRgb) {
                this.delegate.setColor(
                        Math.round(red * this.alphaScale),
                        Math.round(green * this.alphaScale),
                        Math.round(blue * this.alphaScale),
                        outA
                );
            } else {
                this.delegate.setColor(red, green, blue, outA);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.delegate.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            this.delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            this.delegate.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            this.delegate.setNormal(normalX, normalY, normalZ);
            return this;
        }
    }

    private record IconEntry(float xOffset, ItemStack stack, FlexEffect effect, float advance) {
    }
}
