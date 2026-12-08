package com.flexurloot;

import com.flexurloot.config.FlexUrLootConfig;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.event.FlexUrLootEvents;
import com.flexurloot.network.ModNetworking;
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

@Mod(FlexUrLoot.MOD_ID)
public class FlexUrLoot {
    public static final String MOD_ID = "flexurloot";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FlexUrLoot(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);
        modEventBus.addListener(ModNetworking::registerPayloads);

        NeoForge.EVENT_BUS.register(FlexUrLootEvents.class);

        modContainer.registerConfig(ModConfig.Type.COMMON, FlexUrLootConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, FlexUrLootServerConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == FlexUrLootServerConfig.SPEC) {
            FlexUrLootServerConfig.refreshCache();
        }
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == FlexUrLootServerConfig.SPEC) {
            FlexUrLootServerConfig.refreshCache();
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        if (FlexUrLootConfig.DEBUG_LOGGING.getAsBoolean()) {
            LOGGER.info("Flex ur Loot common setup initialized.");
        }
    }
}
