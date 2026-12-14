package com.flexurloot.network;

import com.flexurloot.compat.CobblemonCompat;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.FlexPokemonSharing;
import com.flexurloot.flex.FlexStorageSharing;
import com.flexurloot.flex.FlexUrLootService;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
    private static final String PROTOCOL_VERSION = "10";
    private static volatile Consumer<FlexShowcasePayload> clientShowcaseHandler = payload -> {
    };
    private static volatile Runnable clientGuideHandler = () -> {
    };
    private static volatile Consumer<FlexPokemonPayload> clientPokemonHandler = payload -> {
    };
    private static volatile Consumer<MentionAlertPayload> clientMentionHandler = payload -> {
    };
    private static volatile Consumer<FlexStoragePayload> clientStorageHandler = payload -> {
    };

    private ModNetworking() {
    }

    public static void setClientShowcaseHandler(Consumer<FlexShowcasePayload> handler) {
        clientShowcaseHandler = handler != null ? handler : payload -> {
        };
    }

    public static void setClientGuideHandler(Runnable handler) {
        clientGuideHandler = handler != null ? handler : () -> {
        };
    }

    public static void setClientPokemonHandler(Consumer<FlexPokemonPayload> handler) {
        clientPokemonHandler = handler;
    }

    public static void setClientMentionHandler(Consumer<MentionAlertPayload> handler) {
        clientMentionHandler = handler != null ? handler : payload -> {
        };
    }

    public static void setClientStorageHandler(Consumer<FlexStoragePayload> handler) {
        clientStorageHandler = handler != null ? handler : payload -> {
        };
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION).optional();
        registrar.playToServer(
                FlexItemsPayload.TYPE,
                FlexItemsPayload.STREAM_CODEC,
                ModNetworking::handleFlexItems
        );
        registrar.playToClient(
                FlexShowcasePayload.TYPE,
                FlexShowcasePayload.STREAM_CODEC,
                ModNetworking::handleFlexShowcase
        );
        registrar.playToClient(
                OpenGuidePayload.TYPE,
                OpenGuidePayload.STREAM_CODEC,
                ModNetworking::handleOpenGuide
        );
        registrar.playToClient(
                MentionAlertPayload.TYPE,
                MentionAlertPayload.STREAM_CODEC,
                ModNetworking::handleMentionAlert
        );
        registrar.playToServer(
                RequestStoragePayload.TYPE,
                RequestStoragePayload.STREAM_CODEC,
                ModNetworking::handleRequestStorage
        );
        registrar.playToClient(
                FlexStoragePayload.TYPE,
                FlexStoragePayload.STREAM_CODEC,
                ModNetworking::handleFlexStorage
        );
        if (CobblemonCompat.isAvailable()) {
            registrar.playToServer(
                    SharePokemonPayload.TYPE,
                    SharePokemonPayload.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer player) {
                            FlexPokemonSharing.shareSelection(player, payload.pokemon());
                        }
                    })
            );
            registrar.playToClient(
                    FlexPokemonPayload.TYPE,
                    FlexPokemonPayload.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> clientPokemonHandler.accept(payload))
            );
        }
    }

    private static void handleFlexItems(FlexItemsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                FlexUrLootService.tryFlexFromSlots(
                        serverPlayer,
                        payload.containerId(),
                        payload.slots(),
                        FlexEffect.AUTO
                );
            }
        });
    }

    private static void handleFlexShowcase(FlexShowcasePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientShowcaseHandler.accept(payload));
    }

    private static void handleOpenGuide(OpenGuidePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientGuideHandler.run());
    }

    private static void handleMentionAlert(MentionAlertPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientMentionHandler.accept(payload));
    }

    private static void handleRequestStorage(RequestStoragePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                FlexStorageSharing.handleRequest(serverPlayer, payload.id());
            }
        });
    }

    private static void handleFlexStorage(FlexStoragePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientStorageHandler.accept(payload));
    }
}
