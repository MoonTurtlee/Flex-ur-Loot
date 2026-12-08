package com.flexurloot.network;

import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.FlexUrLootService;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
    private static final String PROTOCOL_VERSION = "7";
    private static volatile Consumer<FlexShowcasePayload> clientShowcaseHandler = payload -> {
    };
    private static volatile Runnable clientGuideHandler = () -> {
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
}
