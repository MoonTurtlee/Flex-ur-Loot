package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SharePokemonPayload(List<UUID> pokemon) implements CustomPacketPayload {
    public static final int MAX_SELECTION = FlexItemsPayload.MAX_WIRE_SLOTS;
    public static final Type<SharePokemonPayload> TYPE = new Type<>(FlexUrLoot.id("share_pokemon"));
    public static final StreamCodec<ByteBuf, SharePokemonPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SELECTION)), SharePokemonPayload::pokemon,
            SharePokemonPayload::new
    );

    public SharePokemonPayload {
        pokemon = List.copyOf(pokemon);
    }

    @Override
    public Type<SharePokemonPayload> type() {
        return TYPE;
    }
}
