package com.flexurloot.client;

import com.flexurloot.compat.CobblemonCompat;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.FlexUrLootFormatter;
import com.flexurloot.network.FlexItemsPayload;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class FlexUrLootClientEvents {
    private static final boolean COBBLEMON_AVAILABLE = CobblemonCompat.isAvailable();

    private FlexUrLootClientEvents() {
    }

    /**
     * Runs BEFORE EMI's MouseMixin (which cancels clicks inside MouseHandler.onPress before
     * ScreenEvent.MouseButtonPressed.Pre ever fires). Intercepts clicks on Flex ur Loot's tray
     * and ALT + Left Click on EMI/JEI sidebar & recipe items cleanly.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Screen screen = minecraft.screen;
        if (screen == null || minecraft.getOverlay() != null || minecraft.level == null || screen instanceof ChatScreen) {
            return;
        }

        double mouseX = minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth()
                / Math.max(1, minecraft.getWindow().getScreenWidth());
        double mouseY = minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight()
                / Math.max(1, minecraft.getWindow().getScreenHeight());

        if (screen instanceof AbstractContainerScreen<?> containerScreen) {
            if (FlexSelectionTray.handleMouseClick(containerScreen, mouseX, mouseY, event.getButton())) {
                event.setCanceled(true);
                return;
            }
            // If hovering a real container/inventory slot, let onScreenMousePressed handle normal flex/queue
            if (containerScreen.getSlotUnderMouse() != null) {
                return;
            }
        }

        InputConstants.Key pressedButton = InputConstants.Type.MOUSE.getOrCreate(event.getButton());
        if (isPokemonScreen(screen) && (FlexSelectionTray.handleMouseClick(screen, mouseX, mouseY, event.getButton())
                || CobblemonShareScreens.handleInput(screen, pressedButton, mouseX, mouseY))) {
            event.setCanceled(true);
            return;
        }
        if (ModKeyMappings.FLEX_ITEM.isActiveAndMatches(pressedButton)
                && tryInsertRecipeViewerItemToChat(mouseX, mouseY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof ChatScreen chatScreen) {
            if (ChatItemAutocomplete.handleMouseClick(chatScreen, event.getMouseX(), event.getMouseY(), event.getButton())
                    || ChatMentionAutocomplete.handleMouseClick(chatScreen, event.getMouseX(), event.getMouseY(), event.getButton())) {
                event.setCanceled(true);
                return;
            }
            if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT && !Screen.hasShiftDown()) {
                if (PokemonChatCards.handleClick(event.getMouseX(), event.getMouseY())
                        || handleChatItemClick(event.getMouseX(), event.getMouseY())) {
                    event.setCanceled(true);
                    return;
                }
            }
            return;
        }

        if (event.getScreen() instanceof AbstractContainerScreen<?> containerScreen) {
            if (FlexSelectionTray.handleMouseClick(containerScreen, event.getMouseX(), event.getMouseY(), event.getButton())) {
                event.setCanceled(true);
                return;
            }

            InputConstants.Key pressedButton = InputConstants.Type.MOUSE.getOrCreate(event.getButton());
            if (handleFlexInput(containerScreen, pressedButton)) {
                event.setCanceled(true);
                return;
            }
        }

        // Soft-compat: ALT + Left Click over EMI / JEI ingredient sidebar or recipe screen inserts '#item' into chat
        InputConstants.Key pressedButton = InputConstants.Type.MOUSE.getOrCreate(event.getButton());
        if (ModKeyMappings.FLEX_ITEM.isActiveAndMatches(pressedButton)
                && tryInsertRecipeViewerItemToChat(event.getMouseX(), event.getMouseY())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (event.getScreen() instanceof ChatScreen chatScreen) {
            if (ChatItemAutocomplete.handleKeyPressed(chatScreen, event.getKeyCode())
                    || ChatMentionAutocomplete.handleKeyPressed(chatScreen, event.getKeyCode())) {
                event.setCanceled(true);
            }
            return;
        }

        Screen screen = event.getScreen();
        boolean pokemonScreen = isPokemonScreen(screen);
        if (screen instanceof AbstractContainerScreen<?> || pokemonScreen) {
            if (isTypingInTextField(screen)) {
                return;
            }

            if (!FlexSelectionTray.isEmpty()
                    && (event.getKeyCode() == GLFW.GLFW_KEY_ENTER || event.getKeyCode() == GLFW.GLFW_KEY_KP_ENTER)) {
                if (FlexSelectionTray.sendQueued(screen)) {
                    event.setCanceled(true);
                    return;
                }
            }

            InputConstants.Key pressedKey = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
            if (screen instanceof AbstractContainerScreen<?> containerScreen && handleFlexInput(containerScreen, pressedKey)) {
                event.setCanceled(true);
                return;
            }
            if (pokemonScreen) {
                Minecraft minecraft = Minecraft.getInstance();
                double mouseX = minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth()
                        / Math.max(1, minecraft.getWindow().getScreenWidth());
                double mouseY = minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight()
                        / Math.max(1, minecraft.getWindow().getScreenHeight());
                if (CobblemonShareScreens.handleInput(screen, pressedKey, mouseX, mouseY)) {
                    event.setCanceled(true);
                    return;
                }
            }
        }

        // Support keyboard-rebound FLEX_ITEM keybind over EMI / JEI recipe screens too
        if (!isTypingInTextField(event.getScreen())) {
            InputConstants.Key pressedKey = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
            if (ModKeyMappings.FLEX_ITEM.isActiveAndMatches(pressedKey)) {
                Minecraft mc = Minecraft.getInstance();
                double mx = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth());
                double my = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight());
                if (tryInsertRecipeViewerItemToChat(mx, my)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        ChatStoragePreviews.onGatherTooltipComponents(event);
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
            MentionAlertOverlay.render(event.getGuiGraphics());
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof AbstractContainerScreen<?> containerScreen) {
            FlexSelectionTray.renderTray(containerScreen, event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
        } else if (screen instanceof ChatScreen chatScreen) {
            ChatItemAutocomplete.render(chatScreen, event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
            ChatMentionAutocomplete.render(chatScreen, event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
        } else if (isPokemonScreen(screen) && FlexSelectionTray.hasPokemonSelection(screen)) {
            var graphics = event.getGuiGraphics();
            graphics.pose().pushPose();
            try {
                // Cobblemon's summary uses depth 1000 for the party widget.
                graphics.pose().translate(0, 0, 1000);
                CobblemonShareScreens.renderHighlights(screen, graphics);
                FlexSelectionTray.renderPokemonTray(screen, graphics, event.getMouseX(), event.getMouseY());
            } finally {
                graphics.pose().popPose();
            }
        }
        // Only render top HUD alerts over in-world gameplay screens (never Pause/Game Menu, Options, or Title Screen)
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && (screen instanceof AbstractContainerScreen<?> || screen instanceof ChatScreen)) {
            FlexShowcaseOverlay.render(event.getGuiGraphics());
            MentionAlertOverlay.render(event.getGuiGraphics());
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> || isPokemonScreen(event.getScreen())) {
            FlexSelectionTray.clear();
        } else if (event.getScreen() instanceof ChatScreen) {
            ChatItemAutocomplete.reset();
            ChatMentionAutocomplete.reset();
        }
    }

    private static boolean isPokemonScreen(Screen screen) {
        return COBBLEMON_AVAILABLE && CobblemonShareScreens.supports(screen);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientChatReceived(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.Player || event instanceof ClientChatReceivedEvent.System) {
            return;
        }
        if (event.isSystem() && event.getBoundChatType() != null) {
            ChatHeadsCompat.tryAttachSenderHead(event.getMessage(), event.getBoundChatType());
        }
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FlexSelectionTray.clear();
        FlexShowcaseOverlay.clear();
        MentionAlertOverlay.clear();
        ChatItemRenderer.clearCache();
        ChatItemAutocomplete.clearIndex();
        ChatMentionAutocomplete.reset();
        ChatStoragePreviews.clear();
        PokemonChatCards.clear();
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
        FlexEffect effect = FlexUrLootFormatter.getIconEffect(style);
        if (effect == null) {
            // Also allow clicking the item name next to a solo flexed icon
            if (insertion == null || insertion.isBlank()) {
                return false;
            }
            effect = FlexEffect.AUTO.resolveFor(stack);
        }
        Component senderName = (insertion != null && !insertion.isBlank())
                ? Component.literal(insertion)
                : Component.literal("Flex ur Loot");

        if (FlexShowcaseOverlay.trigger(senderName, stack, effect)) {
            minecraft.setScreen(null);
            return true;
        }
        return false;
    }

    private static boolean tryInsertRecipeViewerItemToChat(double mouseX, double mouseY) {
        if (!FlexUrLootServerConfig.isChatPlaceholderEnabled()) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        ItemStack hovered = RecipeViewerCompat.getHoveredRecipeItem(mouseX, mouseY);
        if (hovered.isEmpty()) {
            return false;
        }
        String token = RecipeViewerCompat.toReferenceToken(hovered);
        if (token.isEmpty()) {
            return false;
        }
        FlexSelectionTray.playClick(1.25F);
        minecraft.setScreen(new ChatScreen(token + " "));
        return true;
    }

    private static boolean handleFlexInput(AbstractContainerScreen<?> screen, InputConstants.Key input) {
        if (ModKeyMappings.FLEX_ITEM.isActiveAndMatches(input)) {
            return sendSingleHoveredSlot(screen);
        }
        if (ModKeyMappings.QUEUE_ITEM.isActiveAndMatches(input) && FlexUrLootServerConfig.isMultiItemFlexAllowed()) {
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
