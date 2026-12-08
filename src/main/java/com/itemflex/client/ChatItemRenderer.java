package com.itemflex.client;

import com.itemflex.config.ItemFlexClientConfig;
import com.itemflex.flex.FlexEffect;
import com.itemflex.flex.ItemFlexFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.item.ItemStack;

public final class ChatItemRenderer {
    public static final float NORMAL_ADVANCE = 10.0F;
    public static final float FLASHY_ADVANCE = 12.0F;
    private static final int MIN_VISIBLE_ALPHA = 20;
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

        int iconSize = ItemFlexClientConfig.getChatIconSize();
        boolean showCount = ItemFlexClientConfig.isChatShowStackCount();
        boolean showDurability = ItemFlexClientConfig.isChatShowDurabilityBar();
        boolean showEffects = ItemFlexClientConfig.isChatShowFlexEffects();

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

        // Pass 1: ONE single batched GPU draw call for all animated backdrops on this chat line
        if (hasAnimated) {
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
        }

        // Pass 2: Render all item icons on this chat line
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
            guiGraphics.renderFakeItem(entry.stack, 0, 0);
            renderItemDecorationsConfigured(guiGraphics, font, entry.stack, 0, 0, showCount, showDurability);
            guiGraphics.pose().popPose();
        }

        // Pass 3: ONE single batched GPU draw call for all animated overlays on this chat line
        if (hasAnimated) {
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
                if (codePoint == ItemFlexFormatter.ICON_CHAR && ItemFlexFormatter.isIconStyle(style)) {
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

            if (codePoint == ItemFlexFormatter.ICON_CHAR) {
                FlexEffect effect = ItemFlexFormatter.getIconEffect(style);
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

    private record IconEntry(float xOffset, ItemStack stack, FlexEffect effect, float advance) {
    }
}
