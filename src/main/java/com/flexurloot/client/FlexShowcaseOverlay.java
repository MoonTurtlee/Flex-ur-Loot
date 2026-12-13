package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.network.FlexShowcasePayload;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Renders compact, photosensitivity-safe top-center HUD alert ribbons when prestigious items
 * are shared nearby (or replayed from chat). Each tier features its own distinct 90-degree
 * geometric line-assembly entrance from the upper edges and a recognizable resting frame,
 * while never dimming, shaking, vignetting, or flashing the full screen.
 */
public final class FlexShowcaseOverlay {
    private static final float BACKDROP_Z = 300.0F;
    private static final float ITEM_BASE_Z = 450.0F;
    private static final float FOREGROUND_Z = 650.0F;
    private static final float FALLBACK_HUD_Z_OFFSET = 4800.0F;

    @Nullable
    private static final MethodHandle GUI_LAYER_COUNT_HANDLE = resolveGuiLayerCountHandle();

    @Nullable
    private static ActiveShowcase active;
    private static float lastOccupiedBottomY;

    // Reusable scratch coordinate arrays for render-thread polyline construction (zero per-frame alloc)
    private static final float[] TRACE_X = new float[8];
    private static final float[] TRACE_Y = new float[8];

    private static @Nullable MethodHandle resolveGuiLayerCountHandle() {
        try {
            return MethodHandles.publicLookup().unreflect(Gui.class.getMethod("getLayerCount"));
        } catch (Throwable ignored) {
            return null;
        }
    }

    static float resolveHudOverlayZOffset(Gui gui) {
        if (GUI_LAYER_COUNT_HANDLE != null) {
            try {
                int layerCount = (int) GUI_LAYER_COUNT_HANDLE.invokeExact(gui);
                return Math.min(7600.0F, Math.max(FALLBACK_HUD_Z_OFFSET, layerCount * 200.0F + 400.0F));
            } catch (Throwable ignored) {
            }
        }
        return FALLBACK_HUD_Z_OFFSET;
    }

    private FlexShowcaseOverlay() {
    }

    public static void clear() {
        active = null;
        lastOccupiedBottomY = 0.0F;
    }

    public static float getOccupiedBottomY() {
        ActiveShowcase current = active;
        if (current == null) {
            return 0.0F;
        }
        if (Util.getMillis() - current.startMs >= current.durationMs) {
            return 0.0F;
        }
        return lastOccupiedBottomY;
    }

    public static void handlePayload(FlexShowcasePayload payload) {
        if (!FlexUrLootClientConfig.isChatShowFlexEffects()) {
            return;
        }
        FlexEffect effect = FlexEffect.fromId(payload.effectId());
        trigger(payload.senderName(), payload.stack(), effect, payload.variant());
    }

    public static boolean trigger(Component senderName, ItemStack stack, FlexEffect effect) {
        return trigger(senderName, stack, effect, ThreadLocalRandom.current().nextInt(FlexShowcaseVariants.COUNT));
    }

    private static boolean trigger(Component senderName, ItemStack stack, FlexEffect effect, int variantIndex) {
        if (!FlexUrLootClientConfig.isChatShowHudShowcase()
                || stack == null || stack.isEmpty() || effect == null || !effect.hasShowcase()) {
            return false;
        }
        long durationMs = switch (effect) {
            case EMERALD -> 2250L;
            case GOLDEN -> 2550L;
            case FLAME -> 2750L;
            case ELECTRIC -> 3000L;
            case COSMIC -> 3350L;
            default -> 2300L;
        };
        FlexShowcaseVariants.Spec spec = FlexShowcaseVariants.get(effect, variantIndex);
        ItemStack copy = stack.copy();
        Font font = Minecraft.getInstance().font;
        Component senderLine = Component.literal(spec.emblemLeft())
                .append(senderName.copy())
                .append(spec.emblemRight());
        MutableComponent itemName = buildStyledItemName(copy);
        int senderWidth = font.width(senderLine);
        int itemNameWidth = font.width(itemName);

        active = new ActiveShowcase(
                copy, effect, spec, Util.getMillis(), durationMs,
                senderLine, itemName, senderWidth, itemNameWidth
        );
        playShowcaseSound(effect, spec);
        return true;
    }

    public static void render(GuiGraphics guiGraphics) {
        ActiveShowcase current = active;
        if (current == null) {
            lastOccupiedBottomY = 0.0F;
            return;
        }

        long elapsedMs = Util.getMillis() - current.startMs;
        if (elapsedMs >= current.durationMs) {
            active = null;
            lastOccupiedBottomY = 0.0F;
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            active = null;
            lastOccupiedBottomY = 0.0F;
            return;
        }
        Font font = minecraft.font;
        int screenW = guiGraphics.guiWidth();

        float progress = elapsedMs / (float) current.durationMs;
        float t = elapsedMs / 1000.0F;
        float durationSec = current.durationMs / 1000.0F;

        float overlayZOffset = minecraft.screen == null
                ? resolveHudOverlayZOffset(minecraft.gui)
                : 1000.0F;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, overlayZOffset);
        try {
            renderTopHudRibbon(guiGraphics, font, current, screenW, t, durationSec, progress);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    // ==================== Unified Top-Center Ribbon with Tier-Specific Geometric Entry ====================

    private static void renderTopHudRibbon(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase current,
            int screenW,
            float t,
            float durationSec,
            float progress
    ) {
        FlexEffect effect = current.effect;
        FlexShowcaseVariants.Spec spec = current.spec;
        int v = spec.index();

        // Entrance timing: geometric traces launch first, then the ribbon unfolds as they converge
        float ribbonDelay = switch (effect) {
            case EMERALD -> 0.10F;
            case GOLDEN -> 0.14F;
            case FLAME -> 0.16F;
            case ELECTRIC -> 0.18F;
            case COSMIC -> 0.22F;
            default -> 0.12F;
        };
        float unfoldDur = 0.30F;
        float unfoldT = Mth.clamp((t - ribbonDelay) / unfoldDur, 0.0F, 1.0F);
        float unfold = easeOutCubic(unfoldT);

        float exitDuration = 0.42F;
        float exitStart = Math.max(0.75F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;
        float fadeOut = 1.0F - exitT * exitT;
        float traceFadeIn = Mth.clamp(t / 0.12F, 0.0F, 1.0F);
        float ribbonAlpha = unfold * fadeOut;
        float traceAlpha = traceFadeIn * fadeOut;

        float pillH = switch (effect) {
            case COSMIC -> 34.0F;
            case ELECTRIC -> 32.0F;
            case FLAME, GOLDEN -> 31.0F;
            default -> 30.0F;
        };
        float targetTop = (effect == FlexEffect.COSMIC || effect == FlexEffect.GOLDEN) ? 23.0F : 19.0F;
        float pillTop = targetTop - (1.0F - unfold) * 5.0F - exitT * exitT * 9.0F;
        float pillBottom = pillTop + pillH;
        float pillCenterY = pillTop + pillH * 0.5F;
        lastOccupiedBottomY = pillBottom + 4.0F;

        float cx = screenW * 0.5F;

        int maxTextW = Math.max(60, Math.round(screenW * 0.56F));
        int textW = Math.min(maxTextW, Math.max(current.senderWidth, current.itemNameWidth));
        float iconBox = effect == FlexEffect.COSMIC ? 32.0F : 30.0F;
        float contentW = iconBox + 8.0F + textW;
        float maxHalfW = Math.max(58.0F, screenW * 0.38F);
        float fullHalfW = Math.min(maxHalfW, Math.max(58.0F, contentW * 0.5F + 12.0F));
        float liveHalfW = fullHalfW * Mth.lerp(unfold, 0.25F, 1.0F);

        float contentLeft = cx - contentW * 0.5F;
        float iconCx = contentLeft + iconBox * 0.5F;
        float iconCy = pillCenterY;
        float textX = contentLeft + iconBox + 8.0F;

        // 1. Dark feathered pill backdrop (unfolds smoothly from center as traces arrive)
        if (ribbonAlpha > 0.02F) {
            SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) ->
                    SmoothVfxRenderer.addHorizontallyFeatheredBar(
                            b, pose, cx, pillTop, pillBottom, liveHalfW, 26.0F * unfold, BACKDROP_Z, spec.bgTintRgb(), (int) (182 * ribbonAlpha)
                    )
            );
        }

        // 2. Additive backdrop: tier-specific 90° geometric entry traces + resting architectural frame + icon glow
        float pulse = 0.5F + 0.5F * Mth.sin(t * 3.6F);
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            // Tier-unique symmetrical geometric paths assembling from upper edges into the ribbon
            emitTierGeometricFrame(b, pose, effect, spec, screenW, cx, pillTop, pillBottom, fullHalfW, liveHalfW, t, unfold, exitT, traceAlpha, ribbonAlpha, pulse);

            if (ribbonAlpha > 0.02F) {
                // Top & bottom accent rails
                float topRailRatio = effect == FlexEffect.COSMIC ? 0.96F : (effect == FlexEffect.ELECTRIC ? 0.92F : 0.84F);
                float botRailRatio = (effect == FlexEffect.COSMIC || effect == FlexEffect.ELECTRIC || effect == FlexEffect.FLAME)
                        ? 0.88F : 0.72F;
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillTop - 0.5F, pillTop + 1.0F, liveHalfW * topRailRatio, 22.0F * unfold,
                        BACKDROP_Z, spec.accentRgb(), (int) ((145 + 35 * pulse) * ribbonAlpha)
                );
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillBottom - 1.0F, pillBottom + 0.5F, liveHalfW * botRailRatio, 20.0F * unfold,
                        BACKDROP_Z, spec.secondaryRgb(), (int) ((120 + 28 * pulse) * ribbonAlpha)
                );

                // Soft localized radial glow behind the item icon
                float outerRx = effect == FlexEffect.COSMIC ? 28.0F : (effect == FlexEffect.ELECTRIC ? 26.0F : 24.0F);
                float outerRy = effect == FlexEffect.COSMIC ? 23.0F : 20.0F;
                SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, outerRx, outerRy, spec.outerRgb(), (int) ((90 + 24 * pulse) * ribbonAlpha), 24);
                SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, 15.5F, 14.5F, spec.midRgb(), (int) ((78 + 24 * pulse) * ribbonAlpha), 20);
                SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, 10.5F, 10.5F, spec.coreRgb(), (int) ((64 + 18 * pulse) * ribbonAlpha), 16);

                // Subtle slow rays strictly behind the icon for GOLDEN / COSMIC / selected EMERALD
                if (effect == FlexEffect.GOLDEN || effect == FlexEffect.COSMIC || (effect == FlexEffect.EMERALD && spec.rayCount() > 0 && v != 8)) {
                    int rays = effect == FlexEffect.COSMIC ? 8 : 6;
                    float rayLen = effect == FlexEffect.COSMIC ? 26.0F : 22.0F;
                    float speed = Mth.clamp(spec.raySpeed(), -0.50F, 0.50F);
                    float baseA = t * speed;
                    for (int i = 0; i < rays; i++) {
                        float angle = baseA + i * (Mth.TWO_PI / rays);
                        int rgb = (i % 2 == 0) ? spec.midRgb() : spec.secondaryRgb();
                        SmoothVfxRenderer.addFeatheredBeam(b, pose, iconCx, iconCy, BACKDROP_Z, angle, rayLen, 0.19F, rgb, (int) (66 * ribbonAlpha));
                    }
                }

                // Gentle expanding arrival ring around the icon once unfolded
                float ringTime = t - ribbonDelay;
                if (ringTime > 0.0F && ringTime < 0.72F) {
                    float rp = ringTime / 0.72F;
                    float radius = Mth.lerp(easeOutQuad(rp), 8.0F, effect == FlexEffect.COSMIC ? 26.0F : 22.0F);
                    SmoothVfxRenderer.addSmoothRing(b, pose, iconCx, iconCy, BACKDROP_Z, radius, 1.8F, 3.6F, spec.accentRgb(), (int) (110 * (1.0F - rp) * ribbonAlpha), 28);
                }

                // Smooth horizontal sheen across the ribbon after assembly completes
                float sheenStart = ribbonDelay + 0.22F;
                if (effect == FlexEffect.ELECTRIC || (effect == FlexEffect.EMERALD && v == 1)) {
                    if (t > sheenStart && t < sheenStart + 0.72F) {
                        float sp = (t - sheenStart) / 0.72F;
                        float dx = Mth.lerp(sp, 2.0F, fullHalfW + 10.0F);
                        int sa = (int) (105 * Mth.sin(sp * Mth.PI) * ribbonAlpha);
                        SmoothVfxRenderer.addGlowingSegment(b, pose, cx - dx, pillTop + 2.0F, cx - dx, pillBottom - 2.0F, BACKDROP_Z, 2.6F, spec.coreRgb(), sa);
                        SmoothVfxRenderer.addGlowingSegment(b, pose, cx + dx, pillTop + 2.0F, cx + dx, pillBottom - 2.0F, BACKDROP_Z, 2.6F, spec.coreRgb(), sa);
                    }
                } else if (t > sheenStart && t < sheenStart + 0.68F) {
                    float sp = (t - sheenStart) / 0.68F;
                    float sx = Mth.lerp(sp, cx - fullHalfW - 10.0F, cx + fullHalfW + 10.0F);
                    int sa = (int) (98 * Mth.sin(sp * Mth.PI) * ribbonAlpha);
                    SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 6.0F, pillTop + 1.0F, sx + 6.0F, pillBottom - 1.0F, BACKDROP_Z, 2.8F, spec.coreRgb(), sa);
                }
            }
        });

        // 3. Scaled 3D item icon
        float itemEnterT = Mth.clamp((t - ribbonDelay - 0.04F) / 0.28F, 0.0F, 1.0F);
        float itemExitScale = computeItemExitScale(exitT);
        float baseItemScale = effect == FlexEffect.COSMIC ? 1.68F : (effect == FlexEffect.ELECTRIC ? 1.60F : 1.55F);
        float itemScale = baseItemScale * easeOutBack(itemEnterT) * (1.0F + 0.025F * Mth.sin(t * 3.6F)) * itemExitScale;
        if (itemEnterT > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, iconCx, iconCy, itemScale);
        }

        // 4. Calm tier-specific foreground accents strictly around the ribbon
        if (ribbonAlpha > 0.02F) {
            SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) ->
                    emitTierForegroundAccents(b, pose, effect, spec, cx, iconCx, iconCy, pillTop, pillBottom, fullHalfW, t, ribbonAlpha, v)
            );
        }

        // 5. Crisp sender + item text
        float textEnter = Mth.clamp((t - ribbonDelay - 0.08F) / 0.22F, 0.0F, 1.0F);
        int textAlpha = Mth.clamp((int) (255 * textEnter * fadeOut), 0, 255);
        if (textAlpha > 12) {
            float senderY = pillTop + (pillH - 20.0F) * 0.5F;
            float itemY = senderY + 11.5F;
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z + 2.0F);
            guiGraphics.drawString(font, current.senderLine, Math.round(textX), Math.round(senderY), withAlpha(spec.accentRgb(), textAlpha), true);
            guiGraphics.drawString(font, current.itemName, Math.round(textX), Math.round(itemY), withAlpha(0xFFFFFF, textAlpha), true);
            guiGraphics.pose().popPose();
        }
    }

    /**
     * Distinct symmetrical 90-degree geometric entrance traces and persistent wing frames per tier.
     * Traces launch from the upper screen edges, route through crisp 90-degree bends into the top-center
     * ribbon, and retract their outer screen tails into a unique resting frame for each prestige tier.
     */
    private static void emitTierGeometricFrame(
            BufferBuilder b,
            Matrix4f pose,
            FlexEffect effect,
            FlexShowcaseVariants.Spec spec,
            int screenW,
            float cx,
            float pillTop,
            float pillBottom,
            float fullHalfW,
            float liveHalfW,
            float t,
            float unfold,
            float exitT,
            float traceAlpha,
            float ribbonAlpha,
            float pulse
    ) {
        if (traceAlpha <= 0.01F) {
            return;
        }
        float pillMidY = (pillTop + pillBottom) * 0.5F;

        switch (effect) {
            case EMERALD -> {
                // Single-bend 90° jewel trace from near upper-sides into the ribbon corners
                float head = easeOutCubic(Mth.clamp(t / 0.42F, 0.0F, 1.0F));
                float tail = easeInOutCubic(Mth.clamp((t - 0.24F) / 0.44F, 0.0F, 1.0F)) * 0.58F;
                float exitTail = Mth.lerp(exitT, tail, 0.96F);
                int a = (int) ((165 + 30 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float edgeX = cx + side * (fullHalfW + 8.0F);
                    float outerX = clampEdge(cx + side * (fullHalfW + 58.0F), screenW);
                    // Upper drop -> 90° inward into ribbon center-edge -> 90° up to corner -> rail stub
                    TRACE_X[0] = outerX;
                    TRACE_Y[0] = 4.0F;
                    TRACE_X[1] = outerX;
                    TRACE_Y[1] = pillMidY;
                    TRACE_X[2] = edgeX;
                    TRACE_Y[2] = pillMidY;
                    TRACE_X[3] = edgeX;
                    TRACE_Y[3] = pillTop;
                    TRACE_X[4] = cx + side * (fullHalfW * 0.65F);
                    TRACE_Y[4] = pillTop;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 5, exitTail, head,
                            BACKDROP_Z, 1.15F, spec.accentRgb(), spec.coreRgb(), a, true, true
                    );
                }
            }

            case GOLDEN -> {
                // Royal 2-step gilded filigree traces + golden crown apex diamond centered above ribbon
                float head1 = easeOutCubic(Mth.clamp(t / 0.48F, 0.0F, 1.0F));
                float tail1 = easeInOutCubic(Mth.clamp((t - 0.28F) / 0.48F, 0.0F, 1.0F)) * 0.50F;
                float exitTail1 = Mth.lerp(exitT, tail1, 0.96F);

                float head2 = easeOutCubic(Mth.clamp((t - 0.07F) / 0.45F, 0.0F, 1.0F));
                float tail2 = easeInOutCubic(Mth.clamp((t - 0.34F) / 0.46F, 0.0F, 1.0F)) * 0.55F;
                float exitTail2 = Mth.lerp(exitT, tail2, 0.96F);

                int aPrimary = (int) ((175 + 35 * pulse) * traceAlpha);
                int aSecondary = (int) ((150 + 30 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float farX = clampEdge(cx + side * Math.min(screenW * 0.36F, fullHalfW + 108.0F), screenW);
                    float stepX = clampEdge(cx + side * (fullHalfW + 26.0F), screenW);
                    float edgeX = cx + side * (fullHalfW + 8.0F);

                    // Primary lower stepped royal bracket: upper edge -> down -> inward -> down -> inward -> bottom rail
                    TRACE_X[0] = farX;
                    TRACE_Y[0] = 3.0F;
                    TRACE_X[1] = farX;
                    TRACE_Y[1] = pillTop - 5.0F;
                    TRACE_X[2] = stepX;
                    TRACE_Y[2] = pillTop - 5.0F;
                    TRACE_X[3] = stepX;
                    TRACE_Y[3] = pillBottom + 2.0F;
                    TRACE_X[4] = edgeX;
                    TRACE_Y[4] = pillBottom + 2.0F;
                    TRACE_X[5] = cx + side * (fullHalfW * 0.58F);
                    TRACE_Y[5] = pillBottom;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, exitTail1, head1,
                            BACKDROP_Z, 1.25F, spec.midRgb(), spec.coreRgb(), aPrimary, true, true
                    );

                    // Secondary upper crown rail converging into the top apex above center
                    float crownOuter = clampEdge(cx + side * (fullHalfW + 62.0F), screenW);
                    TRACE_X[0] = crownOuter;
                    TRACE_Y[0] = 6.0F;
                    TRACE_X[1] = cx + side * 26.0F;
                    TRACE_Y[1] = 6.0F;
                    TRACE_X[2] = cx + side * 26.0F;
                    TRACE_Y[2] = pillTop - 5.5F;
                    TRACE_X[3] = cx;
                    TRACE_Y[3] = pillTop - 5.5F;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 4, exitTail2, head2,
                            BACKDROP_Z, 1.05F, spec.accentRgb(), spec.coreRgb(), aSecondary, true, true
                    );
                }

                // Golden crown apex diamond once upper crown traces meet
                if (head2 > 0.85F && ribbonAlpha > 0.02F) {
                    float apexT = Mth.clamp((head2 - 0.85F) / 0.15F, 0.0F, 1.0F) * ribbonAlpha;
                    float apexY = pillTop - 5.5F;
                    SmoothVfxRenderer.addRadialGlow(b, pose, cx, apexY, BACKDROP_Z, 11.0F, 7.0F, spec.accentRgb(), (int) (135 * apexT), 16);
                    SmoothVfxRenderer.addSoftStar(b, pose, cx, apexY, BACKDROP_Z, 6.2F + 1.2F * pulse, spec.coreRgb(), (int) (220 * apexT));
                }
            }

            case FLAME -> {
                // Forged hearth conduits: wide outer lower conduit + upper molten rail + glowing corner ember nodes
                float head1 = easeOutCubic(Mth.clamp(t / 0.50F, 0.0F, 1.0F));
                float tail1 = easeInOutCubic(Mth.clamp((t - 0.30F) / 0.50F, 0.0F, 1.0F)) * 0.54F;
                float exitTail1 = Mth.lerp(exitT, tail1, 0.96F);

                float head2 = easeOutCubic(Mth.clamp((t - 0.08F) / 0.46F, 0.0F, 1.0F));
                float tail2 = easeInOutCubic(Mth.clamp((t - 0.34F) / 0.46F, 0.0F, 1.0F)) * 0.60F;
                float exitTail2 = Mth.lerp(exitT, tail2, 0.96F);

                int a1 = (int) ((180 + 35 * pulse) * traceAlpha);
                int a2 = (int) ((160 + 30 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float farX = clampEdge(cx + side * Math.min(screenW * 0.42F, fullHalfW + 135.0F), screenW);
                    float wingX = clampEdge(cx + side * (fullHalfW + 22.0F), screenW);
                    float cornerX = cx + side * (fullHalfW + 6.0F);

                    // Lower forge anvil conduit: edge -> inward -> 90° down below ribbon -> 90° inward -> 90° up to corner
                    TRACE_X[0] = farX;
                    TRACE_Y[0] = 6.0F;
                    TRACE_X[1] = wingX;
                    TRACE_Y[1] = 6.0F;
                    TRACE_X[2] = wingX;
                    TRACE_Y[2] = pillBottom + 5.0F;
                    TRACE_X[3] = cornerX;
                    TRACE_Y[3] = pillBottom + 5.0F;
                    TRACE_X[4] = cornerX;
                    TRACE_Y[4] = pillMidY;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 5, exitTail1, head1,
                            BACKDROP_Z, 1.35F, spec.midRgb(), spec.coreRgb(), a1, true, true
                    );

                    // Upper molten conduit: drops into upper rail
                    float upperStart = clampEdge(cx + side * Math.min(screenW * 0.34F, fullHalfW + 96.0F), screenW);
                    TRACE_X[0] = upperStart;
                    TRACE_Y[0] = 2.0F;
                    TRACE_X[1] = upperStart;
                    TRACE_Y[1] = pillTop - 4.0F;
                    TRACE_X[2] = cornerX;
                    TRACE_Y[2] = pillTop - 4.0F;
                    TRACE_X[3] = cornerX;
                    TRACE_Y[3] = pillTop;
                    TRACE_X[4] = cx + side * (fullHalfW * 0.45F);
                    TRACE_Y[4] = pillTop;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 5, exitTail2, head2,
                            BACKDROP_Z, 1.10F, spec.accentRgb(), spec.coreRgb(), a2, true, true
                    );

                    // Glowing hearth corner ember diamonds on both flanks
                    if (ribbonAlpha > 0.05F) {
                        SmoothVfxRenderer.addRadialGlow(b, pose, cornerX, pillMidY, BACKDROP_Z, 10.0F, 10.0F, spec.midRgb(), (int) (120 * ribbonAlpha), 14);
                        SmoothVfxRenderer.addSoftStar(b, pose, cornerX, pillMidY, BACKDROP_Z, 5.4F + 1.0F * pulse, spec.coreRgb(), (int) (205 * ribbonAlpha));
                    }
                }
            }

            case ELECTRIC -> {
                // 3 staggered 90° PCB circuit-board traces racing from the upper screen edges with glowing junction nodes
                float h0 = easeOutCubic(Mth.clamp(t / 0.52F, 0.0F, 1.0F));
                float t0 = easeInOutCubic(Mth.clamp((t - 0.34F) / 0.52F, 0.0F, 1.0F)) * 0.64F;
                float e0 = Mth.lerp(exitT, t0, 0.96F);

                float h1 = easeOutCubic(Mth.clamp((t - 0.06F) / 0.50F, 0.0F, 1.0F));
                float t1 = easeInOutCubic(Mth.clamp((t - 0.40F) / 0.50F, 0.0F, 1.0F)) * 0.66F;
                float e1 = Mth.lerp(exitT, t1, 0.96F);

                float h2 = easeOutCubic(Mth.clamp((t - 0.12F) / 0.48F, 0.0F, 1.0F));
                float t2 = easeInOutCubic(Mth.clamp((t - 0.46F) / 0.48F, 0.0F, 1.0F)) * 0.68F;
                float e2 = Mth.lerp(exitT, t2, 0.96F);

                int aMain = (int) ((185 + 35 * pulse) * traceAlpha);
                int aSub = (int) ((155 + 30 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float edgeStart = side < 0 ? 6.0F : (screenW - 6.0F);
                    float span = Math.max(24.0F, Math.abs((cx + side * (fullHalfW + 8.0F)) - edgeStart));
                    float socketX = cx + side * (fullHalfW + 6.0F);
                    float j1 = edgeStart - side * (span * 0.34F);
                    float j2 = edgeStart - side * (span * 0.68F);
                    float stubX = cx + side * (fullHalfW + 24.0F);

                    // Trace A (Upper PCB bus): horizontal -> 90° down -> 90° inward -> 90° down -> plugs into top rail
                    TRACE_X[0] = edgeStart;
                    TRACE_Y[0] = 5.0F;
                    TRACE_X[1] = j1;
                    TRACE_Y[1] = 5.0F;
                    TRACE_X[2] = j1;
                    TRACE_Y[2] = pillTop - 6.0F;
                    TRACE_X[3] = stubX;
                    TRACE_Y[3] = pillTop - 6.0F;
                    TRACE_X[4] = stubX;
                    TRACE_Y[4] = pillTop + 2.0F;
                    TRACE_X[5] = socketX;
                    TRACE_Y[5] = pillTop + 2.0F;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, e0, h0,
                            BACKDROP_Z, 1.25F, spec.midRgb(), spec.coreRgb(), aMain, true, true
                    );

                    // Trace B (Center signal bus): staggered jog -> plugs straight into ribbon centerline
                    TRACE_X[0] = edgeStart;
                    TRACE_Y[0] = 14.0F;
                    TRACE_X[1] = j2;
                    TRACE_Y[1] = 14.0F;
                    TRACE_X[2] = j2;
                    TRACE_Y[2] = pillMidY;
                    TRACE_X[3] = socketX;
                    TRACE_Y[3] = pillMidY;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 4, e1, h1,
                            BACKDROP_Z, 1.10F, spec.accentRgb(), 0xFFFFFF, aSub, true, true
                    );

                    // Trace C (Lower return bus): drops down -> 90° inward -> 90° up into bottom rail
                    float lowJog = edgeStart - side * (span * 0.52F);
                    TRACE_X[0] = edgeStart;
                    TRACE_Y[0] = 24.0F;
                    TRACE_X[1] = lowJog;
                    TRACE_Y[1] = 24.0F;
                    TRACE_X[2] = lowJog;
                    TRACE_Y[2] = pillBottom + 5.0F;
                    TRACE_X[3] = stubX;
                    TRACE_Y[3] = pillBottom + 5.0F;
                    TRACE_X[4] = stubX;
                    TRACE_Y[4] = pillBottom - 2.0F;
                    TRACE_X[5] = socketX;
                    TRACE_Y[5] = pillBottom - 2.0F;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, e2, h2,
                            BACKDROP_Z, 1.05F, spec.secondaryRgb(), spec.coreRgb(), aSub, true, true
                    );

                    // Circuit socket bar on both flanks once connected
                    if (ribbonAlpha > 0.05F) {
                        SmoothVfxRenderer.addGlowingSegment(b, pose, socketX, pillTop + 1.0F, socketX, pillBottom - 1.0F, BACKDROP_Z, 1.8F, spec.accentRgb(), (int) (185 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, socketX, pillMidY, BACKDROP_Z, 4.6F + 0.9F * pulse, 0xFFFFFF, (int) (200 * ribbonAlpha));
                    }
                }
            }

            case COSMIC -> {
                // Peak prestige: full-width dual-color 90° astral conduits from top screen corners + celestial apex star + stepped wing ornaments
                float hOuter = easeOutCubic(Mth.clamp(t / 0.60F, 0.0F, 1.0F));
                float tOuter = easeInOutCubic(Mth.clamp((t - 0.40F) / 0.56F, 0.0F, 1.0F)) * 0.56F;
                float eOuter = Mth.lerp(exitT, tOuter, 0.96F);

                float hInner = easeOutCubic(Mth.clamp((t - 0.08F) / 0.56F, 0.0F, 1.0F));
                float tInner = easeInOutCubic(Mth.clamp((t - 0.44F) / 0.54F, 0.0F, 1.0F)) * 0.58F;
                float eInner = Mth.lerp(exitT, tInner, 0.96F);

                int aOuter = (int) ((195 + 35 * pulse) * traceAlpha);
                int aInner = (int) ((180 + 35 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float cornerEdge = side < 0 ? 4.0F : (screenW - 4.0F);
                    float span = Math.max(30.0F, Math.abs((cx + side * (fullHalfW + 10.0F)) - cornerEdge));
                    float midA = cornerEdge - side * (span * 0.38F);
                    float wingOuter = cx + side * (fullHalfW + 30.0F);
                    float wingInner = cx + side * (fullHalfW + 10.0F);

                    // Outer Astral Conduit (violet/magenta): top corner -> inward -> 90° down -> 90° inward -> 90° down -> lower cosmic frame
                    TRACE_X[0] = cornerEdge;
                    TRACE_Y[0] = 4.0F;
                    TRACE_X[1] = midA;
                    TRACE_Y[1] = 4.0F;
                    TRACE_X[2] = midA;
                    TRACE_Y[2] = pillMidY + 2.0F;
                    TRACE_X[3] = wingOuter;
                    TRACE_Y[3] = pillMidY + 2.0F;
                    TRACE_X[4] = wingOuter;
                    TRACE_Y[4] = pillBottom + 5.0F;
                    TRACE_X[5] = wingInner;
                    TRACE_Y[5] = pillBottom + 5.0F;
                    TRACE_X[6] = cx + side * (fullHalfW * 0.55F);
                    TRACE_Y[6] = pillBottom;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 7, eOuter, hOuter,
                            BACKDROP_Z, 1.40F, spec.midRgb(), spec.coreRgb(), aOuter, true, true
                    );

                    // Inner Celestial Conduit (secondary cyan/gold): corner -> down -> inward -> 90° up -> converges at top apex star
                    float midB = cornerEdge - side * (span * 0.60F);
                    float apexY = pillTop - 7.0F;
                    TRACE_X[0] = cornerEdge;
                    TRACE_Y[0] = 16.0F;
                    TRACE_X[1] = midB;
                    TRACE_Y[1] = 16.0F;
                    TRACE_X[2] = midB;
                    TRACE_Y[2] = 6.0F;
                    TRACE_X[3] = wingOuter;
                    TRACE_Y[3] = 6.0F;
                    TRACE_X[4] = wingOuter;
                    TRACE_Y[4] = apexY;
                    TRACE_X[5] = cx;
                    TRACE_Y[5] = apexY;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, eInner, hInner,
                            BACKDROP_Z, 1.15F, spec.secondaryRgb(), 0xFFFFFF, aInner, true, true
                    );

                    // Persistent celestial wing ornament star tips once unfolded
                    if (ribbonAlpha > 0.05F) {
                        SmoothVfxRenderer.addGlowingSegment(b, pose, wingInner, pillTop, wingInner, pillBottom, BACKDROP_Z, 1.7F, spec.accentRgb(), (int) (175 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, wingOuter, pillMidY + 2.0F, BACKDROP_Z, 5.2F + 1.0F * pulse, spec.secondaryRgb(), (int) (200 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, wingInner, pillTop, BACKDROP_Z, 4.4F, spec.coreRgb(), (int) (195 * ribbonAlpha));
                    }
                }

                // Glowing Celestial Apex Star centered above the cosmic ribbon
                if (hInner > 0.82F && ribbonAlpha > 0.02F) {
                    float apexT = Mth.clamp((hInner - 0.82F) / 0.18F, 0.0F, 1.0F) * ribbonAlpha;
                    float apexY = pillTop - 7.0F;
                    SmoothVfxRenderer.addRadialGlow(b, pose, cx, apexY, BACKDROP_Z, 15.0F, 8.5F, spec.accentRgb(), (int) (145 * apexT), 18);
                    SmoothVfxRenderer.addSoftStar(b, pose, cx, apexY, BACKDROP_Z, 7.5F + 1.5F * pulse, 0xFFFFFF, (int) (235 * apexT));
                }
            }

            default -> {
            }
        }
    }

    private static void emitTierForegroundAccents(
            BufferBuilder b,
            Matrix4f pose,
            FlexEffect effect,
            FlexShowcaseVariants.Spec spec,
            float cx,
            float iconCx,
            float iconCy,
            float pillTop,
            float pillBottom,
            float fullHalfW,
            float t,
            float alpha,
            int v
    ) {
        switch (effect) {
            case FLAME -> {
                for (int i = 0; i < 8; i++) {
                    float life = (t * 0.62F + i * 0.125F) % 1.0F;
                    float px = cx + (((i - 3.5F) / 4.2F) * fullHalfW) + Mth.sin(t * 3.0F + i) * 3.0F;
                    float py = Mth.lerp(life, pillBottom - 1.0F, pillTop - 5.0F);
                    int rgb = life < 0.4F ? spec.coreRgb() : spec.midRgb();
                    SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 2.0F, 2.6F, rgb, (int) (150 * (1.0F - life) * alpha), 10);
                }
            }
            case GOLDEN -> {
                for (int i = 0; i < 6; i++) {
                    float angle = t * 1.30F + i * (Mth.TWO_PI / 6.0F);
                    float twinkle = 0.5F + 0.5F * Mth.sin(t * 3.6F + i * 1.4F);
                    float sx = iconCx + Mth.cos(angle) * 16.0F;
                    float sy = iconCy + Mth.sin(angle) * 12.0F;
                    int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.accentRgb();
                    SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.1F + 1.7F * twinkle, rgb, (int) ((95 + 100 * twinkle) * alpha));
                }
            }
            case ELECTRIC -> {
                for (int i = 0; i < 6; i++) {
                    float angle = -t * 1.60F + i * (Mth.TWO_PI / 6.0F);
                    float twinkle = 0.5F + 0.5F * Mth.sin(t * 4.0F + i * 1.7F);
                    float sx = iconCx + Mth.cos(angle) * 17.0F;
                    float sy = iconCy + Mth.sin(angle) * 12.5F;
                    int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.secondaryRgb();
                    SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.0F + 2.0F * twinkle, rgb, (int) ((100 + 105 * twinkle) * alpha));
                }
            }
            case COSMIC -> {
                // Miniature tilted dual-ring starlight orbit strictly around the icon
                float rx = 18.0F;
                float ry = 7.5F;
                for (int i = 0; i < 8; i++) {
                    float a1 = t * 1.55F + i * (Mth.TWO_PI / 8.0F);
                    float ox1 = Mth.cos(a1) * rx;
                    float oy1 = Mth.sin(a1) * ry;
                    float tx1 = ox1 * 0.90F - oy1 * 0.43F;
                    float ty1 = ox1 * 0.43F + oy1 * 0.90F;
                    int col1 = (i % 2 == 0) ? spec.accentRgb() : 0xFFFFFF;
                    SmoothVfxRenderer.addSoftStar(b, pose, iconCx + tx1, iconCy + ty1, FOREGROUND_Z, (i % 2 == 0) ? 3.8F : 2.6F, col1, (int) (195 * alpha));

                    float a2 = -t * 1.30F + i * (Mth.TWO_PI / 8.0F);
                    float ox2 = Mth.cos(a2) * rx;
                    float oy2 = Mth.sin(a2) * ry;
                    float tx2 = ox2 * 0.90F + oy2 * 0.43F;
                    float ty2 = -ox2 * 0.43F + oy2 * 0.90F;
                    int col2 = (i % 2 == 0) ? spec.secondaryRgb() : spec.sparkRgb();
                    SmoothVfxRenderer.addSoftStar(b, pose, iconCx + tx2, iconCy + ty2, FOREGROUND_Z, (i % 2 == 0) ? 3.4F : 2.3F, col2, (int) (185 * alpha));
                }
            }
            default -> {
                if (v == 1) {
                    for (int i = 0; i < 8; i++) {
                        float life = (t * 0.70F + i * 0.125F) % 1.0F;
                        float px = cx + (((i - 3.5F) / 4.2F) * fullHalfW) + Mth.sin(t * 3.4F + i) * 2.5F;
                        float py = Mth.lerp(life, pillBottom, pillTop - 5.0F);
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 2.0F, 2.6F, spec.sparkRgb(), (int) (140 * (1.0F - life) * alpha), 10);
                    }
                } else if (v == 6) {
                    for (int i = 0; i < 8; i++) {
                        float life = (t * 0.62F + i * 0.125F) % 1.0F;
                        float px = cx + (((i - 3.5F) / 4.5F) * fullHalfW);
                        float py = Mth.lerp(life, pillTop - 4.0F, pillBottom + 4.0F);
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 1.8F, 2.8F, spec.sparkRgb(), (int) (145 * Mth.sin(life * Mth.PI) * alpha), 10);
                    }
                } else {
                    for (int i = 0; i < 6; i++) {
                        float angle = t * (v == 8 ? -1.35F : 1.30F) + i * (Mth.TWO_PI / 6.0F);
                        float twinkle = 0.5F + 0.5F * Mth.sin(t * 3.8F + i * 1.7F);
                        float sx = iconCx + Mth.cos(angle) * 16.0F;
                        float sy = iconCy + Mth.sin(angle) * 12.0F;
                        int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.secondaryRgb();
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.0F + 1.8F * twinkle, rgb, (int) ((95 + 100 * twinkle) * alpha));
                    }
                }
            }
        }
    }

    private static float clampEdge(float x, int screenW) {
        return Mth.clamp(x, 4.0F, screenW - 4.0F);
    }

    /**
     * Renders the scaled showcase item with 100% uniform (s, -s, s) scaling so PoseStack keeps
     * unit-length normals (preventing darkened 3D/translucent blocks like Beacons & Glass).
     */
    private static void renderShowcaseItem(GuiGraphics guiGraphics, ItemStack stack, float cx, float cy, float itemScale) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel bakedModel = minecraft.getItemRenderer().getModel(stack, minecraft.level, minecraft.player, 0);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(cx, cy, ITEM_BASE_Z);
        float s = 16.0F * itemScale;
        guiGraphics.pose().scale(s, -s, s);

        boolean flatLight = !bakedModel.usesBlockLight();
        if (flatLight) {
            Lighting.setupForFlatItems();
        } else {
            Lighting.setupFor3DItems();
        }

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        minecraft.getItemRenderer().render(
                stack,
                ItemDisplayContext.GUI,
                false,
                guiGraphics.pose(),
                guiGraphics.bufferSource(),
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                bakedModel
        );
        guiGraphics.flush();
        if (flatLight) {
            Lighting.setupFor3DItems();
        }
        guiGraphics.pose().popPose();
    }

    private static MutableComponent buildStyledItemName(ItemStack stack) {
        MutableComponent itemName = stack.getHoverName().copy()
                .withStyle(stack.getRarity().getStyleModifier());
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            itemName.withStyle(ChatFormatting.ITALIC);
        }
        if (stack.getCount() > 1) {
            itemName.append(Component.literal(" x" + stack.getCount()).withStyle(ChatFormatting.GRAY));
        }
        return itemName;
    }

    private static float computeItemExitScale(float exitT) {
        if (exitT <= 0.0F) {
            return 1.0F;
        }
        float itemExitT = Mth.clamp(exitT / 0.65F, 0.0F, 1.0F);
        return 1.0F - itemExitT * itemExitT;
    }

    private static void playShowcaseSound(FlexEffect effect, FlexShowcaseVariants.Spec spec) {
        if (!FlexUrLootClientConfig.isPlaySoundFeedback()) {
            return;
        }
        var soundManager = Minecraft.getInstance().getSoundManager();
        float p = spec.pitchOffset();
        switch (effect) {
            case EMERALD -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F + p, 0.32F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.45F + p, 0.38F));
            }
            case GOLDEN -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.20F + p, 0.42F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.BEACON_POWER_SELECT, 1.35F + p, 0.36F));
            }
            case FLAME -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.FIRECHARGE_USE, 0.95F + p, 0.32F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.30F + p, 0.36F));
            }
            case ELECTRIC -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.45F + p, 0.35F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.60F + p, 0.45F));
            }
            case COSMIC -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.BEACON_ACTIVATE, 1.20F + p, 0.38F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.35F + p, 0.48F));
            }
            default -> {
            }
        }
    }

    private static float easeOutBack(float x) {
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float t = x - 1.0F;
        return 1.0F + c3 * t * t * t + c1 * t * t;
    }

    private static float easeOutCubic(float x) {
        float inv = 1.0F - x;
        return 1.0F - inv * inv * inv;
    }

    private static float easeInOutCubic(float x) {
        return x < 0.5F ? 4.0F * x * x * x : 1.0F - (float) Math.pow(-2.0F * x + 2.0F, 3.0) * 0.5F;
    }

    private static float easeOutQuad(float x) {
        return 1.0F - (1.0F - x) * (1.0F - x);
    }

    private static int withAlpha(int rgb, int alpha) {
        int clamped = Mth.clamp(alpha, 0, 255);
        return (clamped << 24) | (rgb & 0xFFFFFF);
    }

    private record ActiveShowcase(
            ItemStack stack,
            FlexEffect effect,
            FlexShowcaseVariants.Spec spec,
            long startMs,
            long durationMs,
            Component senderLine,
            MutableComponent itemName,
            int senderWidth,
            int itemNameWidth
    ) {
    }
}
