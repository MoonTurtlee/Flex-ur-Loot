package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record MentionAlertPayload(UUID senderId, Component senderName, String previewText) implements CustomPacketPayload {
    public static final int MAX_PREVIEW_LENGTH = 96;
    public static final Type<MentionAlertPayload> TYPE = new Type<>(FlexUrLoot.id("mention_alert"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MentionAlertPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            MentionAlertPayload::senderId,
            ComponentSerialization.STREAM_CODEC,
            MentionAlertPayload::senderName,
            ByteBufCodecs.stringUtf8(MAX_PREVIEW_LENGTH),
            MentionAlertPayload::previewText,
            MentionAlertPayload::new
    );

    public MentionAlertPayload {
        previewText = previewText == null ? "" : (previewText.length() > MAX_PREVIEW_LENGTH
                ? previewText.substring(0, MAX_PREVIEW_LENGTH)
                : previewText);
    }

    @Override
    public Type<MentionAlertPayload> type() {
        return TYPE;
    }
}
