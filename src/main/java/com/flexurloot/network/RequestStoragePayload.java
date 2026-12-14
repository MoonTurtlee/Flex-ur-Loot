package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RequestStoragePayload(UUID id) implements CustomPacketPayload {
    public static final Type<RequestStoragePayload> TYPE = new Type<>(FlexUrLoot.id("request_storage"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestStoragePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            RequestStoragePayload::id,
            RequestStoragePayload::new
    );

    @Override
    public Type<RequestStoragePayload> type() {
        return TYPE;
    }
}
