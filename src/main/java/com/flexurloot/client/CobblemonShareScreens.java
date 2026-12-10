package com.flexurloot.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.gui.pc.PCGUI;
import com.cobblemon.mod.common.client.gui.pc.PartyStorageSlot;
import com.cobblemon.mod.common.client.gui.pc.StorageSlot;
import com.cobblemon.mod.common.client.gui.pc.StorageWidget;
import com.cobblemon.mod.common.client.gui.summary.Summary;
import com.cobblemon.mod.common.client.gui.summary.widgets.ModelWidget;
import com.cobblemon.mod.common.client.gui.summary.widgets.PartySlotWidget;
import com.cobblemon.mod.common.client.gui.summary.widgets.PartyWidget;
import com.cobblemon.mod.common.client.storage.ClientPC;
import com.cobblemon.mod.common.client.storage.ClientParty;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.flexurloot.FlexUrLoot;
import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.network.FlexPokemonPayload.Appearance;
import com.flexurloot.network.SharePokemonPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Accessed from the client only after checking the optional Cobblemon integration. */
public final class CobblemonShareScreens {
    private static final @Nullable Field SUMMARY_SLOT_POKEMON = findSummarySlotPokemon();

    private CobblemonShareScreens() {
    }

    public static boolean supports(Screen screen) {
        return screen instanceof Summary || screen instanceof PCGUI;
    }

    public static boolean handleInput(Screen screen, InputConstants.Key input, double mouseX, double mouseY) {
        boolean send = ModKeyMappings.FLEX_ITEM.isActiveAndMatches(input);
        boolean queue = ModKeyMappings.QUEUE_ITEM.isActiveAndMatches(input) && FlexUrLootServerConfig.isMultiItemFlexAllowed();
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if ((!send && !queue) || connection == null || !connection.hasChannel(SharePokemonPayload.TYPE)) {
            return false;
        }

        for (Target target : targets(screen)) {
            if (!target.widget().isMouseOver(mouseX, mouseY)) {
                continue;
            }
            Pokemon pokemon = target.pokemon();
            if (send) {
                PacketDistributor.sendToServer(new SharePokemonPayload(List.of(pokemon.getUuid())));
                FlexSelectionTray.playClick(1.2F);
            } else {
                Component name = Component.translatableWithFallback("chat.flexurloot.pokemon.title", "%1$s (Lv. %2$s)",
                        pokemon.getDisplayName(false), pokemon.getLevel());
                Appearance appearance = new Appearance(pokemon.getSpecies().getResourceIdentifier(), List.copyOf(pokemon.getAspects()), pokemon.getShiny());
                FlexSelectionTray.togglePokemon(screen, pokemon.getUuid(), name, appearance);
            }
            return true;
        }
        return false;
    }

    public static void renderHighlights(Screen screen, GuiGraphics graphics) {
        if (!FlexUrLootClientConfig.isHighlightSelectedSlots() || !FlexSelectionTray.hasPokemonSelection(screen)) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 230);
        try {
            for (Target target : targets(screen)) {
                if (FlexSelectionTray.isPokemonSelected(screen, target.pokemon().getUuid())) {
                    AbstractWidget widget = target.widget();
                    FlexSelectionTray.drawConfiguredSlotHighlight(graphics, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
                }
            }
        } finally {
            graphics.pose().popPose();
        }
    }

    public static String chatToken(UUID id) {
        ClientParty party = CobblemonClient.INSTANCE.getStorage().getParty();
        if (party != null) {
            int partyIndex = party.getPosition(id);
            if (partyIndex >= 0) {
                return "#pokemon:" + (partyIndex + 1);
            }
        }

        ClientPC pc = ownPc();
        Pokemon pokemon = pc == null ? null : pc.findByUUID(id);
        if (pokemon != null) {
            var position = pc.getPosition(pokemon);
            if (position != null) {
                return "#pokemon:pc:" + (position.getBox() + 1) + ":" + (position.getSlot() + 1);
            }
        }
        return "";
    }

    private static boolean isOwned(@Nullable Pokemon pokemon) {
        if (pokemon == null) {
            return false;
        }
        UUID id = pokemon.getUuid();
        ClientParty party = CobblemonClient.INSTANCE.getStorage().getParty();
        if (party != null && party.findByUUID(id) != null) {
            return true;
        }
        ClientPC pc = ownPc();
        return pc != null && pc.findByUUID(id) != null;
    }

    private static @Nullable ClientPC ownPc() {
        var player = Minecraft.getInstance().player;
        return player == null ? null : CobblemonClient.INSTANCE.getStorage().getPcStores().get(player.getUUID());
    }

    private static List<Target> targets(Screen screen) {
        List<Target> targets = new ArrayList<>();
        if (screen instanceof Summary summary) {
            if (summary.getSideScreen() instanceof PartyWidget party) {
                if (party.getDraggedSlot() != null) {
                    return targets;
                }
                for (GuiEventListener child : party.getChildren()) {
                    if (child instanceof PartySlotWidget slot && slot.visible) {
                        Pokemon pokemon = readSummarySlot(slot);
                        if (isOwned(pokemon)) {
                            targets.add(new Target(slot, pokemon));
                        }
                    }
                }
            }
            Pokemon selected = summary.getSelectedPokemon$common();
            if (isOwned(selected)) {
                for (GuiEventListener child : summary.children()) {
                    if (child instanceof ModelWidget portrait && portrait.visible) {
                        targets.add(new Target(portrait, selected));
                    }
                }
            }
        } else if (screen instanceof PCGUI pc && pc.getPc() == ownPc() && pc.getConfiguration().getSelectOverride() == null) {
            StorageWidget storage = pc.getStorage();
            if (!storage.getScreenLoaded() || storage.getGrabbedSlot() != null || storage.getDisplayConfirmRelease()) {
                return targets;
            }
            for (GuiEventListener child : storage.getChildren()) {
                if (child instanceof StorageSlot slot && slot.visible && slot.shouldRender()
                        && (!(slot instanceof PartyStorageSlot) || pc.getConfiguration().getShowParty())) {
                    Pokemon pokemon = slot.getPokemon();
                    if (pokemon != null) {
                        targets.add(new Target(slot, pokemon));
                    }
                }
            }
        }
        return targets;
    }

    private static @Nullable Field findSummarySlotPokemon() {
        try {
            // Cobblemon exposes the slot widget but has no public getter for its Pokémon.
            Field field = PartySlotWidget.class.getDeclaredField("pokemon");
            if (field.getType() == Pokemon.class && field.trySetAccessible()) {
                return field;
            }
        } catch (ReflectiveOperationException | SecurityException error) {
            FlexUrLoot.LOGGER.warn("Could not access Cobblemon's party slot Pokémon", error);
        }
        return null;
    }

    private static @Nullable Pokemon readSummarySlot(PartySlotWidget slot) {
        try {
            return SUMMARY_SLOT_POKEMON == null ? null : (Pokemon) SUMMARY_SLOT_POKEMON.get(slot);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private record Target(AbstractWidget widget, Pokemon pokemon) {
    }
}
