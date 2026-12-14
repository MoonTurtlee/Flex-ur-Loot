package com.flexurloot.flex;

import com.flexurloot.FlexUrLoot;
import com.flexurloot.config.FlexUrLootConfig;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.network.FlexItemsPayload;
import com.flexurloot.network.FlexShowcasePayload;
import com.flexurloot.network.FlexStoragePayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FlexUrLootService {
    private static final Map<UUID, Long> LAST_FLEX_TIME_MS = new ConcurrentHashMap<>();

    private FlexUrLootService() {
    }

    public static boolean tryFlexFromSlots(
            ServerPlayer player,
            int containerId,
            List<FlexItemsPayload.SlotEntry> entries,
            FlexEffect requestedEffect
    ) {
        if (entries == null || entries.isEmpty()) {
            return false;
        }

        int maxItems = FlexUrLootServerConfig.isMultiItemFlexAllowed()
                ? FlexUrLootServerConfig.getMaxItemsPerMessage()
                : 1;

        List<ItemStack> resolved = new ArrayList<>();
        for (FlexItemsPayload.SlotEntry entry : entries) {
            if (maxItems > 0 && resolved.size() >= maxItems) {
                break;
            }
            ItemStack source = resolveSlotStack(player, containerId, entry.slotIndex(), entry.playerInventorySlot());
            if (!source.isEmpty()) {
                resolved.add(source.copy());
            }
        }

        return tryFlexStacks(player, resolved, requestedEffect);
    }

    public static boolean tryFlexHeldItem(ServerPlayer player, FlexEffect requestedEffect) {
        return tryFlexHeldItem(player, requestedEffect, -1);
    }

    public static boolean tryFlexHeldItem(ServerPlayer player, FlexEffect requestedEffect, int forcedVariant) {
        ItemStack held = getHeldItem(player);
        if (held.isEmpty()) {
            player.sendSystemMessage(
                    Component.translatableWithFallback(
                            "message.flexurloot.empty_hand",
                            "You must be holding an item to flex it."
                    ).withStyle(ChatFormatting.RED)
            );
            return false;
        }
        return tryFlexStacks(player, List.of(held.copy()), requestedEffect, forcedVariant);
    }

    public static boolean tryFlexStacks(ServerPlayer player, List<ItemStack> stacks, FlexEffect requestedEffect) {
        return tryFlexStacks(player, stacks, requestedEffect, -1);
    }

    public static boolean tryFlexStacks(ServerPlayer player, List<ItemStack> stacks, FlexEffect requestedEffect, int forcedVariant) {
        if (stacks == null || stacks.isEmpty()) {
            return false;
        }
        if (!consumeCooldown(player)) {
            return false;
        }

        FlexEffect effectiveEffect = FlexUrLootServerConfig.isFlexEffectsAllowed()
                ? (requestedEffect == null ? FlexEffect.NONE : requestedEffect)
                : FlexEffect.NONE;

        String senderName = player.getDisplayName().getString();
        Component iconsComponent = buildFlexMessage(player, stacks, effectiveEffect, senderName);
        String plainSummary = stacks.stream()
                .map(stack -> stack.getHoverName().getString())
                .collect(Collectors.joining(", "));
        if (!FlexUrLootFormatter.canEncodeChatComponent(iconsComponent, player.registryAccess())) {
            iconsComponent = Component.literal(plainSummary);
        }

        PlayerChatMessage chatMessage = PlayerChatMessage.system(plainSummary)
                .withUnsignedContent(iconsComponent);
        player.server.getPlayerList().broadcastChatMessage(
                chatMessage,
                player,
                ChatType.bind(ChatType.CHAT, player)
        );

        if (stacks.size() == 1) {
            ItemStack single = stacks.getFirst();
            FlexEffect resolved = effectiveEffect.resolveFor(single);
            broadcastShowcaseIfEligible(player, single, resolved, forcedVariant);
        }

        if (FlexUrLootConfig.DEBUG_LOGGING.getAsBoolean()) {
            FlexUrLoot.LOGGER.info(
                    "Player {} flexed {} item(s) [effect={}]: {}",
                    player.getGameProfile().getName(), stacks.size(), effectiveEffect.id(), plainSummary
            );
        }
        return true;
    }

    private static Component buildFlexMessage(
            ServerPlayer player,
            List<ItemStack> stacks,
            FlexEffect effectiveEffect,
            String senderName
    ) {
        if (stacks.size() == 1) {
            ItemStack single = stacks.getFirst();
            if (single.isEmpty()) {
                return Component.empty();
            }
            MutableComponent msg = FlexUrLootFormatter.formatItemStackWithName(
                    single, effectiveEffect, senderName, player.registryAccess()
            );
            FlexStoragePayload storage = FlexStorageSharing.captureAndStore(player, single);
            if (storage != null) {
                msg.append(storage.chatBadge());
            }
            return msg;
        }

        MutableComponent combined = Component.empty();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                combined.append(FlexUrLootFormatter.formatItemStack(
                        stack, effectiveEffect, senderName, player.registryAccess()
                ));
                FlexStoragePayload storage = FlexStorageSharing.captureAndStore(player, stack);
                if (storage != null) {
                    combined.append(storage.chatBadge());
                }
            }
        }
        return combined;
    }

    public static void broadcastShowcaseIfEligible(ServerPlayer sender, ItemStack stack, FlexEffect resolvedEffect) {
        broadcastShowcaseIfEligible(sender, stack, resolvedEffect, -1);
    }

    public static void broadcastShowcaseIfEligible(ServerPlayer sender, ItemStack stack, FlexEffect resolvedEffect, int forcedVariant) {
        if (stack.isEmpty() || resolvedEffect == null || !resolvedEffect.hasShowcase()) {
            return;
        }
        if (!FlexUrLootServerConfig.isFlexEffectsAllowed() || !FlexUrLootServerConfig.isFlexShowcaseAllowed()) {
            return;
        }

        double radius = FlexUrLootServerConfig.getShowcaseRadiusBlocks();
        double maxDistSqr = radius * radius;
        ItemStack snapshot = stack.copy();
        Component senderName = sender.getDisplayName();
        String effectId = resolvedEffect.id();
        int variant = forcedVariant >= 0
                ? Math.floorMod(forcedVariant, FlexShowcasePayload.VARIANT_COUNT)
                : ThreadLocalRandom.current().nextInt(FlexShowcasePayload.VARIANT_COUNT);

        for (ServerPlayer target : sender.serverLevel().players()) {
            if (target.distanceToSqr(sender) <= maxDistSqr && target.connection.hasChannel(FlexShowcasePayload.TYPE)) {
                boolean fromSelf = target.getUUID().equals(sender.getUUID());
                PacketDistributor.sendToPlayer(target, new FlexShowcasePayload(senderName, snapshot, effectId, variant, fromSelf));
            }
        }
    }

    public static ItemStack getHeldItem(ServerPlayer player) {
        ItemStack mainHand = player.getMainHandItem();
        if (!mainHand.isEmpty()) {
            return mainHand;
        }
        return player.getOffhandItem();
    }

    public static boolean consumeCooldown(ServerPlayer player) {
        int cooldownSeconds = FlexUrLootServerConfig.getCooldownSeconds();
        if (cooldownSeconds <= 0) {
            return true;
        }

        long nowMs = System.currentTimeMillis();
        long cooldownMs = cooldownSeconds * 1000L;
        UUID uuid = player.getUUID();
        Long lastMs = LAST_FLEX_TIME_MS.get(uuid);

        if (lastMs != null) {
            long elapsedMs = nowMs - lastMs;
            if (elapsedMs < cooldownMs) {
                long remainingSeconds = Math.max(1L, (long) Math.ceil((cooldownMs - elapsedMs) / 1000.0));
                player.sendSystemMessage(
                        Component.translatableWithFallback(
                                "message.flexurloot.cooldown",
                                "Please wait %s second(s) before sharing again.",
                                remainingSeconds
                        ).withStyle(ChatFormatting.YELLOW)
                );
                return false;
            }
        }

        LAST_FLEX_TIME_MS.put(uuid, nowMs);
        return true;
    }

    public static void clearCooldown(UUID playerId) {
        LAST_FLEX_TIME_MS.remove(playerId);
    }

    private static ItemStack resolveSlotStack(ServerPlayer player, int containerId, int slotIndex, boolean playerInventorySlot) {
        if (slotIndex < 0) {
            return ItemStack.EMPTY;
        }

        if (playerInventorySlot) {
            if (slotIndex >= player.getInventory().getContainerSize()) {
                return ItemStack.EMPTY;
            }
            return player.getInventory().getItem(slotIndex);
        }

        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null || menu.containerId != containerId || slotIndex >= menu.slots.size()) {
            return ItemStack.EMPTY;
        }
        return menu.getSlot(slotIndex).getItem();
    }
}
