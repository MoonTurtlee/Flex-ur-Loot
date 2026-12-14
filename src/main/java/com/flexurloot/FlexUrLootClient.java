package com.flexurloot;

import com.flexurloot.client.ChatMentionClient;
import com.flexurloot.client.ChatStoragePreviews;
import com.flexurloot.client.ClientStorageTooltip;
import com.flexurloot.client.FlexShowcaseOverlay;
import com.flexurloot.client.FlexUrLootClientEvents;
import com.flexurloot.client.FlexUrLootGuideScreen;
import com.flexurloot.client.FlexUrLootVisualConfigScreen;
import com.flexurloot.client.ModKeyMappings;
import com.flexurloot.client.PokemonChatCards;
import com.flexurloot.client.StorageTooltipComponent;
import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.config.FlexUrLootConfig;
import com.flexurloot.network.ModNetworking;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = FlexUrLoot.MOD_ID, dist = Dist.CLIENT)
public class FlexUrLootClient {
    public FlexUrLootClient(IEventBus modEventBus, ModContainer container) {
        modEventBus.addListener(ModKeyMappings::register);
        modEventBus.addListener(this::onRegisterTooltipComponents);
        modEventBus.addListener(this::onClientSetup);
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);

        NeoForge.EVENT_BUS.register(FlexUrLootClientEvents.class);
        ModNetworking.setClientShowcaseHandler(FlexShowcaseOverlay::handlePayload);
        ModNetworking.setClientGuideHandler(FlexUrLootGuideScreen::openFromServer);
        ModNetworking.setClientPokemonHandler(PokemonChatCards::receive);
        ModNetworking.setClientMentionHandler(ChatMentionClient::handleAlert);
        ModNetworking.setClientStorageHandler(ChatStoragePreviews::receive);

        container.registerConfig(ModConfig.Type.CLIENT, FlexUrLootClientConfig.SPEC);
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> new FlexUrLootVisualConfigScreen(modContainer, parent)
        );
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == FlexUrLootClientConfig.SPEC) {
            FlexUrLootClientConfig.refreshCache();
        }
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == FlexUrLootClientConfig.SPEC) {
            FlexUrLootClientConfig.refreshCache();
        }
    }

    private void onRegisterTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(StorageTooltipComponent.class, ClientStorageTooltip::new);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        if (FlexUrLootConfig.DEBUG_LOGGING.getAsBoolean()) {
            FlexUrLoot.LOGGER.info("Flex ur Loot client setup initialized.");
        }
    }
}
