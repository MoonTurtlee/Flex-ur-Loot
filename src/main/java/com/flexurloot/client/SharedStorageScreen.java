package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.network.FlexStoragePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Sleek read-only preview screen for inspecting the contents of a shared backpack, shulker box,
 * bundle, or modded storage item directly from chat. Supports overstacked counts (> 99), full
 * native item hover tooltips, and mouse-wheel scrolling for large backpacks.
 */
public final class SharedStorageScreen extends Screen {
    private static final int SLOT_SIZE = 18;
    private static final int PANEL_PADDING = 10;
    private static final int HEADER_HEIGHT = 28;
    private static final int FOOTER_HEIGHT = 16;
    private static final int SCROLLBAR_WIDTH = 6;

    private static final int PANEL_BG = 0xE610131A;
    private static final int HEADER_BG = 0xCC161B26;
    private static final int SLOT_BG = 0xD91A1F2B;
    private static final int SLOT_BORDER_DARK = 0xFF0C0F16;
    private static final int SLOT_BORDER_LIGHT = 0xFF2D3548;

    private final FlexStoragePayload snapshot;
    private final @Nullable Screen parent;
    private final Map<Integer, FlexStoragePayload.SlotEntry> slotsByIndex;
    private final int columns;
    private final int totalRows;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int gridX;
    private int gridY;
    private int visibleRows;
    private int scrollRow;

    public SharedStorageScreen(FlexStoragePayload snapshot, @Nullable Screen parent) {
        super(snapshot.containerStack().getHoverName());
        this.snapshot = snapshot;
        this.parent = parent;
        this.slotsByIndex = new HashMap<>(snapshot.items().size() * 2);
        for (FlexStoragePayload.SlotEntry entry : snapshot.items()) {
            this.slotsByIndex.put(entry.slot(), entry);
        }
        this.columns = snapshot.totalSlots() > 54 ? 12 : 9;
        this.totalRows = Math.max(1, (snapshot.totalSlots() + this.columns - 1) / this.columns);
    }

    @Override
    protected void init() {
        int maxGridHeight = Math.max(SLOT_SIZE * 3, this.height - 86 - HEADER_HEIGHT - FOOTER_HEIGHT - PANEL_PADDING * 2);
        this.visibleRows = Math.max(1, Math.min(this.totalRows, maxGridHeight / SLOT_SIZE));
        this.scrollRow = Mth.clamp(this.scrollRow, 0, maxScrollRow());

        boolean hasScrollbar = this.totalRows > this.visibleRows;
        int gridW = this.columns * SLOT_SIZE;
        int gridH = this.visibleRows * SLOT_SIZE;

        this.panelWidth = Math.max(210, PANEL_PADDING * 2 + gridW + (hasScrollbar ? SCROLLBAR_WIDTH + 4 : 0));
        this.panelHeight = HEADER_HEIGHT + PANEL_PADDING + gridH + FOOTER_HEIGHT + 4;
        this.panelX = (this.width - this.panelWidth) / 2;
        this.panelY = (this.height - this.panelHeight) / 2;

        this.gridX = this.panelX + (this.panelWidth - gridW - (hasScrollbar ? SCROLLBAR_WIDTH + 4 : 0)) / 2;
        this.gridY = this.panelY + HEADER_HEIGHT + PANEL_PADDING / 2;

        addRenderableWidget(Button.builder(Component.literal("×"), btn -> onClose())
                .bounds(this.panelX + this.panelWidth - 22, this.panelY + 5, 17, 17)
                .build());
    }

    private int maxScrollRow() {
        return Math.max(0, this.totalRows - this.visibleRows);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScrollRow() > 0 && scrollY != 0.0) {
            int delta = scrollY > 0.0 ? -1 : 1;
            this.scrollRow = Mth.clamp(this.scrollRow + delta, 0, maxScrollRow());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        // Clicking outside the panel dismisses cleanly.
        if (mouseX < this.panelX || mouseX > this.panelX + this.panelWidth
                || mouseY < this.panelY || mouseY > this.panelY + this.panelHeight) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE
                || (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode))) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        int accentColor = FlexUrLootClientConfig.withAlpha(FlexUrLootClientConfig.getAccentRgb(), 0xFF);
        guiGraphics.fill(this.panelX, this.panelY, this.panelX + this.panelWidth, this.panelY + this.panelHeight, PANEL_BG);
        guiGraphics.fill(this.panelX + 1, this.panelY + 1, this.panelX + this.panelWidth - 1, this.panelY + HEADER_HEIGHT, HEADER_BG);
        guiGraphics.fill(this.panelX + 1, this.panelY + HEADER_HEIGHT, this.panelX + this.panelWidth - 1, this.panelY + HEADER_HEIGHT + 1, 0xFF283044);
        FlexSelectionTray.drawBorder(guiGraphics, this.panelX, this.panelY, this.panelWidth, this.panelHeight, accentColor);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        int accentColor = FlexUrLootClientConfig.withAlpha(FlexUrLootClientConfig.getAccentRgb(), 0xFF);
        int hoverHighlight = FlexUrLootClientConfig.withAlpha(FlexUrLootClientConfig.getAccentRgb(), 0x48);

        // Container icon in header
        guiGraphics.renderFakeItem(this.snapshot.containerStack(), this.panelX + 7, this.panelY + 6);

        // Container title + subtitle
        int titleX = this.panelX + 27;
        int maxTitleW = this.panelWidth - 54;
        Component styledName = this.snapshot.containerStack().getHoverName().copy()
                .withStyle(this.snapshot.containerStack().getRarity().getStyleModifier());
        String fittedTitle = this.font.plainSubstrByWidth(styledName.getString(), maxTitleW);
        guiGraphics.drawString(this.font, Component.literal(fittedTitle).withStyle(styledName.getStyle()),
                titleX, this.panelY + 5, 0xFFFFFF, true);

        Component subtitle = Component.translatable(
                "gui.flexurloot.storage.subtitle",
                this.snapshot.senderName(),
                this.snapshot.items().size(),
                this.snapshot.totalSlots()
        );
        String fittedSubtitle = this.font.plainSubstrByWidth(subtitle.getString(), maxTitleW);
        guiGraphics.drawString(this.font, fittedSubtitle, titleX, this.panelY + 16, 0x95A0B8, false);

        // Render slot grid
        FlexStoragePayload.SlotEntry hoveredEntry = null;
        for (int visRow = 0; visRow < this.visibleRows; visRow++) {
            int dataRow = this.scrollRow + visRow;
            for (int col = 0; col < this.columns; col++) {
                int slotIdx = dataRow * this.columns + col;
                if (slotIdx >= this.snapshot.totalSlots()) {
                    continue;
                }
                int sx = this.gridX + col * SLOT_SIZE;
                int sy = this.gridY + visRow * SLOT_SIZE;
                boolean hovered = mouseX >= sx && mouseX < sx + SLOT_SIZE && mouseY >= sy && mouseY < sy + SLOT_SIZE;

                drawSlotCell(guiGraphics, sx, sy, hovered ? hoverHighlight : 0);

                FlexStoragePayload.SlotEntry entry = this.slotsByIndex.get(slotIdx);
                if (entry != null && !entry.stack().isEmpty()) {
                    guiGraphics.renderFakeItem(entry.stack(), sx + 1, sy + 1);
                    guiGraphics.renderItemDecorations(this.font, entry.stack(), sx + 1, sy + 1, "");
                    if (entry.realCount() > 1) {
                        drawSlotCount(guiGraphics, sx + 1, sy + 1, entry.realCount());
                    }
                    if (hovered) {
                        hoveredEntry = entry;
                    }
                }
            }
        }

        // Scrollbar for tall backpacks
        if (maxScrollRow() > 0) {
            int trackX = this.gridX + this.columns * SLOT_SIZE + 4;
            int trackY = this.gridY;
            int trackH = this.visibleRows * SLOT_SIZE;
            guiGraphics.fill(trackX, trackY, trackX + SCROLLBAR_WIDTH, trackY + trackH, 0x88181D28);

            int thumbH = Math.max(16, trackH * this.visibleRows / this.totalRows);
            int thumbY = trackY + (trackH - thumbH) * this.scrollRow / maxScrollRow();
            guiGraphics.fill(trackX + 1, thumbY, trackX + SCROLLBAR_WIDTH - 1, thumbY + thumbH, accentColor);
        }

        // Footer hint
        Component footer = Component.translatable(
                maxScrollRow() > 0 ? "gui.flexurloot.storage.footer_scroll" : "gui.flexurloot.storage.footer"
        );
        int footerY = this.panelY + this.panelHeight - FOOTER_HEIGHT + 3;
        guiGraphics.drawCenteredString(this.font, footer, this.panelX + this.panelWidth / 2, footerY, 0x8490A8);

        // Hover tooltip for inspected item
        if (hoveredEntry != null && this.minecraft != null) {
            List<Component> tooltip = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, hoveredEntry.stack()));
            if (hoveredEntry.realCount() > 99) {
                tooltip.add(Component.translatable("gui.flexurloot.storage.exact_count", hoveredEntry.realCount())
                        .withStyle(ChatFormatting.GRAY));
            }
            guiGraphics.renderTooltip(this.font, tooltip, hoveredEntry.stack().getTooltipImage(), hoveredEntry.stack(), mouseX, mouseY);
        }
    }

    private void drawSlotCell(GuiGraphics guiGraphics, int x, int y, int hoverOverlay) {
        guiGraphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_BG);
        guiGraphics.fill(x, y, x + SLOT_SIZE, y + 1, SLOT_BORDER_DARK);
        guiGraphics.fill(x, y, x + 1, y + SLOT_SIZE, SLOT_BORDER_DARK);
        guiGraphics.fill(x, y + SLOT_SIZE - 1, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_BORDER_LIGHT);
        guiGraphics.fill(x + SLOT_SIZE - 1, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_BORDER_LIGHT);
        if (hoverOverlay != 0) {
            guiGraphics.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, hoverOverlay);
        }
    }

    private void drawSlotCount(GuiGraphics guiGraphics, int itemX, int itemY, int count) {
        String text = formatCompactCount(count);
        float scale = text.length() >= 3 ? 0.72F : 1.0F;
        int rawW = this.font.width(text);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 220.0F);
        if (scale < 1.0F) {
            float drawX = itemX + 16.5F - rawW * scale;
            float drawY = itemY + 16.5F - 8.0F * scale;
            guiGraphics.pose().translate(drawX, drawY, 0.0F);
            guiGraphics.pose().scale(scale, scale, 1.0F);
            guiGraphics.drawString(this.font, text, 0, 0, 0xFFFFFF, true);
        } else {
            guiGraphics.drawString(this.font, text, itemX + 19 - 2 - rawW, itemY + 9, 0xFFFFFF, true);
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
