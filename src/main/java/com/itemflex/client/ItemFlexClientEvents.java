package com.itemflex.client;

import com.itemflex.config.ItemFlexServerConfig;
import com.itemflex.flex.FlexEffect;
import com.itemflex.flex.ItemFlexFormatter;
import com.itemflex.network.FlexItemsPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class ItemFlexClientEvents {
    private ItemFlexClientEvents() {
    }

    @SubscribeEvent
    public static void onScreenMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof ChatScreen && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT && !Screen.hasShiftDown()) {
            if (handleChatItemClick(event.getMouseX(), event.getMouseY())) {
                event.setCanceled(true);
                return;
            }
        }

        if (!(event.getScreen() instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }

        if (FlexSelectionTray.handleMouseClick(containerScreen, event.getMouseX(), event.getMouseY(), event.getButton())) {
            event.setCanceled(true);
            return;
        }

        InputConstants.Key pressedButton = InputConstants.Type.MOUSE.getOrCreate(event.getButton());
        if (handleFlexInput(containerScreen, pressedButton)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }

        if (isTypingInTextField(containerScreen)) {
            return;
        }

        if (!FlexSelectionTray.isEmpty()
                && (event.getKeyCode() == GLFW.GLFW_KEY_ENTER || event.getKeyCode() == GLFW.GLFW_KEY_KP_ENTER)) {
            if (FlexSelectionTray.sendQueued(containerScreen)) {
                event.setCanceled(true);
                return;
            }
        }

        InputConstants.Key pressedKey = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
        if (handleFlexInput(containerScreen, pressedKey)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onContainerForegroundRender(ContainerScreenEvent.Render.Foreground event) {
        FlexSelectionTray.renderSlotHighlights(event.getContainerScreen(), event.getGuiGraphics());
    }

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen == null && minecraft.level != null) {
            FlexShowcaseOverlay.render(event.getGuiGraphics());
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof AbstractContainerScreen<?> containerScreen) {
            FlexSelectionTray.renderTray(containerScreen, event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
        }
        // Only render showcase overlay over in-world gameplay screens (never Pause/Game Menu, Options, or Title Screen)
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && (screen instanceof AbstractContainerScreen<?> || screen instanceof ChatScreen)) {
            FlexShowcaseOverlay.render(event.getGuiGraphics());
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?>) {
            FlexSelectionTray.clear();
        }
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FlexSelectionTray.clear();
        FlexShowcaseOverlay.clear();
        ChatItemRenderer.clearCache();
    }

    private static boolean handleChatItemClick(double mouseX, double mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        Style style = minecraft.gui.getChat().getClickedComponentStyleAt(mouseX, mouseY);
        if (style == null) {
            return false;
        }

        HoverEvent hoverEvent = style.getHoverEvent();
        if (hoverEvent == null || hoverEvent.getAction() != HoverEvent.Action.SHOW_ITEM) {
            return false;
        }
        HoverEvent.ItemStackInfo itemInfo = hoverEvent.getValue(HoverEvent.Action.SHOW_ITEM);
        if (itemInfo == null) {
            return false;
        }
        ItemStack stack = itemInfo.getItemStack();
        if (stack.isEmpty()) {
            return false;
        }

        String insertion = style.getInsertion();
        FlexEffect effect = ItemFlexFormatter.getIconEffect(style);
        if (effect == null) {
            // Also allow clicking the item name next to a solo flexed icon
            if (insertion == null || insertion.isBlank()) {
                return false;
            }
            effect = FlexEffect.AUTO.resolveFor(stack);
        }
        if (!effect.hasShowcase()) {
            return false;
        }

        Component senderName = (insertion != null && !insertion.isBlank())
                ? Component.literal(insertion)
                : Component.literal("ItemFlex");

        minecraft.setScreen(null);
        FlexShowcaseOverlay.trigger(senderName, stack, effect);
        return true;
    }

    private static boolean handleFlexInput(AbstractContainerScreen<?> screen, InputConstants.Key input) {
        if (ModKeyMappings.FLEX_ITEM.isActiveAndMatches(input)) {
            return sendSingleHoveredSlot(screen);
        }
        if (ModKeyMappings.QUEUE_ITEM.isActiveAndMatches(input) && ItemFlexServerConfig.isMultiItemFlexAllowed()) {
            return queueHoveredSlot(screen);
        }
        return false;
    }

    private static boolean sendSingleHoveredSlot(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        FlexItemsPayload.SlotEntry entry = resolveHoveredSlotEntry(screen, minecraft);
        if (entry == null) {
            return false;
        }

        int containerId = screen instanceof CreativeModeInventoryScreen ? 0 : screen.getMenu().containerId;
        PacketDistributor.sendToServer(new FlexItemsPayload(containerId, List.of(entry)));
        FlexSelectionTray.playClick(1.2F);
        return true;
    }

    private static boolean queueHoveredSlot(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        FlexItemsPayload.SlotEntry entry = resolveHoveredSlotEntry(screen, minecraft);
        if (entry == null) {
            return false;
        }

        return FlexSelectionTray.toggleSlot(screen, entry);
    }

    private static FlexItemsPayload.SlotEntry resolveHoveredSlotEntry(
            AbstractContainerScreen<?> screen,
            Minecraft minecraft
    ) {
        if (minecraft.player == null) {
            return null;
        }

        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null || !connection.hasChannel(FlexItemsPayload.TYPE)) {
            return null;
        }

        Slot hoveredSlot = screen.getSlotUnderMouse();
        if (hoveredSlot == null || !hoveredSlot.hasItem()) {
            return null;
        }

        return buildSlotEntry(screen, hoveredSlot, minecraft);
    }

    private static FlexItemsPayload.SlotEntry buildSlotEntry(
            AbstractContainerScreen<?> screen,
            Slot hoveredSlot,
            Minecraft minecraft
    ) {
        if (screen instanceof CreativeModeInventoryScreen creativeScreen) {
            int inventorySlot = FlexSelectionTray.resolveCreativeInventorySlot(creativeScreen, hoveredSlot, minecraft);
            if (inventorySlot < 0) {
                return null;
            }
            return new FlexItemsPayload.SlotEntry(inventorySlot, true);
        }

        AbstractContainerMenu menu = screen.getMenu();
        int slotIndex = hoveredSlot.index;
        if (slotIndex < 0 || slotIndex >= menu.slots.size() || menu.slots.get(slotIndex) != hoveredSlot) {
            slotIndex = menu.slots.indexOf(hoveredSlot);
        }
        if (slotIndex < 0) {
            return null;
        }

        return new FlexItemsPayload.SlotEntry(slotIndex, false);
    }

    private static boolean isTypingInTextField(Screen screen) {
        if (screen.getFocused() instanceof EditBox editBox && editBox.canConsumeInput()) {
            return true;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox editBox && editBox.isVisible() && editBox.canConsumeInput()) {
                return true;
            }
        }
        return false;
    }
}
