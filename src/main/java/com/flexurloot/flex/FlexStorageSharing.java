package com.flexurloot.flex;

import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.network.FlexStoragePayload;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Extracts read-only point-in-time inventory snapshots from shared storage items (vanilla Shulker Boxes
 * and Bundles, Sophisticated Backpacks / Storage, Create packages/toolboxes, and any NeoForge IItemHandler
 * container item) and serves them on demand when players click the chat badge.
 */
public final class FlexStorageSharing {
    private static final int MAX_SERVER_SNAPSHOTS = 100;

    private static final Map<UUID, FlexStoragePayload> SNAPSHOTS = Collections.synchronizedMap(
            new LinkedHashMap<>(MAX_SERVER_SNAPSHOTS, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<UUID, FlexStoragePayload> eldest) {
                    return size() > MAX_SERVER_SNAPSHOTS;
                }
            }
    );

    // Optional soft-compat reflection for Sophisticated Storage packed chests/barrels/shulkers.
    private static final @Nullable Method SOPH_STORAGE_WRAPPER_METHOD;
    private static final @Nullable Method SOPH_STORAGE_HAS_CONTENTS_METHOD;
    private static final @Nullable Method SOPH_STORAGE_HANDLER_METHOD;

    static {
        Method wrapperMethod = null;
        Method hasContentsMethod = null;
        Method handlerMethod = null;
        if (ModList.get().isLoaded("sophisticatedstorage")) {
            try {
                Class<?> stackWrapperClass = Class.forName("net.p3pp3rf1y.sophisticatedstorage.item.StackStorageWrapper");
                try {
                    wrapperMethod = stackWrapperClass.getMethod("fromStackForPreview", HolderLookup.Provider.class, ItemStack.class);
                } catch (NoSuchMethodException ignored) {
                    wrapperMethod = stackWrapperClass.getMethod("fromStack", HolderLookup.Provider.class, ItemStack.class);
                }
                hasContentsMethod = stackWrapperClass.getMethod("hasContents");
                handlerMethod = stackWrapperClass.getMethod("getInventoryHandler");
            } catch (Throwable ignored) {
                wrapperMethod = null;
                hasContentsMethod = null;
                handlerMethod = null;
            }
        }
        SOPH_STORAGE_WRAPPER_METHOD = wrapperMethod;
        SOPH_STORAGE_HAS_CONTENTS_METHOD = hasContentsMethod;
        SOPH_STORAGE_HANDLER_METHOD = handlerMethod;
    }

    private FlexStorageSharing() {
    }

    public static void clear() {
        SNAPSHOTS.clear();
    }

    @Nullable
    public static FlexStoragePayload captureAndStore(ServerPlayer sender, ItemStack stack) {
        if (!FlexUrLootServerConfig.isStoragePreviewAllowed() || stack == null || stack.isEmpty()) {
            return null;
        }

        HolderLookup.Provider registries = sender.registryAccess();
        ExtractedStorage extracted = extractContents(stack, registries);
        if (extracted == null || extracted.items.isEmpty()) {
            return null;
        }

        ItemStack safeContainer = FlexUrLootFormatter.sanitizeForChatHover(stack, registries);
        if (safeContainer.isEmpty()) {
            return null;
        }

        UUID id = UUID.randomUUID();
        FlexStoragePayload payload = new FlexStoragePayload(
                id,
                sender.getDisplayName().copy(),
                safeContainer,
                extracted.totalSlots,
                extracted.items
        );
        SNAPSHOTS.put(id, payload);
        return payload;
    }

    public static void handleRequest(ServerPlayer requester, UUID id) {
        if (!FlexUrLootServerConfig.isStoragePreviewAllowed()) {
            return;
        }
        FlexStoragePayload snapshot = SNAPSHOTS.get(id);
        if (snapshot == null) {
            requester.sendSystemMessage(Component.translatableWithFallback(
                    "chat.flexurloot.storage.expired",
                    "This shared container snapshot is no longer available."
            ).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (requester.connection.hasChannel(FlexStoragePayload.TYPE)) {
            PacketDistributor.sendToPlayer(requester, snapshot);
        }
    }

    @Nullable
    private static ExtractedStorage extractContents(ItemStack stack, HolderLookup.Provider registries) {
        // 1. NeoForge IItemHandler capability (Sophisticated Backpacks, Create Toolboxes, modded backpacks/pouches)
        IItemHandler itemHandler = stack.getCapability(Capabilities.ItemHandler.ITEM);
        if (itemHandler != null && itemHandler.getSlots() > 0) {
            return extractFromHandler(itemHandler, registries);
        }

        // 2. Sophisticated Storage soft-compat (packed chests, barrels, and Sophisticated shulkers)
        IItemHandler sophHandler = trySophisticatedStorageHandler(stack, registries);
        if (sophHandler != null && sophHandler.getSlots() > 0) {
            return extractFromHandler(sophHandler, registries);
        }

        // 3. Vanilla DataComponents.CONTAINER (Shulker Boxes, Create Packages, packed vanilla containers)
        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if (container != null) {
            List<ItemStack> slotList = container.stream().toList();
            if (!slotList.isEmpty()) {
                int slotCount = Math.min(FlexStoragePayload.MAX_SLOTS, Math.max(27, slotList.size()));
                List<FlexStoragePayload.SlotEntry> entries = new ArrayList<>();
                for (int i = 0; i < Math.min(slotList.size(), FlexStoragePayload.MAX_SLOTS); i++) {
                    ItemStack inner = slotList.get(i);
                    if (!inner.isEmpty()) {
                        addSanitizedEntry(entries, i, inner, registries);
                    }
                }
                return entries.isEmpty() ? null : new ExtractedStorage(slotCount, entries);
            }
        }

        // 4. Vanilla DataComponents.BUNDLE_CONTENTS (Bundles)
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) {
            List<FlexStoragePayload.SlotEntry> entries = new ArrayList<>();
            int idx = 0;
            for (ItemStack inner : bundle.items()) {
                if (idx >= FlexStoragePayload.MAX_SLOTS) {
                    break;
                }
                if (!inner.isEmpty()) {
                    addSanitizedEntry(entries, idx++, inner, registries);
                }
            }
            if (!entries.isEmpty()) {
                int gridSlots = Math.min(FlexStoragePayload.MAX_SLOTS, Math.max(9, ((entries.size() + 8) / 9) * 9));
                return new ExtractedStorage(gridSlots, entries);
            }
        }

        return null;
    }

    @Nullable
    private static ExtractedStorage extractFromHandler(IItemHandler handler, HolderLookup.Provider registries) {
        int rawSlots = handler.getSlots();
        int totalSlots = Math.min(FlexStoragePayload.MAX_SLOTS, Math.max(1, rawSlots));
        List<FlexStoragePayload.SlotEntry> entries = new ArrayList<>();
        for (int i = 0; i < totalSlots; i++) {
            ItemStack inner = handler.getStackInSlot(i);
            if (!inner.isEmpty()) {
                addSanitizedEntry(entries, i, inner, registries);
            }
        }
        return entries.isEmpty() ? null : new ExtractedStorage(totalSlots, entries);
    }

    private static void addSanitizedEntry(
            List<FlexStoragePayload.SlotEntry> entries,
            int slot,
            ItemStack inner,
            HolderLookup.Provider registries
    ) {
        int realCount = Math.max(1, inner.getCount());
        ItemStack safe = FlexUrLootFormatter.sanitizeForChatHover(inner, registries);
        if (!safe.isEmpty()) {
            entries.add(new FlexStoragePayload.SlotEntry(slot, safe, realCount));
        }
    }

    @Nullable
    private static IItemHandler trySophisticatedStorageHandler(ItemStack stack, HolderLookup.Provider registries) {
        if (SOPH_STORAGE_WRAPPER_METHOD == null || SOPH_STORAGE_HANDLER_METHOD == null) {
            return null;
        }
        String className = stack.getItem().getClass().getName();
        boolean isSophStorageItem = className.startsWith("net.p3pp3rf1y.sophisticatedstorage.")
                || "sophisticatedstorage".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
        if (!isSophStorageItem) {
            return null;
        }
        try {
            Object wrapper = SOPH_STORAGE_WRAPPER_METHOD.invoke(null, registries, stack);
            if (wrapper == null) {
                return null;
            }
            if (SOPH_STORAGE_HAS_CONTENTS_METHOD != null
                    && !Boolean.TRUE.equals(SOPH_STORAGE_HAS_CONTENTS_METHOD.invoke(wrapper))) {
                return null;
            }
            Object handler = SOPH_STORAGE_HANDLER_METHOD.invoke(wrapper);
            return handler instanceof IItemHandler itemHandler ? itemHandler : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private record ExtractedStorage(int totalSlots, List<FlexStoragePayload.SlotEntry> items) {
    }
}
