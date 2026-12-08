package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record FlexShowcasePayload(
        Component senderName,
        ItemStack stack,
        String effectId,
        int variant,
        boolean fromSelf
) implements CustomPacketPayload {
    public static final int VARIANT_COUNT = 10;

    public static final CustomPacketPayload.Type<FlexShowcasePayload> TYPE =
            new CustomPacketPayload.Type<>(FlexUrLoot.id("flex_showcase"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FlexShowcasePayload> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, FlexShowcasePayload::senderName,
            ItemStack.STREAM_CODEC, FlexShowcasePayload::stack,
            ByteBufCodecs.stringUtf8(32), FlexShowcasePayload::effectId,
            ByteBufCodecs.VAR_INT, FlexShowcasePayload::variant,
            ByteBufCodecs.BOOL, FlexShowcasePayload::fromSelf,
            FlexShowcasePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
