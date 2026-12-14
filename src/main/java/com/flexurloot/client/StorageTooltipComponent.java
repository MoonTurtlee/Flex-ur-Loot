package com.flexurloot.client;

import com.flexurloot.network.FlexStoragePayload;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * Tooltip component carrying a shared storage snapshot to be rendered inline inside
 * Minecraft's native item hover tooltip.
 */
public record StorageTooltipComponent(FlexStoragePayload snapshot, int screenHeight) implements TooltipComponent {
}
