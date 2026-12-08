package com.itemflex;

import com.itemflex.client.FlexShowcaseOverlay;
import com.itemflex.client.ItemFlexClientEvents;
import com.itemflex.client.ItemFlexGuideScreen;
import com.itemflex.client.ItemFlexVisualConfigScreen;
import com.itemflex.client.ModKeyMappings;
import com.itemflex.config.ItemFlexClientConfig;
import com.itemflex.config.ItemFlexConfig;
import com.itemflex.network.ModNetworking;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = ItemFlex.MOD_ID, dist = Dist.CLIENT)
public class ItemFlexClient {
    public ItemFlexClient(IEventBus modEventBus, ModContainer container) {
        modEventBus.addListener(ModKeyMappings::register);
        modEventBus.addListener(this::onClientSetup);
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);

        NeoForge.EVENT_BUS.register(ItemFlexClientEvents.class);
        ModNetworking.setClientShowcaseHandler(FlexShowcaseOverlay::handlePayload);
        ModNetworking.setClientGuideHandler(ItemFlexGuideScreen::openFromServer);

        container.registerConfig(ModConfig.Type.CLIENT, ItemFlexClientConfig.SPEC);
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> new ItemFlexVisualConfigScreen(modContainer, parent)
        );
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == ItemFlexClientConfig.SPEC) {
            ItemFlexClientConfig.refreshCache();
        }
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ItemFlexClientConfig.SPEC) {
            ItemFlexClientConfig.refreshCache();
        }
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        if (ItemFlexConfig.DEBUG_LOGGING.getAsBoolean()) {
            ItemFlex.LOGGER.info("ItemFlex client setup initialized.");
        }
    }
}
