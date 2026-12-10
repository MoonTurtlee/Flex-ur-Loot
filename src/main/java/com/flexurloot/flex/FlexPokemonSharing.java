package com.flexurloot.flex;

import com.flexurloot.compat.CobblemonPokemonSnapshot;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.network.FlexPokemonPayload;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FlexPokemonSharing {
    public static final int PARTY_SIZE = 6;

    private FlexPokemonSharing() {
    }

    public static int sharePartySlot(ServerPlayer sender, int slot) {
        FlexPokemonPayload snapshot = CobblemonPokemonSnapshot.fromParty(sender, slot);
        if (snapshot == null) {
            sender.sendSystemMessage(Component.translatable("chat.flexurloot.pokemon.empty_slot", slot));
            return 0;
        }
        return broadcast(sender, List.of(snapshot)) ? 1 : 0;
    }

    public static boolean shareSelection(ServerPlayer sender, List<UUID> selection) {
        int limit = FlexUrLootServerConfig.isMultiItemFlexAllowed() ? FlexUrLootServerConfig.getMaxItemsPerMessage() : 1;
        List<FlexPokemonPayload> snapshots = CobblemonPokemonSnapshot.fromSelection(sender, selection, limit);
        if (snapshots.isEmpty()) {
            if (!selection.isEmpty()) {
                sender.sendSystemMessage(Component.translatable("chat.flexurloot.pokemon.selection_unavailable"));
            }
            return false;
        }
        return broadcast(sender, snapshots);
    }

    private static boolean broadcast(ServerPlayer sender, List<FlexPokemonPayload> snapshots) {
        if (!FlexUrLootService.consumeCooldown(sender)) {
            return false;
        }
        MutableComponent links = Component.empty();
        for (FlexPokemonPayload snapshot : snapshots) {
            if (!links.getSiblings().isEmpty()) {
                links.append(" ");
            }
            links.append(snapshot.chatLink());
            sendSnapshot(sender, snapshot);
        }
        String summary = snapshots.stream().map(snapshot -> snapshot.name().getString()).collect(Collectors.joining(", "));
        sender.server.getPlayerList().broadcastChatMessage(
                PlayerChatMessage.system(summary).withUnsignedContent(links),
                sender,
                ChatType.bind(ChatType.CHAT, sender)
        );
        return true;
    }

    public static void sendSnapshot(ServerPlayer sender, FlexPokemonPayload snapshot) {
        for (ServerPlayer recipient : sender.server.getPlayerList().getPlayers()) {
            if (recipient.connection.hasChannel(FlexPokemonPayload.TYPE)) {
                PacketDistributor.sendToPlayer(recipient, snapshot);
            }
        }
    }
}
