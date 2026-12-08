package com.itemflex;

import com.itemflex.config.ItemFlexConfig;
import com.itemflex.config.ItemFlexServerConfig;
import com.itemflex.event.ItemFlexEvents;
import com.itemflex.network.ModNetworking;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(ItemFlex.MOD_ID)
public class ItemFlex {
    public static final String MOD_ID = "itemflex";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ItemFlex(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);
        modEventBus.addListener(ModNetworking::registerPayloads);

        NeoForge.EVENT_BUS.register(ItemFlexEvents.class);

        modContainer.registerConfig(ModConfig.Type.COMMON, ItemFlexConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, ItemFlexServerConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == ItemFlexServerConfig.SPEC) {
            ItemFlexServerConfig.refreshCache();
        }
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ItemFlexServerConfig.SPEC) {
            ItemFlexServerConfig.refreshCache();
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        if (ItemFlexConfig.DEBUG_LOGGING.getAsBoolean()) {
            LOGGER.info("ItemFlex common setup initialized.");
        }
    }
}
