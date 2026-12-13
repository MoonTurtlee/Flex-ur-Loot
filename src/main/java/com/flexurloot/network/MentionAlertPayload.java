package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record MentionAlertPayload(Component senderName) implements CustomPacketPayload {
    public static final Type<MentionAlertPayload> TYPE = new Type<>(FlexUrLoot.id("mention_alert"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MentionAlertPayload> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC,
            MentionAlertPayload::senderName,
            MentionAlertPayload::new
    );

    @Override
    public Type<MentionAlertPayload> type() {
        return TYPE;
    }
}
