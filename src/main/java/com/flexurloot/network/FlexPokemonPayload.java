package com.flexurloot.network;

import com.flexurloot.FlexUrLoot;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record FlexPokemonPayload(
        UUID id,
        Appearance appearance,
        Component name,
        List<Component> details,
        List<Stat> stats,
        List<Component> moves
) implements CustomPacketPayload {
    private static final String MARKER = "flexurloot:pokemon:";
    public static final Type<FlexPokemonPayload> TYPE = new Type<>(FlexUrLoot.id("flex_pokemon"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlexPokemonPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FlexPokemonPayload::id,
            Appearance.STREAM_CODEC, FlexPokemonPayload::appearance,
            ComponentSerialization.STREAM_CODEC, FlexPokemonPayload::name,
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(12)), FlexPokemonPayload::details,
            Stat.STREAM_CODEC.apply(ByteBufCodecs.list(6)), FlexPokemonPayload::stats,
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(4)), FlexPokemonPayload::moves,
            FlexPokemonPayload::new
    );

    public FlexPokemonPayload {
        details = List.copyOf(details);
        stats = List.copyOf(stats);
        moves = List.copyOf(moves);
    }

    @Override
    public Type<FlexPokemonPayload> type() {
        return TYPE;
    }

    public Component chatLink() {
        // The hover component carries the ID through normal chat processing without a click action on older clients.
        Component hover = Component.translatableWithFallback("chat.flexurloot.pokemon.hover", "Shared Pokémon")
                .withStyle(style -> style.withInsertion(MARKER + id));
        return Component.literal("[").append(name).append("]")
                .withStyle(appearance.shiny() ? ChatFormatting.GOLD : ChatFormatting.AQUA)
                .withStyle(style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover)));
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

    public record Appearance(ResourceLocation species, List<String> aspects, boolean shiny) {
        public static final int MAX_ASPECTS = 128;
        public static final int MAX_ASPECT_LENGTH = 128;
        private static final StreamCodec<RegistryFriendlyByteBuf, Appearance> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Appearance::species,
                ByteBufCodecs.stringUtf8(MAX_ASPECT_LENGTH).apply(ByteBufCodecs.list(MAX_ASPECTS)), Appearance::aspects,
                ByteBufCodecs.BOOL, Appearance::shiny,
                Appearance::new
        );

        public Appearance {
            aspects = List.copyOf(aspects);
        }
    }

    public record Stat(Component name, int base, int value, int iv, int ev) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Stat> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Stat::name,
                ByteBufCodecs.VAR_INT, Stat::base,
                ByteBufCodecs.VAR_INT, Stat::value,
                ByteBufCodecs.VAR_INT, Stat::iv,
                ByteBufCodecs.VAR_INT, Stat::ev,
                Stat::new
        );
    }
}
