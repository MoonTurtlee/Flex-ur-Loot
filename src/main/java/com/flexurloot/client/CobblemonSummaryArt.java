package com.flexurloot.client;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Regions of the summary textures supplied by the installed copy of Cobblemon. */
enum CobblemonSummaryArt {
    PORTRAIT("portrait_background", 66, 66),
    PORTRAIT_FRAME("summary_base", 331, 161, 0, 25, 77, 78),
    INFO_ICON("summary_tab_icon_info", 17, 17),
    STATS_ICON("summary_tab_icon_stats", 17, 17),
    MOVES_ICON("summary_tab_icon_moves", 17, 17),
    SHINY_ICON("icon_shiny", 16, 16);

    private final ResourceLocation texture;
    private final int textureWidth;
    private final int textureHeight;
    private final int u;
    private final int v;
    private final int regionWidth;
    private final int regionHeight;

    CobblemonSummaryArt(String name, int width, int height) {
        this(name, width, height, 0, 0, width, height);
    }

    CobblemonSummaryArt(String name, int textureWidth, int textureHeight, int u, int v, int regionWidth, int regionHeight) {
        this.texture = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/gui/summary/" + name + ".png");
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.u = u;
        this.v = v;
        this.regionWidth = regionWidth;
        this.regionHeight = regionHeight;
    }

    static Set<CobblemonSummaryArt> available() {
        var resources = Minecraft.getInstance().getResourceManager();
        Set<CobblemonSummaryArt> available = EnumSet.noneOf(CobblemonSummaryArt.class);
        for (CobblemonSummaryArt part : values()) {
            if (resources.getResource(part.texture).isPresent()) {
                available.add(part);
            }
        }
        return available;
    }

    void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.blit(texture, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight);
    }
}
