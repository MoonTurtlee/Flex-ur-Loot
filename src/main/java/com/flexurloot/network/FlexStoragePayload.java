package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Point-in-time inventory snapshot of a shared container item (backpack, shulker box, bundle,
 * packed storage, etc.), sent on demand when a client hovers the shared item in chat.
 */
public record FlexStoragePayload(
        UUID id,
        int totalSlots,
        List<SlotEntry> items
) implements CustomPacketPayload {
    public static final int MAX_SLOTS = 144;
    private static final String STORAGE_ID_TAG = "flexurloot_storage_id";

    public static final Type<FlexStoragePayload> TYPE = new Type<>(FlexUrLoot.id("flex_storage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlexStoragePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FlexStoragePayload::id,
            ByteBufCodecs.VAR_INT, FlexStoragePayload::totalSlots,
            SlotEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SLOTS)), FlexStoragePayload::items,
            FlexStoragePayload::new
    );

    public FlexStoragePayload {
        totalSlots = Math.max(1, Math.min(totalSlots, MAX_SLOTS));
        items = List.copyOf(items);
    }

    @Override
    public Type<FlexStoragePayload> type() {
        return TYPE;
    }

    public static void attachStorageId(ItemStack hoverStack, UUID id) {
        if (hoverStack == null || hoverStack.isEmpty() || id == null) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, hoverStack, tag -> tag.putString(STORAGE_ID_TAG, id.toString()));
    }

    public static @Nullable UUID getStorageId(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            return null;
        }
        CompoundTag tag = customData.copyTag();
        if (!tag.contains(STORAGE_ID_TAG, CompoundTag.TAG_STRING)) {
            return null;
        }
        try {
            return UUID.fromString(tag.getString(STORAGE_ID_TAG));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public record SlotEntry(int slot, ItemStack stack, int realCount) {
        public static final StreamCodec<RegistryFriendlyByteBuf, SlotEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SlotEntry::slot,
                ItemStack.STREAM_CODEC, SlotEntry::stack,
                ByteBufCodecs.VAR_INT, SlotEntry::realCount,
                SlotEntry::new
        );
    }
}
