package com.flexurloot.client;

import com.flexurloot.network.FlexStoragePayload;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

/**
 * Renders a shared container's slot grid (shulker box, backpack, bundle, etc.) directly inside
 * Minecraft's native chat hover tooltip without opening a separate screen.
 */
public final class ClientStorageTooltip implements ClientTooltipComponent {
    private static final int SLOT_SIZE = 18;
    private static final int GRID_PADDING = 2;
    private static final int TOP_MARGIN = 3;
    private static final int BOTTOM_MARGIN = 2;
    private static final int OVERFLOW_LINE_HEIGHT = 11;

    private static final int FRAME_BG = 0xCC0D0E14;
    private static final int SLOT_BG = 0xC4181B24;
    private static final int SLOT_SHADOW = 0xE6090A0E;
    private static final int SLOT_HIGHLIGHT = 0x883A4052;

    private final FlexStoragePayload snapshot;
    private final Map<Integer, FlexStoragePayload.SlotEntry> slotsByIndex;
    private final int columns;
    private final int visibleRows;
    private final int visibleSlots;
    private final int hiddenStacks;

    public ClientStorageTooltip(StorageTooltipComponent component) {
        this.snapshot = component.snapshot();
        this.slotsByIndex = new HashMap<>(this.snapshot.items().size() * 2);

        this.columns = this.snapshot.totalSlots() > 54 ? 12 : Math.min(9, this.snapshot.totalSlots());
        int totalRows = Math.max(1, (this.snapshot.totalSlots() + this.columns - 1) / this.columns);
        int maxVisibleRows = Math.max(3, (component.screenHeight() - 46) / SLOT_SIZE);

        int highestPopulatedSlot = 0;
        for (FlexStoragePayload.SlotEntry entry : this.snapshot.items()) {
            this.slotsByIndex.put(entry.slot(), entry);
            if (entry.slot() > highestPopulatedSlot) {
                highestPopulatedSlot = entry.slot();
            }
        }

        int desiredRows = this.snapshot.totalSlots() <= 27
                ? totalRows
                : Math.min(totalRows, Math.max(3, (highestPopulatedSlot / this.columns) + 1));
        this.visibleRows = Math.min(desiredRows, maxVisibleRows);

        this.visibleSlots = Math.min(this.snapshot.totalSlots(), this.visibleRows * this.columns);

        int overflow = 0;
        for (FlexStoragePayload.SlotEntry entry : this.snapshot.items()) {
            if (entry.slot() >= this.visibleSlots) {
                overflow++;
            }
        }
        this.hiddenStacks = overflow;
    }

    @Override
    public int getWidth(Font font) {
        return this.columns * SLOT_SIZE + GRID_PADDING * 2;
    }

    @Override
    public int getHeight() {
        int gridH = this.visibleRows * SLOT_SIZE + GRID_PADDING * 2;
        int extra = this.hiddenStacks > 0 ? OVERFLOW_LINE_HEIGHT : 0;
        return TOP_MARGIN + gridH + extra + BOTTOM_MARGIN;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics guiGraphics) {
        int gridLeft = x + GRID_PADDING;
        int gridTop = y + TOP_MARGIN + GRID_PADDING;
        int frameW = this.columns * SLOT_SIZE + GRID_PADDING * 2;
        int frameH = this.visibleRows * SLOT_SIZE + GRID_PADDING * 2;

        // Subtle recessed frame behind the slot grid
        guiGraphics.fill(x, y + TOP_MARGIN, x + frameW, y + TOP_MARGIN + frameH, FRAME_BG);

        for (int row = 0; row < this.visibleRows; row++) {
            for (int col = 0; col < this.columns; col++) {
                int slotIdx = row * this.columns + col;
                if (slotIdx >= this.visibleSlots) {
                    continue;
                }

                int sx = gridLeft + col * SLOT_SIZE;
                int sy = gridTop + row * SLOT_SIZE;
                drawSlotCell(guiGraphics, sx, sy);

                FlexStoragePayload.SlotEntry entry = this.slotsByIndex.get(slotIdx);
                if (entry != null && !entry.stack().isEmpty()) {
                    guiGraphics.renderFakeItem(entry.stack(), sx + 1, sy + 1);
                    guiGraphics.renderItemDecorations(font, entry.stack(), sx + 1, sy + 1, "");
                    if (entry.realCount() > 1) {
                        drawSlotCount(guiGraphics, font, sx + 1, sy + 1, entry.realCount());
                    }
                }
            }
        }

        if (this.hiddenStacks > 0) {
            String more = "+" + this.hiddenStacks;
            int textX = x + frameW - font.width(more) - 2;
            int textY = y + TOP_MARGIN + frameH + 2;
            guiGraphics.drawString(font, more, textX, textY, 0xA0A8B8, true);
        }
    }

    private static void drawSlotCell(GuiGraphics guiGraphics, int x, int y) {
        guiGraphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_BG);
        guiGraphics.fill(x, y, x + SLOT_SIZE, y + 1, SLOT_SHADOW);
        guiGraphics.fill(x, y, x + 1, y + SLOT_SIZE, SLOT_SHADOW);
        guiGraphics.fill(x, y + SLOT_SIZE - 1, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_HIGHLIGHT);
        guiGraphics.fill(x + SLOT_SIZE - 1, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_HIGHLIGHT);
    }

    private static void drawSlotCount(GuiGraphics guiGraphics, Font font, int itemX, int itemY, int count) {
        String text = formatCompactCount(count);
        float scale = text.length() >= 3 ? 0.72F : 1.0F;
        int rawW = font.width(text);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
        if (scale < 1.0F) {
            float drawX = itemX + 16.5F - rawW * scale;
            float drawY = itemY + 16.5F - 8.0F * scale;
            guiGraphics.pose().translate(drawX, drawY, 0.0F);
            guiGraphics.pose().scale(scale, scale, 1.0F);
            guiGraphics.drawString(font, text, 0, 0, 0xFFFFFF, true);
        } else {
            guiGraphics.drawString(font, text, itemX + 19 - 2 - rawW, itemY + 9, 0xFFFFFF, true);
        }
        guiGraphics.pose().popPose();
    }

    private static String formatCompactCount(int count) {
        if (count < 1000) {
            return String.valueOf(count);
        }
        if (count < 10_000) {
            return String.format(Locale.ROOT, "%.1fK", count / 1000.0);
        }
        if (count < 1_000_000) {
            return (count / 1000) + "K";
        }
        return String.format(Locale.ROOT, "%.1fM", count / 1_000_000.0);
    }
}
