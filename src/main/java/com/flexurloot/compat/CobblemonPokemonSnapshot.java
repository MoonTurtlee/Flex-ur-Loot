package com.flexurloot.compat;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.api.storage.pc.PCPosition;
import com.cobblemon.mod.common.api.storage.pc.PCStore;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.flexurloot.network.FlexPokemonPayload;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.StreamSupport;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The server-side integration. Call only after checking Cobblemon availability. */
public final class CobblemonPokemonSnapshot {
    private static final List<Stats> STATS = List.of(
            Stats.HP, Stats.ATTACK, Stats.DEFENCE, Stats.SPECIAL_ATTACK, Stats.SPECIAL_DEFENCE, Stats.SPEED
    );

    private CobblemonPokemonSnapshot() {
    }

    public static @Nullable FlexPokemonPayload fromParty(ServerPlayer player, int slot) {
        return fromPokemon(Cobblemon.INSTANCE.getStorage().getParty(player).get(slot - 1));
    }

    public static @Nullable FlexPokemonPayload fromPc(ServerPlayer player, int box, int slot) {
        PCStore pc = Cobblemon.INSTANCE.getStorage().getPC(player);
        PCPosition position = new PCPosition(box - 1, slot - 1);
        return pc.isValidPosition(position) ? fromPokemon(pc.get(position)) : null;
    }

    public static List<FlexPokemonPayload> fromSelection(ServerPlayer player, List<UUID> selection, int limit) {
        if (selection.isEmpty()) {
            return List.of();
        }
        PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(player);
        PCStore pc = null;
        List<FlexPokemonPayload> snapshots = new ArrayList<>();
        for (UUID id : new LinkedHashSet<>(selection)) {
            Pokemon pokemon = party.get(id);
            if (pokemon == null) {
                if (pc == null) {
                    pc = Cobblemon.INSTANCE.getStorage().getPC(player);
                }
                pokemon = pc.get(id);
            }
            if (pokemon != null) {
                snapshots.add(fromPokemon(pokemon));
                if (limit > 0 && snapshots.size() >= limit) {
                    break;
                }
            }
        }
        return snapshots;
    }

    private static @Nullable FlexPokemonPayload fromPokemon(@Nullable Pokemon pokemon) {
        if (pokemon == null) {
            return null;
        }

        Component species = Component.translatableWithFallback(pokemon.getSpecies().getTranslationKey(), pokemon.getSpecies().getName());
        Component name = pokemon.getNickname() == null ? species : plainName(pokemon.getNickname().getString());
        Component title = Component.translatableWithFallback("chat.flexurloot.pokemon.title", "%1$s (Lv. %2$s)", name, pokemon.getLevel());
        Component types = ComponentUtils.formatList(
                StreamSupport.stream(pokemon.getTypes().spliterator(), false).map(ElementalType::getDisplayName).toList(),
                Component.literal(" / ")
        );
        Component nature = Component.translatable(pokemon.getNature().getDisplayName());
        if (pokemon.getMintedNature() != null && !pokemon.getNature().equals(pokemon.getMintedNature())) {
            nature = Component.translatable("chat.flexurloot.pokemon.minted", nature,
                    Component.translatable(pokemon.getMintedNature().getDisplayName()));
        }
        ItemStack heldItem = pokemon.heldItem();
        String trainer = pokemon.getOriginalTrainerName();
        List<Component> details = List.of(
                detail("species", Component.translatable("chat.flexurloot.pokemon.dex", species, pokemon.getSpecies().getNationalPokedexNumber())),
                detail("type", types),
                detail("gender", Component.translatable("cobblemon.gender." + pokemon.getGender().name().toLowerCase(Locale.ROOT))),
                detail("nature", nature),
                detail("ability", Component.translatable(pokemon.getAbility().getDisplayName())),
                detail("hp", Component.literal(pokemon.getCurrentHealth() + " / " + pokemon.getMaxHealth())),
                detail("held_item", heldItem.isEmpty() ? Component.translatable("chat.flexurloot.pokemon.none") : plainName(heldItem.getHoverName().getString())),
                detail("trainer", trainer == null || trainer.isBlank() ? Component.translatable("chat.flexurloot.pokemon.none") : plainName(trainer)),
                detail("xp", Component.literal(Integer.toString(pokemon.getExperience())))
        );
        List<FlexPokemonPayload.Stat> stats = STATS.stream().map(stat -> new FlexPokemonPayload.Stat(
                stat.getDisplayName(), pokemon.getForm().getBaseStats().getOrDefault(stat, 0),
                pokemon.getStat(stat), pokemon.getIvs().getEffectiveBattleIV(stat), pokemon.getEvs().getOrDefault(stat)
        )).toList();
        List<Component> moves = pokemon.getMoveSet().getMoves().stream().map(CobblemonPokemonSnapshot::formatMove).toList();
        FlexPokemonPayload.Appearance appearance = new FlexPokemonPayload.Appearance(
                pokemon.getSpecies().getResourceIdentifier(),
                pokemon.getAspects().stream()
                        .filter(aspect -> aspect.length() <= FlexPokemonPayload.Appearance.MAX_ASPECT_LENGTH)
                        .limit(FlexPokemonPayload.Appearance.MAX_ASPECTS).toList(),
                pokemon.getShiny()
        );
        return new FlexPokemonPayload(UUID.randomUUID(), appearance, title, details, stats, moves);
    }

    private static Component detail(String key, Component value) {
        return Component.translatable("chat.flexurloot.pokemon." + key).withStyle(ChatFormatting.GRAY)
                .append(Component.literal("  ")).append(value.copy().withStyle(ChatFormatting.WHITE));
    }

    private static Component formatMove(Move move) {
        return move.getDisplayName().copy().append(
                Component.translatable("chat.flexurloot.pokemon.pp", move.getCurrentPp(), move.getMaxPp())
                        .withStyle(ChatFormatting.GRAY)
        );
    }

    private static Component plainName(String name) {
        return Component.literal(StringUtil.truncateStringIfNecessary(StringUtil.filterText(name), 64, true));
    }
}
