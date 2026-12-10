package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.network.FlexItemsPayload;
import com.flexurloot.network.FlexPokemonPayload.Appearance;
import com.flexurloot.network.SharePokemonPayload;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class FlexSelectionTray {
    public static final int SLOT_STEP = 18;
    public static final int TRAY_HEIGHT = 24;
    public static final int PADDING = 4;
    public static final int BUTTON_GAP = 4;
    public static final int BUTTON_HEIGHT = 16;
    private static final int TO_CHAT_BTN_WIDTH = 16;

    private static final int MAX_OVERFLOW_TOOLTIP_ITEMS = 12;
    private static final int MAX_CHAT_LENGTH = 256;
    private static final int SCREEN_HORIZONTAL_MARGIN = 16;

    private static final int BASE_BG_RGB = 0x14161D;
    private static final int SLOT_BG_COLOR = 0x662B3040;
    private static final int SLOT_HOVER_BG = 0x88AA3333;
    private static final int OVERFLOW_BG = 0x8824384D;
    private static final int OVERFLOW_HOVER_BG = 0xAA2F5577;
    private static final int TO_CHAT_BG = 0xFF28557A;
    private static final int TO_CHAT_HOVER_BG = 0xFF3470A3;
    private static final int SEND_BG = 0xFF237A4B;
    private static final int SEND_HOVER_BG = 0xFF2E9E61;
    private static final int CLEAR_BG = 0xFF7A2828;
    private static final int CLEAR_HOVER_BG = 0xFFA63636;

    public static final Component SEND_LABEL = Component.translatable("gui.flexurloot.send");
    public static final Component CLEAR_LABEL = Component.translatable("gui.flexurloot.clear");
    private static final Component TO_CHAT_LABEL = Component.literal("#");
    private static final Component TO_CHAT_TOOLTIP = Component.translatable("gui.flexurloot.to_chat_tooltip");

    private static final List<FlexItemsPayload.SlotEntry> SELECTED = new ArrayList<>();
    private static final List<PokemonPreview> SELECTED_POKEMON = new ArrayList<>();
    private static final List<ItemStack> SCRATCH_VISIBLE_STACKS = new ArrayList<>(12);
    private static int activeContainerId = Integer.MIN_VALUE;
    private static @Nullable Screen activePokemonScreen;

    private FlexSelectionTray() {
    }

    public static boolean isEmpty() {
        return SELECTED.isEmpty() && SELECTED_POKEMON.isEmpty();
    }

    public static void clear() {
        SELECTED.clear();
        activeContainerId = Integer.MIN_VALUE;
        SELECTED_POKEMON.clear();
        activePokemonScreen = null;
    }

    public static boolean toggleSlot(AbstractContainerScreen<?> screen, FlexItemsPayload.SlotEntry entry) {
        int containerId = resolveContainerId(screen);
        if (activeContainerId != containerId) {
            clear();
            activeContainerId = containerId;
        }

        int existingIndex = SELECTED.indexOf(entry);
        if (existingIndex >= 0) {
            SELECTED.remove(existingIndex);
            playClick(0.85F);
            return true;
        }

        if (SELECTED.size() >= selectionLimit()) {
            playClick(0.55F);
            return true;
        }

        SELECTED.add(entry);
        playClick(1.2F);
        return true;
    }

    public static void togglePokemon(Screen screen, UUID id, Component name, Appearance appearance) {
        if (screen != activePokemonScreen) {
            clear();
            activePokemonScreen = screen;
        }
        if (SELECTED_POKEMON.removeIf(entry -> entry.id().equals(id))) {
            playClick(0.85F);
        } else if (SELECTED_POKEMON.size() >= selectionLimit()) {
            playClick(0.55F);
        } else {
            SELECTED_POKEMON.add(new PokemonPreview(id, name, new CobblemonPortrait(appearance)));
            playClick(1.2F);
        }
    }

    public static boolean hasPokemonSelection(Screen screen) {
        return screen == activePokemonScreen && !SELECTED_POKEMON.isEmpty();
    }

    public static boolean isPokemonSelected(Screen screen, UUID id) {
        return hasPokemonSelection(screen) && SELECTED_POKEMON.stream().anyMatch(entry -> entry.id().equals(id));
    }

    private static int selectionLimit() {
        int configured = FlexUrLootServerConfig.getMaxItemsPerMessage();
        return configured > 0 ? Math.min(configured, FlexItemsPayload.MAX_WIRE_SLOTS) : FlexItemsPayload.MAX_WIRE_SLOTS;
    }

    public static boolean sendQueued(Screen screen) {
        if (hasPokemonSelection(screen)) {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            if (connection == null || !connection.hasChannel(SharePokemonPayload.TYPE)) {
                clear();
                return false;
            }
            PacketDistributor.sendToServer(new SharePokemonPayload(SELECTED_POKEMON.stream().map(PokemonPreview::id).toList()));
            clear();
            playClick(1.35F);
            return true;
        }
        return screen instanceof AbstractContainerScreen<?> container && sendQueuedItems(container);
    }

    private static boolean sendQueuedItems(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        pruneInvalid(screen, minecraft);
        if (SELECTED.isEmpty()) {
            return false;
        }

        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null || !connection.hasChannel(FlexItemsPayload.TYPE)) {
            clear();
            return false;
        }

        int containerId = resolveContainerId(screen);
        PacketDistributor.sendToServer(new FlexItemsPayload(containerId, List.copyOf(SELECTED)));
        clear();
        playClick(1.35F);
        return true;
    }

    public static boolean insertQueuedIntoChat(Screen screen) {
        if (hasPokemonSelection(screen)) {
            return insertQueuedPokemon();
        }
        return screen instanceof AbstractContainerScreen<?> container && insertQueuedItems(container);
    }

    private static boolean insertQueuedPokemon() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return false;
        }
        StringBuilder tokens = new StringBuilder();
        for (PokemonPreview entry : SELECTED_POKEMON) {
            String token = CobblemonShareScreens.chatToken(entry.id());
            if (token.isEmpty()) {
                continue;
            }
            if (tokens.length() + token.length() + 1 > MAX_CHAT_LENGTH) {
                minecraft.player.displayClientMessage(Component.translatable("chat.flexurloot.pokemon.draft_limit"), false);
                break;
            }
            tokens.append(token).append(' ');
        }
        if (tokens.isEmpty()) {
            clear();
            minecraft.player.displayClientMessage(Component.translatable("chat.flexurloot.pokemon.selection_unavailable"), false);
            return true;
        }
        clear();
        playClick(1.25F);
        minecraft.setScreen(new ChatScreen(tokens.toString()));
        return true;
    }

    private static boolean insertQueuedItems(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        pruneInvalid(screen, minecraft);
        if (SELECTED.isEmpty() || minecraft.player == null) {
            return false;
        }

        StringBuilder tokens = new StringBuilder();
        for (FlexItemsPayload.SlotEntry entry : SELECTED) {
            String token = buildChatTokenForEntry(screen, minecraft, entry);
            if (!token.isEmpty()) {
                if (!tokens.isEmpty()) {
                    tokens.append(' ');
                }
                tokens.append(token);
            }
        }
        if (tokens.isEmpty()) {
            return false;
        }
        tokens.append(' ');

        clear();
        playClick(1.25F);
        minecraft.setScreen(new ChatScreen(tokens.toString()));
        return true;
    }

    private static String buildChatTokenForEntry(
            AbstractContainerScreen<?> screen,
            Minecraft minecraft,
            FlexItemsPayload.SlotEntry entry
    ) {
        if (entry.playerInventorySlot()) {
            return "#inv:" + entry.slotIndex();
        }
        Slot slot = findSlot(screen, minecraft, entry);
        if (slot != null && minecraft.player != null && slot.container == minecraft.player.getInventory()) {
            int invSlot = slot.getContainerSlot();
            if (invSlot >= 0 && invSlot < minecraft.player.getInventory().getContainerSize()) {
                return "#inv:" + invSlot;
            }
        }
        ItemStack stack = resolveLiveStack(screen, minecraft, entry);
        return RecipeViewerCompat.toReferenceToken(stack);
    }

    public static void renderSlotHighlights(AbstractContainerScreen<?> screen, GuiGraphics guiGraphics) {
        if (!FlexUrLootClientConfig.isHighlightSelectedSlots()) {
            return;
        }
        if (SELECTED.isEmpty() || resolveContainerId(screen) != activeContainerId) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }

        for (FlexItemsPayload.SlotEntry entry : SELECTED) {
            Slot slot = findSlot(screen, minecraft, entry);
            if (slot == null || !slot.hasItem()) {
                continue;
            }
            drawConfiguredSlotHighlight(guiGraphics, slot.x, slot.y);
        }
    }

    public static void drawConfiguredSlotHighlight(GuiGraphics guiGraphics, int x, int y) {
        drawConfiguredSlotHighlight(guiGraphics, x, y, 16, 16);
    }

    public static void drawConfiguredSlotHighlight(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        if (!FlexUrLootClientConfig.isHighlightSelectedSlots()) {
            return;
        }
        int rgb = FlexUrLootClientConfig.getSlotHighlightRgb();
        FlexUrLootClientConfig.SlotHighlightStyle style = FlexUrLootClientConfig.getSlotHighlightStyle();
        int fillAlpha = Math.round(FlexUrLootClientConfig.getSlotHighlightOpacityPercent() * 2.55F);

        if (style != FlexUrLootClientConfig.SlotHighlightStyle.BORDER_ONLY && fillAlpha > 0) {
            guiGraphics.fill(x, y, x + width, y + height, FlexUrLootClientConfig.withAlpha(rgb, fillAlpha));
        }
        if (style != FlexUrLootClientConfig.SlotHighlightStyle.FILL_ONLY) {
            drawBorder(guiGraphics, x, y, width, height, FlexUrLootClientConfig.withAlpha(rgb, 0xFF));
        }
    }

    public static void drawBorder(GuiGraphics guiGraphics, int x, int y, int width, int height, int color) {
        guiGraphics.fill(x, y, x + width, y + 1, color);
        guiGraphics.fill(x, y + height - 1, x + width, y + height, color);
        guiGraphics.fill(x, y + 1, x + 1, y + height - 1, color);
        guiGraphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    public static void renderTray(AbstractContainerScreen<?> screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        pruneInvalid(screen, minecraft);
        if (SELECTED.isEmpty() || !FlexUrLootClientConfig.isShowSelectionTray()) {
            return;
        }

        Font font = minecraft.font;
        TrayLayout layout = computeLayout(screen.width, screen.height, SELECTED.size(), font);

        SCRATCH_VISIBLE_STACKS.clear();
        try {
            for (int i = 0; i < layout.visibleCount; i++) {
                SCRATCH_VISIBLE_STACKS.add(resolveLiveStack(screen, minecraft, SELECTED.get(i)));
            }

            HoverResult hover = renderTrayPanel(guiGraphics, font, layout, SCRATCH_VISIBLE_STACKS, List.of(), mouseX, mouseY, true);
            if (hover.hoveredSlot >= 0) {
                guiGraphics.renderTooltip(font, SCRATCH_VISIBLE_STACKS.get(hover.hoveredSlot), mouseX, mouseY);
            } else if (hover.overflowHovered) {
                List<Component> overflowTooltip = buildOverflowTooltip(screen, minecraft, layout.visibleCount);
                if (!overflowTooltip.isEmpty()) {
                    guiGraphics.renderComponentTooltip(font, overflowTooltip, mouseX, mouseY);
                }
            } else if (hover.toChatHovered) {
                guiGraphics.renderTooltip(font, TO_CHAT_TOOLTIP, mouseX, mouseY);
            }
        } finally {
            SCRATCH_VISIBLE_STACKS.clear();
        }
    }

    public static void renderPokemonTray(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!hasPokemonSelection(screen) || !FlexUrLootClientConfig.isShowSelectionTray()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        TrayLayout layout = computeLayout(screen.width, screen.height, SELECTED_POKEMON.size(), font);
        HoverResult hover = renderTrayPanel(graphics, font, layout, List.of(), SELECTED_POKEMON, mouseX, mouseY, true);
        if (hover.hoveredSlot >= 0) {
            graphics.renderTooltip(font, SELECTED_POKEMON.get(hover.hoveredSlot).name(), mouseX, mouseY);
        } else if (hover.overflowHovered) {
            List<Component> lines = new ArrayList<>();
            int shownUntil = Math.min(SELECTED_POKEMON.size(), layout.visibleCount + MAX_OVERFLOW_TOOLTIP_ITEMS);
            lines.add(Component.translatable("gui.flexurloot.more_pokemon", SELECTED_POKEMON.size() - layout.visibleCount)
                    .withStyle(ChatFormatting.AQUA));
            for (int index = layout.visibleCount; index < shownUntil; index++) {
                lines.add(SELECTED_POKEMON.get(index).name());
            }
            if (shownUntil < SELECTED_POKEMON.size()) {
                lines.add(Component.literal("... +" + (SELECTED_POKEMON.size() - shownUntil)).withStyle(ChatFormatting.GRAY));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else if (hover.toChatHovered) {
            graphics.renderTooltip(font, TO_CHAT_TOOLTIP, mouseX, mouseY);
        }
    }

    public static void renderTrayPreview(
            GuiGraphics guiGraphics,
            Font font,
            int centerX,
            int topY,
            int maxWidth,
            List<ItemStack> sampleItems,
            int simulatedTotalCount
    ) {
        TrayLayout layout = computeLayoutInBounds(centerX, topY, maxWidth, simulatedTotalCount, font);
        SCRATCH_VISIBLE_STACKS.clear();
        try {
            for (int i = 0; i < layout.visibleCount; i++) {
                SCRATCH_VISIBLE_STACKS.add(sampleItems.get(i % sampleItems.size()));
            }
            renderTrayPanel(guiGraphics, font, layout, SCRATCH_VISIBLE_STACKS, List.of(), Integer.MIN_VALUE, Integer.MIN_VALUE, false);
        } finally {
            SCRATCH_VISIBLE_STACKS.clear();
        }
    }

    private static HoverResult renderTrayPanel(
            GuiGraphics guiGraphics,
            Font font,
            TrayLayout layout,
            List<ItemStack> visibleStacks,
            List<PokemonPreview> pokemon,
            int mouseX,
            int mouseY,
            boolean interactive
    ) {
        int accentRgb = FlexUrLootClientConfig.getAccentRgb();
        int accentOpaque = FlexUrLootClientConfig.withAlpha(accentRgb, 0xFF);
        int bgOpacityPercent = FlexUrLootClientConfig.getTrayOpacityPercent();
        boolean showBorder = FlexUrLootClientConfig.isShowTrayBorder();
        boolean showCount = FlexUrLootClientConfig.isTrayShowStackCount();
        boolean showDurability = FlexUrLootClientConfig.isTrayShowDurabilityBar();

        guiGraphics.pose().pushPose();
        if (interactive) {
            guiGraphics.pose().translate(0.0F, 0.0F, 260.0F);
        }

        if (bgOpacityPercent > 0) {
            int bgAlpha = Math.round(bgOpacityPercent * 2.55F);
            int bgColor = FlexUrLootClientConfig.withAlpha(BASE_BG_RGB, bgAlpha);
            guiGraphics.fill(layout.x, layout.y, layout.x + layout.width, layout.y + TRAY_HEIGHT, bgColor);
        }

        if (showBorder) {
            drawBorder(guiGraphics, layout.x, layout.y, layout.width, TRAY_HEIGHT, accentOpaque);
        }

        for (int i = 0; i < layout.visibleCount; i++) {
            int slotX = layout.slotsStartX + i * SLOT_STEP;
            int slotY = layout.slotsY;
            boolean hovered = interactive && isInside(mouseX, mouseY, slotX, slotY, 16, 16);
            if (hovered || bgOpacityPercent > 0) {
                guiGraphics.fill(slotX - 1, slotY - 1, slotX + 17, slotY + 17, hovered ? SLOT_HOVER_BG : SLOT_BG_COLOR);
            }
        }

        boolean overflowHovered = false;
        if (layout.showOverflowBadge) {
            overflowHovered = interactive && isInside(mouseX, mouseY, layout.overflowX, layout.buttonY, layout.overflowWidth, BUTTON_HEIGHT);
            guiGraphics.fill(
                    layout.overflowX,
                    layout.buttonY,
                    layout.overflowX + layout.overflowWidth,
                    layout.buttonY + BUTTON_HEIGHT,
                    overflowHovered ? OVERFLOW_HOVER_BG : OVERFLOW_BG
            );
            int textX = layout.overflowX + (layout.overflowWidth - font.width(layout.overflowText)) / 2;
            guiGraphics.drawString(font, layout.overflowText, textX, layout.buttonY + 4, accentOpaque, true);
        }

        boolean toChatHovered = false;
        if (layout.showToChatButton) {
            toChatHovered = interactive && isInside(mouseX, mouseY, layout.toChatX, layout.buttonY, TO_CHAT_BTN_WIDTH, BUTTON_HEIGHT);
            guiGraphics.fill(
                    layout.toChatX,
                    layout.buttonY,
                    layout.toChatX + TO_CHAT_BTN_WIDTH,
                    layout.buttonY + BUTTON_HEIGHT,
                    toChatHovered ? TO_CHAT_HOVER_BG : TO_CHAT_BG
            );
            int hashX = layout.toChatX + (TO_CHAT_BTN_WIDTH - font.width(TO_CHAT_LABEL)) / 2;
            guiGraphics.drawString(font, TO_CHAT_LABEL, hashX, layout.buttonY + 4, 0xE6F7FF, true);
        }

        boolean sendHovered = interactive && isInside(mouseX, mouseY, layout.sendX, layout.buttonY, layout.sendWidth, BUTTON_HEIGHT);
        guiGraphics.fill(
                layout.sendX,
                layout.buttonY,
                layout.sendX + layout.sendWidth,
                layout.buttonY + BUTTON_HEIGHT,
                sendHovered ? SEND_HOVER_BG : SEND_BG
        );
        guiGraphics.drawString(font, SEND_LABEL, layout.sendX + 6, layout.buttonY + 4, 0xFFFFFF, true);

        boolean clearHovered = interactive && isInside(mouseX, mouseY, layout.clearX, layout.buttonY, layout.clearWidth, BUTTON_HEIGHT);
        guiGraphics.fill(
                layout.clearX,
                layout.buttonY,
                layout.clearX + layout.clearWidth,
                layout.buttonY + BUTTON_HEIGHT,
                clearHovered ? CLEAR_HOVER_BG : CLEAR_BG
        );
        int clearTextX = layout.clearX + (layout.clearWidth - font.width(CLEAR_LABEL)) / 2;
        guiGraphics.drawString(font, CLEAR_LABEL, clearTextX, layout.buttonY + 4, 0xFFFFFF, true);

        int hoveredSlot = -1;
        for (int i = 0; i < layout.visibleCount; i++) {
            int slotX = layout.slotsStartX + i * SLOT_STEP;
            int slotY = layout.slotsY;
            boolean hovered = interactive && isInside(mouseX, mouseY, slotX, slotY, 16, 16);

            if (!pokemon.isEmpty()) {
                renderPokemonPreview(pokemon.get(i), guiGraphics, font, slotX, slotY);
            } else {
                ItemStack stack = visibleStacks.get(i);
                if (stack.isEmpty()) {
                    continue;
                }
                guiGraphics.renderFakeItem(stack, slotX, slotY);
                ChatItemRenderer.renderItemDecorationsConfigured(guiGraphics, font, stack, slotX, slotY, showCount, showDurability);
            }
            if (hovered) {
                hoveredSlot = i;
            }
        }
        guiGraphics.pose().popPose();

        return new HoverResult(hoveredSlot, overflowHovered, toChatHovered);
    }

    private static void renderPokemonPreview(PokemonPreview pokemon, GuiGraphics graphics, Font font, int x, int y) {
        graphics.enableScissor(x, y, x + 16, y + 16);
        try {
            if (!pokemon.portrait().render(graphics, x, y, 16, 255)) {
                graphics.drawString(font, "?", x + (16 - font.width("?")) / 2, y + 4, 0xFFFFFF, false);
            }
        } finally {
            graphics.flush();
            graphics.disableScissor();
        }
    }

    public static boolean handleMouseClick(Screen screen, double mouseX, double mouseY, int button) {
        if (button != 0 || !FlexUrLootClientConfig.isShowSelectionTray()) {
            return false;
        }

        Minecraft minecraft = Minecraft.getInstance();
        List<?> selection = SELECTED_POKEMON;
        if (screen instanceof AbstractContainerScreen<?> container) {
            pruneInvalid(container, minecraft);
            selection = SELECTED;
        } else if (screen != activePokemonScreen) {
            return false;
        }
        if (selection.isEmpty()) {
            return false;
        }

        TrayLayout layout = computeLayout(screen.width, screen.height, selection.size(), minecraft.font);
        if (!isInside(mouseX, mouseY, layout.x, layout.y, layout.width, TRAY_HEIGHT)) {
            return false;
        }

        for (int i = 0; i < layout.visibleCount; i++) {
            int slotX = layout.slotsStartX + i * SLOT_STEP;
            int slotY = layout.slotsY;
            if (isInside(mouseX, mouseY, slotX - 1, slotY - 1, 18, 18)) {
                selection.remove(i);
                playClick(0.85F);
                return true;
            }
        }

        if (layout.showToChatButton && isInside(mouseX, mouseY, layout.toChatX, layout.buttonY, TO_CHAT_BTN_WIDTH, BUTTON_HEIGHT)) {
            return insertQueuedIntoChat(screen);
        }

        if (isInside(mouseX, mouseY, layout.sendX, layout.buttonY, layout.sendWidth, BUTTON_HEIGHT)) {
            return sendQueued(screen);
        }

        if (isInside(mouseX, mouseY, layout.clearX, layout.buttonY, layout.clearWidth, BUTTON_HEIGHT)) {
            clear();
            playClick(0.8F);
            return true;
        }

        return true;
    }

    public static void playClick(float pitch) {
        if (!FlexUrLootClientConfig.isPlaySoundFeedback()) {
            return;
        }
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.35F)
        );
    }

    private static List<Component> buildOverflowTooltip(
            AbstractContainerScreen<?> screen,
            Minecraft minecraft,
            int visibleCount
    ) {
        int hiddenCount = SELECTED.size() - visibleCount;
        if (hiddenCount <= 0) {
            return List.of();
        }

        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.flexurloot.more_items", hiddenCount).withStyle(ChatFormatting.AQUA));

        int shown = 0;
        for (int i = visibleCount; i < SELECTED.size(); i++) {
            if (shown >= MAX_OVERFLOW_TOOLTIP_ITEMS) {
                int remaining = SELECTED.size() - i;
                lines.add(Component.literal("... +" + remaining).withStyle(ChatFormatting.GRAY));
                break;
            }
            ItemStack stack = resolveLiveStack(screen, minecraft, SELECTED.get(i));
            if (!stack.isEmpty()) {
                Component line = Component.literal("• ")
                        .withStyle(ChatFormatting.DARK_GRAY)
                        .append(stack.getHoverName().copy().withStyle(stack.getRarity().getStyleModifier()));
                lines.add(line);
                shown++;
            }
        }
        return lines;
    }

    private static void pruneInvalid(AbstractContainerScreen<?> screen, Minecraft minecraft) {
        if (SELECTED.isEmpty()) {
            return;
        }
        if (minecraft.player == null || resolveContainerId(screen) != activeContainerId) {
            clear();
            return;
        }

        Iterator<FlexItemsPayload.SlotEntry> iterator = SELECTED.iterator();
        while (iterator.hasNext()) {
            FlexItemsPayload.SlotEntry entry = iterator.next();
            if (resolveLiveStack(screen, minecraft, entry).isEmpty()) {
                iterator.remove();
            }
        }
    }

    private static int resolveContainerId(AbstractContainerScreen<?> screen) {
        return screen instanceof CreativeModeInventoryScreen ? 0 : screen.getMenu().containerId;
    }

    private static ItemStack resolveLiveStack(AbstractContainerScreen<?> screen, Minecraft minecraft, FlexItemsPayload.SlotEntry entry) {
        if (minecraft.player == null || entry.slotIndex() < 0) {
            return ItemStack.EMPTY;
        }
        if (entry.playerInventorySlot()) {
            if (entry.slotIndex() >= minecraft.player.getInventory().getContainerSize()) {
                return ItemStack.EMPTY;
            }
            return minecraft.player.getInventory().getItem(entry.slotIndex());
        }
        AbstractContainerMenu menu = screen.getMenu();
        if (entry.slotIndex() >= menu.slots.size()) {
            return ItemStack.EMPTY;
        }
        return menu.getSlot(entry.slotIndex()).getItem();
    }

    public static int resolveCreativeInventorySlot(
            CreativeModeInventoryScreen creativeScreen,
            Slot slot,
            Minecraft minecraft
    ) {
        if (minecraft.player == null || slot.container != minecraft.player.getInventory()) {
            return -1;
        }

        int slotIdx = slot.getContainerSlot();
        if (creativeScreen.isInventoryOpen()) {
            AbstractContainerMenu inventoryMenu = minecraft.player.inventoryMenu;
            if (slotIdx < 0 || slotIdx >= inventoryMenu.slots.size()) {
                return -1;
            }
            slotIdx = inventoryMenu.slots.get(slotIdx).getContainerSlot();
        }

        if (slotIdx < 0 || slotIdx >= minecraft.player.getInventory().getContainerSize()) {
            return -1;
        }
        return slotIdx;
    }

    private static Slot findSlot(AbstractContainerScreen<?> screen, Minecraft minecraft, FlexItemsPayload.SlotEntry entry) {
        if (entry.playerInventorySlot()) {
            if (screen instanceof CreativeModeInventoryScreen creativeScreen) {
                for (Slot slot : screen.getMenu().slots) {
                    if (resolveCreativeInventorySlot(creativeScreen, slot, minecraft) == entry.slotIndex()) {
                        return slot;
                    }
                }
                return null;
            }
            for (Slot slot : screen.getMenu().slots) {
                if (slot.container == minecraft.player.getInventory() && slot.getContainerSlot() == entry.slotIndex()) {
                    return slot;
                }
            }
            return null;
        }
        AbstractContainerMenu menu = screen.getMenu();
        if (entry.slotIndex() >= 0 && entry.slotIndex() < menu.slots.size()) {
            return menu.getSlot(entry.slotIndex());
        }
        return null;
    }

    private static TrayLayout computeLayout(int screenWidth, int screenHeight, int totalSelected, Font font) {
        int marginY = FlexUrLootClientConfig.getTrayMarginY();
        int y;
        if (FlexUrLootClientConfig.getTrayPosition() == FlexUrLootClientConfig.TrayPosition.TOP) {
            y = Math.min(screenHeight - TRAY_HEIGHT, marginY);
        } else {
            y = Math.max(0, screenHeight - TRAY_HEIGHT - marginY);
            y = RecipeViewerCompat.avoidBottomSearchBar(screenWidth, screenHeight, y, TRAY_HEIGHT);
        }
        int maxTrayWidth = Math.max(140, screenWidth - SCREEN_HORIZONTAL_MARGIN);
        return computeLayoutInBounds(screenWidth / 2, y, maxTrayWidth, totalSelected, font);
    }

    private static TrayLayout computeLayoutInBounds(
            int centerX,
            int y,
            int maxTrayWidth,
            int totalSelected,
            Font font
    ) {
        int maxVisibleConfigured = FlexUrLootClientConfig.getMaxVisibleTraySlots();
        boolean allowOverflowBadge = FlexUrLootClientConfig.isShowOverflowBadge();
        boolean showToChatButton = FlexUrLootServerConfig.isChatPlaceholderEnabled();

        int toChatSectionWidth = showToChatButton ? BUTTON_GAP + TO_CHAT_BTN_WIDTH : 0;
        int sendWidth = font.width(SEND_LABEL) + 12;
        int clearWidth = Math.max(16, font.width(CLEAR_LABEL) + 8);
        int fixedButtonsWidth = PADDING + toChatSectionWidth + BUTTON_GAP + sendWidth + BUTTON_GAP + clearWidth + PADDING;

        int maxSlotsWithoutBadge = Math.max(1, (maxTrayWidth - fixedButtonsWidth) / SLOT_STEP);
        int visualCap = Math.min(maxVisibleConfigured, maxSlotsWithoutBadge);

        int visibleCount = Math.min(totalSelected, visualCap);
        int hiddenCount = totalSelected - visibleCount;

        boolean showOverflowBadge = allowOverflowBadge && hiddenCount > 0;
        String overflowText = "";
        int overflowWidth = 0;
        if (showOverflowBadge) {
            overflowText = "+" + hiddenCount;
            overflowWidth = Math.max(18, font.width(overflowText) + 8);
            int maxSlotsWithBadge = Math.max(1, (maxTrayWidth - fixedButtonsWidth - BUTTON_GAP - overflowWidth) / SLOT_STEP);
            visibleCount = Math.min(totalSelected - 1, Math.min(maxVisibleConfigured, maxSlotsWithBadge));
            visibleCount = Math.max(1, visibleCount);
            hiddenCount = totalSelected - visibleCount;
            overflowText = "+" + hiddenCount;
            overflowWidth = Math.max(18, font.width(overflowText) + 8);
        }

        int slotsWidth = visibleCount * SLOT_STEP;
        int overflowSectionWidth = showOverflowBadge ? BUTTON_GAP + overflowWidth : 0;
        int totalWidth = PADDING + slotsWidth + overflowSectionWidth + toChatSectionWidth + BUTTON_GAP + sendWidth + BUTTON_GAP + clearWidth + PADDING;

        int x = centerX - totalWidth / 2;
        int slotsStartX = x + PADDING + 1;
        int slotsY = y + (TRAY_HEIGHT - 16) / 2;
        int overflowX = x + PADDING + slotsWidth + BUTTON_GAP;
        int toChatX = x + PADDING + slotsWidth + overflowSectionWidth + BUTTON_GAP;
        int sendX = x + PADDING + slotsWidth + overflowSectionWidth + toChatSectionWidth + BUTTON_GAP;
        int clearX = sendX + sendWidth + BUTTON_GAP;
        int buttonY = y + (TRAY_HEIGHT - BUTTON_HEIGHT) / 2;

        return new TrayLayout(
                x, y, totalWidth,
                visibleCount, showOverflowBadge, showToChatButton,
                slotsStartX, slotsY,
                overflowX, overflowWidth, overflowText,
                toChatX,
                sendX, sendWidth,
                clearX, clearWidth,
                buttonY
        );
    }

    private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private record PokemonPreview(UUID id, Component name, CobblemonPortrait portrait) {
    }

    private record HoverResult(int hoveredSlot, boolean overflowHovered, boolean toChatHovered) {
    }

    private record TrayLayout(
            int x,
            int y,
            int width,
            int visibleCount,
            boolean showOverflowBadge,
            boolean showToChatButton,
            int slotsStartX,
            int slotsY,
            int overflowX,
            int overflowWidth,
            String overflowText,
            int toChatX,
            int sendX,
            int sendWidth,
            int clearX,
            int clearWidth,
            int buttonY
    ) {
    }
}
