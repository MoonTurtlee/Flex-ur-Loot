package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record FlexItemsPayload(int containerId, List<SlotEntry> slots) implements CustomPacketPayload {
    public static final int MAX_WIRE_SLOTS = 4096;

    public static final CustomPacketPayload.Type<FlexItemsPayload> TYPE =
            new CustomPacketPayload.Type<>(FlexUrLoot.id("flex_items"));

    public static final StreamCodec<ByteBuf, FlexItemsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FlexItemsPayload::containerId,
            SlotEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_WIRE_SLOTS)), FlexItemsPayload::slots,
            FlexItemsPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record SlotEntry(int slotIndex, boolean playerInventorySlot) {
        public static final StreamCodec<ByteBuf, SlotEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SlotEntry::slotIndex,
                ByteBufCodecs.BOOL, SlotEntry::playerInventorySlot,
                SlotEntry::new
        );
    }
}
