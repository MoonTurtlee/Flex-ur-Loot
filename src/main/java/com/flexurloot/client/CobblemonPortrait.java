package com.flexurloot.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.gui.PokemonGuiUtilsKt;
import com.cobblemon.mod.common.client.gui.ProfileTransformType;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.entity.PoseType;
import com.flexurloot.FlexUrLoot;
import com.flexurloot.network.FlexPokemonPayload.Appearance;
import com.mojang.blaze3d.platform.Lighting;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Quaternionf;

/** Client-side renderer for the optional Cobblemon integration. */
final class CobblemonPortrait {
    private final Appearance appearance;
    private final FloatingState state = new FloatingState();
    private boolean failed;

    CobblemonPortrait(Appearance appearance) {
        this.appearance = appearance;
        state.setCurrentAspects(Set.copyOf(appearance.aspects()));
    }

    boolean render(GuiGraphics graphics, int x, int y, int size, int alpha) {
        if (failed || PokemonSpecies.getByIdentifier(appearance.species()) == null) {
            return false;
        }

        Minecraft minecraft = Minecraft.getInstance();
        graphics.flush();
        graphics.pose().pushPose();
        try {
            // Cobblemon's summary frames a 66 px portrait with a 40 px scale and a -10 px vertical offset.
            float portraitScale = size / 66.0F;
            graphics.pose().translate(x + size * 0.5F, y - 10 * portraitScale, 100);
            state.updateAge(minecraft.gui.getGuiTicks());
            PokemonGuiUtilsKt.drawProfilePokemon(
                    appearance.species(), graphics.pose(), new Quaternionf().rotationXYZ((float) Math.toRadians(13), (float) Math.toRadians(-35), 0),
                    PoseType.PROFILE, state, minecraft.getTimer().getGameTimeDeltaPartialTick(false), 40 * portraitScale,
                    ProfileTransformType.SUMMARY, false, false, 1, 1, 1, alpha / 255.0F, 0, 0, 13
            );
            return true;
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            FlexUrLoot.LOGGER.warn("Could not draw the chat portrait for {}", appearance.species(), error);
            return false;
        } finally {
            graphics.pose().popPose();
            Lighting.setupFor3DItems();
        }
    }
}
