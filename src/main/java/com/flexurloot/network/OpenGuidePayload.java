package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenGuidePayload() implements CustomPacketPayload {
    public static final OpenGuidePayload INSTANCE = new OpenGuidePayload();

    public static final CustomPacketPayload.Type<OpenGuidePayload> TYPE =
            new CustomPacketPayload.Type<>(FlexUrLoot.id("open_guide"));

    public static final StreamCodec<ByteBuf, OpenGuidePayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
