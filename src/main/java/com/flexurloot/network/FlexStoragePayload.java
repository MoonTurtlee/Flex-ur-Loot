package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Read-only point-in-time snapshot of a shared container item's contents (backpack, shulker box,
 * bundle, etc.), sent on demand to clients that click the container preview badge in chat.
 */
public record FlexStoragePayload(
        UUID id,
        Component senderName,
        ItemStack containerStack,
        int totalSlots,
        List<SlotEntry> items
) implements CustomPacketPayload {
    public static final int MAX_SLOTS = 144;
    private static final String MARKER = "flexurloot:storage:";
    private static final int BADGE_COLOR_RGB = 0x5CE1E6;

    public static final Type<FlexStoragePayload> TYPE = new Type<>(FlexUrLoot.id("flex_storage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlexStoragePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FlexStoragePayload::id,
            ComponentSerialization.TRUSTED_STREAM_CODEC, FlexStoragePayload::senderName,
            ItemStack.STREAM_CODEC, FlexStoragePayload::containerStack,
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

    public Component chatBadge() {
        int stackCount = items.size();
        Component hover = Component.translatableWithFallback(
                        "chat.flexurloot.storage.hover",
                        "Click to inspect contents (%s stacks)",
                        stackCount
                )
                .withStyle(style -> style.withInsertion(MARKER + id));

        Component label = Component.translatableWithFallback(
                "chat.flexurloot.storage.badge",
                "[View · %s]",
                stackCount
        );

        return Component.literal(" ")
                .append(label.copy().withStyle(style -> style
                        .withColor(BADGE_COLOR_RGB)
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))
                ));
    }

    public static @Nullable UUID getLinkId(@Nullable Style style) {
        HoverEvent hover = style == null ? null : style.getHoverEvent();
        Component tooltip = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_TEXT);
        String insertion = tooltip == null ? null : tooltip.getStyle().getInsertion();
        if (insertion == null || insertion.length() != MARKER.length() + 36 || !insertion.startsWith(MARKER)) {
            return null;
        }
        try {
            return UUID.fromString(insertion.substring(MARKER.length()));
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
