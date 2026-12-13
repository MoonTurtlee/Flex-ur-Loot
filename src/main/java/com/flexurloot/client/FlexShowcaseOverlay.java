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
 * Renders photosensitivity-safe top-center HUD alert ribbons when prestigious items are shared
 * nearby (or replayed from chat). Higher prestige tiers build through progressively longer,
 * multi-stage 90-degree geometric entrances from the upper screen edges into distinct resting
 * architectural frames — delivering unmistakable aura without full-screen dimming, shake, or strobe.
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
            case EMERALD -> 2200L;
            case GOLDEN -> 2900L;
            case FLAME -> 3400L;
            case ELECTRIC -> 3950L;
            case COSMIC -> 4800L;
            default -> 2300L;
        };
        FlexShowcaseVariants.Spec spec = FlexShowcaseVariants.get(effect, variantIndex);
        ItemStack copy = stack.copy();
        Font font = Minecraft.getInstance().font;
        Component senderLine = Component.literal(spec.emblemLeft())
                .append(senderName.copy())
                .append(spec.emblemRight());
        MutableComponent itemName = buildStyledItemName(copy);
        float nameScale = switch (effect) {
            case ELECTRIC -> 1.04F;
            case COSMIC -> 1.10F;
            default -> 1.0F;
        };
        int senderWidth = font.width(senderLine);
        int itemNameWidth = font.width(itemName);

        active = new ActiveShowcase(
                copy, effect, spec, Util.getMillis(), durationMs,
                senderLine, itemName, senderWidth, itemNameWidth, nameScale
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

    // ==================== Unified Top-Center Ribbon with Escalating Tier Choreography ====================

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

        // Higher tiers build through a longer, more ceremonial trace assembly before unfolding the ribbon
        float ribbonDelay = switch (effect) {
            case EMERALD -> 0.10F;
            case GOLDEN -> 0.22F;
            case FLAME -> 0.30F;
            case ELECTRIC -> 0.38F;
            case COSMIC -> 0.50F;
            default -> 0.12F;
        };
        float unfoldDur = switch (effect) {
            case EMERALD -> 0.26F;
            case GOLDEN -> 0.34F;
            case FLAME -> 0.38F;
            case ELECTRIC -> 0.42F;
            case COSMIC -> 0.50F;
            default -> 0.30F;
        };
        float unfoldT = Mth.clamp((t - ribbonDelay) / unfoldDur, 0.0F, 1.0F);
        float unfold = easeOutCubic(unfoldT);

        float exitDuration = switch (effect) {
            case COSMIC -> 0.58F;
            case ELECTRIC -> 0.52F;
            case FLAME -> 0.48F;
            default -> 0.42F;
        };
        float exitStart = Math.max(ribbonDelay + unfoldDur + 0.35F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;
        float fadeOut = 1.0F - exitT * exitT;
        float traceFadeIn = Mth.clamp(t / 0.12F, 0.0F, 1.0F);
        float ribbonAlpha = unfold * fadeOut;
        float traceAlpha = traceFadeIn * fadeOut;

        float pillH = switch (effect) {
            case COSMIC -> 40.0F;
            case ELECTRIC -> 36.0F;
            case FLAME -> 34.0F;
            case GOLDEN -> 32.0F;
            default -> 30.0F;
        };
        float targetTop = switch (effect) {
            case COSMIC -> 26.0F;
            case ELECTRIC, FLAME -> 24.0F;
            case GOLDEN -> 22.0F;
            default -> 19.0F;
        };
        float pillTop = targetTop - (1.0F - unfold) * 6.0F - exitT * exitT * 10.0F;
        float pillBottom = pillTop + pillH;
        float pillCenterY = pillTop + pillH * 0.5F;
        lastOccupiedBottomY = pillBottom + (effect == FlexEffect.COSMIC ? 9.0F : 6.0F);

        float cx = screenW * 0.5F;

        int scaledItemW = Math.round(current.itemNameWidth * current.nameScale);
        int maxTextW = Math.max(64, Math.round(screenW * 0.56F));
        int textW = Math.min(maxTextW, Math.max(current.senderWidth, scaledItemW));
        float iconBox = switch (effect) {
            case COSMIC -> 40.0F;
            case ELECTRIC -> 36.0F;
            case FLAME -> 34.0F;
            default -> 30.0F;
        };
        float contentW = iconBox + 9.0F + textW;
        float maxHalfW = Math.max(62.0F, screenW * 0.40F);
        float minHalfW = switch (effect) {
            case COSMIC -> 86.0F;
            case ELECTRIC -> 76.0F;
            case FLAME -> 70.0F;
            case GOLDEN -> 64.0F;
            default -> 58.0F;
        };
        float fullHalfW = Math.min(maxHalfW, Math.max(minHalfW, contentW * 0.5F + 14.0F));
        float liveHalfW = fullHalfW * Mth.lerp(unfold, 0.18F, 1.0F);

        float contentLeft = cx - contentW * 0.5F;
        float iconCx = contentLeft + iconBox * 0.5F;
        float iconCy = pillCenterY;
        float textX = contentLeft + iconBox + 9.0F;

        // 1. Feathered dark backdrop pill (unfolds cleanly from center as the traces arrive)
        if (ribbonAlpha > 0.02F) {
            float featherW = (effect == FlexEffect.COSMIC ? 34.0F : 28.0F) * unfold;
            int bgAlpha = (int) ((effect == FlexEffect.COSMIC ? 196 : 184) * ribbonAlpha);
            SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) ->
                    SmoothVfxRenderer.addHorizontallyFeatheredBar(
                            b, pose, cx, pillTop, pillBottom, liveHalfW, featherW, BACKDROP_Z, spec.bgTintRgb(), bgAlpha
                    )
            );
        }

        // 2. Additive backdrop: multi-stage 90° geometric traces + resting architecture + localized icon aura
        float pulse = 0.5F + 0.5F * Mth.sin(t * 3.4F);
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            emitTierGeometricFrame(b, pose, effect, spec, screenW, cx, pillTop, pillBottom, fullHalfW, liveHalfW, t, unfold, exitT, traceAlpha, ribbonAlpha, pulse);

            if (ribbonAlpha > 0.02F) {
                // Layered glowing top & bottom rails (richer and wider on higher tiers)
                float topRailRatio = switch (effect) {
                    case COSMIC -> 1.02F;
                    case ELECTRIC -> 0.96F;
                    case FLAME -> 0.92F;
                    case GOLDEN -> 0.88F;
                    default -> 0.82F;
                };
                float botRailRatio = switch (effect) {
                    case COSMIC -> 0.96F;
                    case ELECTRIC -> 0.92F;
                    case FLAME -> 0.88F;
                    case GOLDEN -> 0.80F;
                    default -> 0.68F;
                };
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillTop - 0.6F, pillTop + 1.1F, liveHalfW * topRailRatio, 24.0F * unfold,
                        BACKDROP_Z, spec.accentRgb(), (int) ((150 + 38 * pulse) * ribbonAlpha)
                );
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillBottom - 1.1F, pillBottom + 0.6F, liveHalfW * botRailRatio, 22.0F * unfold,
                        BACKDROP_Z, spec.secondaryRgb(), (int) ((126 + 30 * pulse) * ribbonAlpha)
                );
                if (effect == FlexEffect.COSMIC) {
                    // Extra starlight inner hairline along the cosmic top & bottom rails
                    SmoothVfxRenderer.addHorizontallyFeatheredBar(
                            b, pose, cx, pillTop + 1.4F, pillTop + 2.3F, liveHalfW * 0.78F, 18.0F * unfold,
                            BACKDROP_Z, spec.secondaryRgb(), (int) (105 * ribbonAlpha)
                    );
                    SmoothVfxRenderer.addHorizontallyFeatheredBar(
                            b, pose, cx, pillBottom - 2.3F, pillBottom - 1.4F, liveHalfW * 0.70F, 18.0F * unfold,
                            BACKDROP_Z, spec.accentRgb(), (int) (95 * ribbonAlpha)
                    );
                }

                // Soft localized radial bloom behind the item icon (scaled smoothly by tier)
                float outerRx = switch (effect) {
                    case COSMIC -> 36.0F;
                    case ELECTRIC -> 31.0F;
                    case FLAME -> 29.0F;
                    case GOLDEN -> 26.0F;
                    default -> 24.0F;
                };
                float outerRy = switch (effect) {
                    case COSMIC -> 28.0F;
                    case ELECTRIC -> 24.0F;
                    case FLAME -> 23.0F;
                    default -> 20.0F;
                };
                SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, outerRx, outerRy, spec.outerRgb(), (int) ((94 + 26 * pulse) * ribbonAlpha), 28);
                SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, outerRx * 0.56F, outerRy * 0.60F, spec.midRgb(), (int) ((86 + 24 * pulse) * ribbonAlpha), 22);
                SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, outerRx * 0.34F, outerRy * 0.38F, spec.coreRgb(), (int) ((72 + 20 * pulse) * ribbonAlpha), 18);

                // Slow, localized rotating rays strictly around the icon on GOLDEN / FLAME / COSMIC / selected EMERALD
                if (effect == FlexEffect.COSMIC || effect == FlexEffect.GOLDEN || effect == FlexEffect.FLAME
                        || (effect == FlexEffect.EMERALD && spec.rayCount() > 0 && v != 8)) {
                    int rays = switch (effect) {
                        case COSMIC -> 12;
                        case GOLDEN, FLAME -> 8;
                        default -> 6;
                    };
                    float rayLen = switch (effect) {
                        case COSMIC -> 34.0F;
                        case FLAME -> 26.0F;
                        case GOLDEN -> 25.0F;
                        default -> 21.0F;
                    };
                    float speed = Mth.clamp(spec.raySpeed(), -0.48F, 0.48F);
                    float baseA = t * speed;
                    for (int i = 0; i < rays; i++) {
                        float angle = baseA + i * (Mth.TWO_PI / rays);
                        int rgb = (i % 2 == 0) ? spec.midRgb() : spec.secondaryRgb();
                        SmoothVfxRenderer.addFeatheredBeam(b, pose, iconCx, iconCy, BACKDROP_Z, angle, rayLen, 0.16F, rgb, (int) ((effect == FlexEffect.COSMIC ? 78 : 66) * ribbonAlpha));
                    }
                }

                // Staggered soft expanding rings strictly around the icon (1 for Emerald/Golden, 2 for Flame/Electric, 3 for Cosmic)
                int ringWaveCount = switch (effect) {
                    case COSMIC -> 3;
                    case ELECTRIC, FLAME -> 2;
                    default -> 1;
                };
                float maxRingRadius = switch (effect) {
                    case COSMIC -> 34.0F;
                    case ELECTRIC -> 30.0F;
                    case FLAME -> 27.0F;
                    default -> 23.0F;
                };
                for (int r = 0; r < ringWaveCount; r++) {
                    float ringTime = t - (ribbonDelay + r * 0.20F);
                    if (ringTime > 0.0F && ringTime < 0.78F) {
                        float rp = ringTime / 0.78F;
                        float radius = Mth.lerp(easeOutQuad(rp), 8.0F, maxRingRadius + r * 3.0F);
                        int ringRgb = (r == 0) ? spec.coreRgb() : (r == 1 ? spec.accentRgb() : spec.secondaryRgb());
                        SmoothVfxRenderer.addSmoothRing(b, pose, iconCx, iconCy, BACKDROP_Z, radius, 1.9F, 3.8F, ringRgb, (int) (115 * (1.0F - rp) * ribbonAlpha), 30);
                    }
                }

                // Traveling horizontal sheen sweeps along the ribbon after assembly
                int sweepCount = (effect == FlexEffect.COSMIC || effect == FlexEffect.ELECTRIC) ? 2 : 1;
                for (int s = 0; s < sweepCount; s++) {
                    float sheenStart = ribbonDelay + 0.24F + s * 0.95F;
                    if (effect == FlexEffect.ELECTRIC || effect == FlexEffect.COSMIC || (effect == FlexEffect.EMERALD && v == 1)) {
                        if (t > sheenStart && t < sheenStart + 0.76F) {
                            float sp = (t - sheenStart) / 0.76F;
                            float dx = Mth.lerp(sp, 2.0F, fullHalfW + 12.0F);
                            int sa = (int) (108 * Mth.sin(sp * Mth.PI) * ribbonAlpha);
                            int sheenRgb = (s == 0) ? spec.coreRgb() : spec.secondaryRgb();
                            SmoothVfxRenderer.addGlowingSegment(b, pose, cx - dx, pillTop + 2.0F, cx - dx, pillBottom - 2.0F, BACKDROP_Z, 2.6F, sheenRgb, sa);
                            SmoothVfxRenderer.addGlowingSegment(b, pose, cx + dx, pillTop + 2.0F, cx + dx, pillBottom - 2.0F, BACKDROP_Z, 2.6F, sheenRgb, sa);
                        }
                    } else if (t > sheenStart && t < sheenStart + 0.70F) {
                        float sp = (t - sheenStart) / 0.70F;
                        float sx = Mth.lerp(sp, cx - fullHalfW - 10.0F, cx + fullHalfW + 10.0F);
                        int sa = (int) (100 * Mth.sin(sp * Mth.PI) * ribbonAlpha);
                        SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 6.0F, pillTop + 1.0F, sx + 6.0F, pillBottom - 1.0F, BACKDROP_Z, 2.8F, spec.coreRgb(), sa);
                    }
                }
            }
        });

        // 3. Scaled 3D item icon (scales up subtly by tier)
        float itemEnterT = Mth.clamp((t - ribbonDelay - 0.06F) / 0.30F, 0.0F, 1.0F);
        float itemExitScale = computeItemExitScale(exitT);
        float baseItemScale = switch (effect) {
            case COSMIC -> 2.05F;
            case ELECTRIC -> 1.84F;
            case FLAME -> 1.72F;
            case GOLDEN -> 1.62F;
            default -> 1.54F;
        };
        float itemScale = baseItemScale * easeOutBack(itemEnterT) * (1.0F + 0.028F * Mth.sin(t * 3.4F)) * itemExitScale;
        if (itemEnterT > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, iconCx, iconCy, itemScale);
        }

        // 4. Calm tier-specific foreground accents strictly around the top ribbon
        if (ribbonAlpha > 0.02F) {
            SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) ->
                    emitTierForegroundAccents(b, pose, effect, spec, cx, iconCx, iconCy, pillTop, pillBottom, fullHalfW, t, ribbonAlpha, v)
            );
        }

        // 5. Crisp sender + item text
        float textEnter = Mth.clamp((t - ribbonDelay - 0.10F) / 0.24F, 0.0F, 1.0F);
        int textAlpha = Mth.clamp((int) (255 * textEnter * fadeOut), 0, 255);
        if (textAlpha > 12) {
            float nameHeight = 9.0F * current.nameScale;
            float totalTextH = 11.0F + nameHeight;
            float senderY = pillTop + (pillH - totalTextH) * 0.5F;
            float itemY = senderY + 11.5F;

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z + 2.0F);
            guiGraphics.drawString(font, current.senderLine, Math.round(textX), Math.round(senderY), withAlpha(spec.accentRgb(), textAlpha), true);

            if (current.nameScale > 1.001F) {
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(textX, itemY, 0.0F);
                guiGraphics.pose().scale(current.nameScale, current.nameScale, 1.0F);
                guiGraphics.drawString(font, current.itemName, 0, 0, withAlpha(0xFFFFFF, textAlpha), true);
                guiGraphics.pose().popPose();
            } else {
                guiGraphics.drawString(font, current.itemName, Math.round(textX), Math.round(itemY), withAlpha(0xFFFFFF, textAlpha), true);
            }
            guiGraphics.pose().popPose();
        }
    }

    /**
     * Progressive multi-stage 90-degree geometric entrances and persistent architectural wing frames.
     * Higher tiers span further across the top edges, use more staggered trace layers, take longer
     * to assemble with unmistakable ceremony, and leave grander geometric crests around the ribbon.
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
                // Quick, clean 1-stage 90° jewel bracket from near upper-sides
                float head = easeOutCubic(Mth.clamp(t / 0.38F, 0.0F, 1.0F));
                float tail = easeInOutCubic(Mth.clamp((t - 0.22F) / 0.42F, 0.0F, 1.0F)) * 0.60F;
                float exitTail = Mth.lerp(exitT, tail, 0.96F);
                int a = (int) ((160 + 28 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float edgeX = cx + side * (fullHalfW + 7.0F);
                    float outerX = clampEdge(cx + side * (fullHalfW + 52.0F), screenW);
                    TRACE_X[0] = outerX;
                    TRACE_Y[0] = 4.0F;
                    TRACE_X[1] = outerX;
                    TRACE_Y[1] = pillMidY;
                    TRACE_X[2] = edgeX;
                    TRACE_Y[2] = pillMidY;
                    TRACE_X[3] = edgeX;
                    TRACE_Y[3] = pillTop;
                    TRACE_X[4] = cx + side * (fullHalfW * 0.62F);
                    TRACE_Y[4] = pillTop;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 5, exitTail, head,
                            BACKDROP_Z, 1.10F, spec.accentRgb(), spec.coreRgb(), a, true, true
                    );
                }
            }

            case GOLDEN -> {
                // 2-stage regal gilded filigree entrance (0.62s build) + crowned apex crest
                float h1 = easeOutCubic(Mth.clamp(t / 0.56F, 0.0F, 1.0F));
                float t1 = easeInOutCubic(Mth.clamp((t - 0.36F) / 0.54F, 0.0F, 1.0F)) * 0.48F;
                float e1 = Mth.lerp(exitT, t1, 0.96F);

                float h2 = easeOutCubic(Mth.clamp((t - 0.12F) / 0.52F, 0.0F, 1.0F));
                float t2 = easeInOutCubic(Mth.clamp((t - 0.44F) / 0.52F, 0.0F, 1.0F)) * 0.52F;
                float e2 = Mth.lerp(exitT, t2, 0.96F);

                int aPrimary = (int) ((180 + 34 * pulse) * traceAlpha);
                int aCrown = (int) ((160 + 30 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float farX = clampEdge(cx + side * Math.min(screenW * 0.38F, fullHalfW + 124.0F), screenW);
                    float stepX = clampEdge(cx + side * (fullHalfW + 28.0F), screenW);
                    float edgeX = cx + side * (fullHalfW + 9.0F);

                    // Stage 1: stepped lower royal filigree bracket
                    TRACE_X[0] = farX;
                    TRACE_Y[0] = 3.0F;
                    TRACE_X[1] = farX;
                    TRACE_Y[1] = pillTop - 5.0F;
                    TRACE_X[2] = stepX;
                    TRACE_Y[2] = pillTop - 5.0F;
                    TRACE_X[3] = stepX;
                    TRACE_Y[3] = pillBottom + 3.0F;
                    TRACE_X[4] = edgeX;
                    TRACE_Y[4] = pillBottom + 3.0F;
                    TRACE_X[5] = cx + side * (fullHalfW * 0.54F);
                    TRACE_Y[5] = pillBottom;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, e1, h1,
                            BACKDROP_Z, 1.30F, spec.midRgb(), spec.coreRgb(), aPrimary, true, true
                    );

                    // Stage 2: upper crown rail stepping into the top center diamond
                    float crownOuter = clampEdge(cx + side * (fullHalfW + 76.0F), screenW);
                    TRACE_X[0] = crownOuter;
                    TRACE_Y[0] = 5.0F;
                    TRACE_X[1] = cx + side * 32.0F;
                    TRACE_Y[1] = 5.0F;
                    TRACE_X[2] = cx + side * 32.0F;
                    TRACE_Y[2] = pillTop - 6.0F;
                    TRACE_X[3] = cx;
                    TRACE_Y[3] = pillTop - 6.0F;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 4, e2, h2,
                            BACKDROP_Z, 1.10F, spec.accentRgb(), spec.coreRgb(), aCrown, true, true
                    );
                }

                // Golden crown crest (center diamond + twin flanking mini-stars)
                if (h2 > 0.80F && ribbonAlpha > 0.02F) {
                    float apexT = Mth.clamp((h2 - 0.80F) / 0.20F, 0.0F, 1.0F) * ribbonAlpha;
                    float apexY = pillTop - 6.0F;
                    SmoothVfxRenderer.addRadialGlow(b, pose, cx, apexY, BACKDROP_Z, 14.0F, 8.0F, spec.accentRgb(), (int) (145 * apexT), 18);
                    SmoothVfxRenderer.addSoftStar(b, pose, cx, apexY, BACKDROP_Z, 7.0F + 1.3F * pulse, spec.coreRgb(), (int) (230 * apexT));
                    SmoothVfxRenderer.addSoftStar(b, pose, cx - 20.0F, apexY, BACKDROP_Z, 3.6F, spec.accentRgb(), (int) (180 * apexT));
                    SmoothVfxRenderer.addSoftStar(b, pose, cx + 20.0F, apexY, BACKDROP_Z, 3.6F, spec.accentRgb(), (int) (180 * apexT));
                }
            }

            case FLAME -> {
                // 3-stage forge conduit assembly (0.78s build) + anvil wings + burning forge crest
                float h1 = easeOutCubic(Mth.clamp(t / 0.62F, 0.0F, 1.0F));
                float t1 = easeInOutCubic(Mth.clamp((t - 0.42F) / 0.56F, 0.0F, 1.0F)) * 0.46F;
                float e1 = Mth.lerp(exitT, t1, 0.96F);

                float h2 = easeOutCubic(Mth.clamp((t - 0.14F) / 0.58F, 0.0F, 1.0F));
                float t2 = easeInOutCubic(Mth.clamp((t - 0.48F) / 0.54F, 0.0F, 1.0F)) * 0.54F;
                float e2 = Mth.lerp(exitT, t2, 0.96F);

                float h3 = easeOutCubic(Mth.clamp((t - 0.26F) / 0.52F, 0.0F, 1.0F));
                float t3 = easeInOutCubic(Mth.clamp((t - 0.58F) / 0.50F, 0.0F, 1.0F)) * 0.56F;
                float e3 = Mth.lerp(exitT, t3, 0.96F);

                int a1 = (int) ((190 + 35 * pulse) * traceAlpha);
                int a2 = (int) ((170 + 30 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float farX = clampEdge(cx + side * Math.min(screenW * 0.44F, fullHalfW + 160.0F), screenW);
                    float outerWing = clampEdge(cx + side * (fullHalfW + 30.0F), screenW);
                    float cornerX = cx + side * (fullHalfW + 8.0F);

                    // Stage 1: wide lower forge anvil conduit
                    TRACE_X[0] = farX;
                    TRACE_Y[0] = 6.0F;
                    TRACE_X[1] = outerWing;
                    TRACE_Y[1] = 6.0F;
                    TRACE_X[2] = outerWing;
                    TRACE_Y[2] = pillBottom + 6.0F;
                    TRACE_X[3] = cornerX;
                    TRACE_Y[3] = pillBottom + 6.0F;
                    TRACE_X[4] = cornerX;
                    TRACE_Y[4] = pillMidY;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 5, e1, h1,
                            BACKDROP_Z, 1.45F, spec.midRgb(), spec.coreRgb(), a1, true, true
                    );

                    // Stage 2: upper molten conduit dropping along the top rail
                    float midStart = clampEdge(cx + side * Math.min(screenW * 0.36F, fullHalfW + 115.0F), screenW);
                    TRACE_X[0] = midStart;
                    TRACE_Y[0] = 2.0F;
                    TRACE_X[1] = midStart;
                    TRACE_Y[1] = pillTop - 5.0F;
                    TRACE_X[2] = cornerX;
                    TRACE_Y[2] = pillTop - 5.0F;
                    TRACE_X[3] = cornerX;
                    TRACE_Y[3] = pillTop;
                    TRACE_X[4] = cx + side * (fullHalfW * 0.42F);
                    TRACE_Y[4] = pillTop;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 5, e2, h2,
                            BACKDROP_Z, 1.15F, spec.accentRgb(), spec.coreRgb(), a2, true, true
                    );

                    // Stage 3: twin inner flame crest lines converging above center
                    float crestStart = cx + side * (fullHalfW * 0.72F);
                    float crestY = pillTop - 6.5F;
                    TRACE_X[0] = crestStart;
                    TRACE_Y[0] = pillTop;
                    TRACE_X[1] = crestStart;
                    TRACE_Y[1] = crestY;
                    TRACE_X[2] = cx;
                    TRACE_Y[2] = crestY;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 3, e3, h3,
                            BACKDROP_Z, 1.10F, spec.outerRgb(), spec.accentRgb(), a2, true, true
                    );

                    // Glowing hearth corner ember diamonds + wing accents
                    if (ribbonAlpha > 0.05F) {
                        SmoothVfxRenderer.addRadialGlow(b, pose, cornerX, pillMidY, BACKDROP_Z, 12.0F, 12.0F, spec.midRgb(), (int) (130 * ribbonAlpha), 16);
                        SmoothVfxRenderer.addSoftStar(b, pose, cornerX, pillMidY, BACKDROP_Z, 6.2F + 1.1F * pulse, spec.coreRgb(), (int) (215 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, outerWing, pillBottom + 6.0F, BACKDROP_Z, 4.4F, spec.accentRgb(), (int) (175 * ribbonAlpha));
                    }
                }

                if (h3 > 0.80F && ribbonAlpha > 0.02F) {
                    float apexT = Mth.clamp((h3 - 0.80F) / 0.20F, 0.0F, 1.0F) * ribbonAlpha;
                    float crestY = pillTop - 6.5F;
                    SmoothVfxRenderer.addRadialGlow(b, pose, cx, crestY, BACKDROP_Z, 15.0F, 8.0F, spec.midRgb(), (int) (145 * apexT), 18);
                    SmoothVfxRenderer.addSoftStar(b, pose, cx, crestY, BACKDROP_Z, 7.2F + 1.4F * pulse, spec.coreRgb(), (int) (230 * apexT));
                }
            }

            case ELECTRIC -> {
                // 4-bus full-width 90° PCB circuit-board charge-up (0.95s build) from screen edges into armored sockets + overhead power bridge
                float h0 = easeOutCubic(Mth.clamp(t / 0.68F, 0.0F, 1.0F));
                float t0 = easeInOutCubic(Mth.clamp((t - 0.50F) / 0.62F, 0.0F, 1.0F)) * 0.60F;
                float e0 = Mth.lerp(exitT, t0, 0.96F);

                float h1 = easeOutCubic(Mth.clamp((t - 0.09F) / 0.66F, 0.0F, 1.0F));
                float t1 = easeInOutCubic(Mth.clamp((t - 0.58F) / 0.60F, 0.0F, 1.0F)) * 0.62F;
                float e1 = Mth.lerp(exitT, t1, 0.96F);

                float h2 = easeOutCubic(Mth.clamp((t - 0.18F) / 0.64F, 0.0F, 1.0F));
                float t2 = easeInOutCubic(Mth.clamp((t - 0.66F) / 0.58F, 0.0F, 1.0F)) * 0.64F;
                float e2 = Mth.lerp(exitT, t2, 0.96F);

                float hBridge = easeOutCubic(Mth.clamp((t - 0.34F) / 0.58F, 0.0F, 1.0F));
                float tBridge = easeInOutCubic(Mth.clamp((t - 0.78F) / 0.54F, 0.0F, 1.0F)) * 0.42F;
                float eBridge = Mth.lerp(exitT, tBridge, 0.96F);

                int aMain = (int) ((195 + 35 * pulse) * traceAlpha);
                int aSub = (int) ((165 + 30 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float edgeStart = side < 0 ? 3.0F : (screenW - 3.0F);
                    float socketX = cx + side * (fullHalfW + 8.0F);
                    float span = Math.max(28.0F, Math.abs(socketX - edgeStart));
                    float j1 = edgeStart - side * (span * 0.28F);
                    float j2 = edgeStart - side * (span * 0.54F);
                    float j3 = edgeStart - side * (span * 0.76F);
                    float stubX = cx + side * (fullHalfW + 30.0F);

                    // Bus 1 (Upper high-voltage PCB trace): 2 stair-step 90° jogs into upper socket
                    TRACE_X[0] = edgeStart;
                    TRACE_Y[0] = 4.0F;
                    TRACE_X[1] = j1;
                    TRACE_Y[1] = 4.0F;
                    TRACE_X[2] = j1;
                    TRACE_Y[2] = pillTop - 7.0F;
                    TRACE_X[3] = stubX;
                    TRACE_Y[3] = pillTop - 7.0F;
                    TRACE_X[4] = stubX;
                    TRACE_Y[4] = pillTop + 3.0F;
                    TRACE_X[5] = socketX;
                    TRACE_Y[5] = pillTop + 3.0F;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, e0, h0,
                            BACKDROP_Z, 1.35F, spec.midRgb(), spec.coreRgb(), aMain, true, true
                    );

                    // Bus 2 (Center signal trace): crisp 90° drop straight into ribbon centerline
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
                            BACKDROP_Z, 1.15F, spec.accentRgb(), 0xFFFFFF, aSub, true, true
                    );

                    // Bus 3 (Lower return trace): drops below ribbon -> 90° inward -> 90° up into lower socket
                    TRACE_X[0] = edgeStart;
                    TRACE_Y[0] = 24.0F;
                    TRACE_X[1] = j3;
                    TRACE_Y[1] = 24.0F;
                    TRACE_X[2] = j3;
                    TRACE_Y[2] = pillBottom + 6.0F;
                    TRACE_X[3] = stubX;
                    TRACE_Y[3] = pillBottom + 6.0F;
                    TRACE_X[4] = stubX;
                    TRACE_Y[4] = pillBottom - 3.0F;
                    TRACE_X[5] = socketX;
                    TRACE_Y[5] = pillBottom - 3.0F;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, e2, h2,
                            BACKDROP_Z, 1.15F, spec.secondaryRgb(), spec.coreRgb(), aSub, true, true
                    );

                    // Bus 4 (Overhead power-core bridge): climbs up from sockets to meet at a glowing power core above center
                    float bridgeY = pillTop - 8.0F;
                    TRACE_X[0] = socketX;
                    TRACE_Y[0] = pillTop;
                    TRACE_X[1] = socketX;
                    TRACE_Y[1] = bridgeY;
                    TRACE_X[2] = cx;
                    TRACE_Y[2] = bridgeY;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 3, eBridge, hBridge,
                            BACKDROP_Z, 1.15F, spec.accentRgb(), 0xFFFFFF, aMain, true, true
                    );

                    // Armored circuit socket bars + glowing nodes on both flanks
                    if (ribbonAlpha > 0.05F) {
                        SmoothVfxRenderer.addGlowingSegment(b, pose, socketX, pillTop, socketX, pillBottom, BACKDROP_Z, 2.0F, spec.accentRgb(), (int) (195 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, socketX, pillMidY, BACKDROP_Z, 5.4F + 1.0F * pulse, 0xFFFFFF, (int) (215 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, stubX, pillTop - 7.0F, BACKDROP_Z, 3.8F, spec.midRgb(), (int) (175 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, stubX, pillBottom + 6.0F, BACKDROP_Z, 3.8F, spec.secondaryRgb(), (int) (175 * ribbonAlpha));
                    }
                }

                // Glowing overhead electric power node
                if (hBridge > 0.80F && ribbonAlpha > 0.02F) {
                    float nodeT = Mth.clamp((hBridge - 0.80F) / 0.20F, 0.0F, 1.0F) * ribbonAlpha;
                    float bridgeY = pillTop - 8.0F;
                    SmoothVfxRenderer.addRadialGlow(b, pose, cx, bridgeY, BACKDROP_Z, 16.0F, 8.0F, spec.midRgb(), (int) (155 * nodeT), 18);
                    SmoothVfxRenderer.addSoftStar(b, pose, cx, bridgeY, BACKDROP_Z, 7.6F + 1.4F * pulse, 0xFFFFFF, (int) (235 * nodeT));
                }
            }

            case COSMIC -> {
                // Ceremonial 3-act celestial architecture (1.25s build) from top corners across 3 staggered dual-color conduit layers
                // Act 1: Outer Astral Conduit (violet/magenta) + Mid Constellation Conduit (secondary cyan/gold)
                float hOuter = easeOutCubic(Mth.clamp(t / 0.82F, 0.0F, 1.0F));
                float tOuter = easeInOutCubic(Mth.clamp((t - 0.62F) / 0.72F, 0.0F, 1.0F)) * 0.50F;
                float eOuter = Mth.lerp(exitT, tOuter, 0.96F);

                float hMid = easeOutCubic(Mth.clamp((t - 0.14F) / 0.78F, 0.0F, 1.0F));
                float tMid = easeInOutCubic(Mth.clamp((t - 0.72F) / 0.68F, 0.0F, 1.0F)) * 0.52F;
                float eMid = Mth.lerp(exitT, tMid, 0.96F);

                // Act 2: High Celestial Crown Conduit converging to a tri-star apex spire above the alert
                float hCrown = easeOutCubic(Mth.clamp((t - 0.34F) / 0.72F, 0.0F, 1.0F));
                float tCrown = easeInOutCubic(Mth.clamp((t - 0.88F) / 0.64F, 0.0F, 1.0F)) * 0.44F;
                float eCrown = Mth.lerp(exitT, tCrown, 0.96F);

                int aOuter = (int) ((205 + 35 * pulse) * traceAlpha);
                int aMid = (int) ((190 + 35 * pulse) * traceAlpha);
                int aCrown = (int) ((195 + 35 * pulse) * traceAlpha);

                for (int side = -1; side <= 1; side += 2) {
                    float cornerEdge = side < 0 ? 2.0F : (screenW - 2.0F);
                    float wingInner = cx + side * (fullHalfW + 10.0F);
                    float wingMid = cx + side * (fullHalfW + 26.0F);
                    float wingOuter = cx + side * (fullHalfW + 42.0F);
                    float span = Math.max(36.0F, Math.abs(wingInner - cornerEdge));
                    float stepA = cornerEdge - side * (span * 0.30F);
                    float stepB = cornerEdge - side * (span * 0.56F);
                    float apexY = pillTop - 10.0F;

                    // Layer 1 (Outer Astral Conduit): 7-point grand stepped path framing the lower wing & cosmic rail
                    TRACE_X[0] = cornerEdge;
                    TRACE_Y[0] = 3.0F;
                    TRACE_X[1] = stepA;
                    TRACE_Y[1] = 3.0F;
                    TRACE_X[2] = stepA;
                    TRACE_Y[2] = pillMidY + 3.0F;
                    TRACE_X[3] = wingOuter;
                    TRACE_Y[3] = pillMidY + 3.0F;
                    TRACE_X[4] = wingOuter;
                    TRACE_Y[4] = pillBottom + 7.0F;
                    TRACE_X[5] = wingInner;
                    TRACE_Y[5] = pillBottom + 7.0F;
                    TRACE_X[6] = cx + side * (fullHalfW * 0.50F);
                    TRACE_Y[6] = pillBottom;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 7, eOuter, hOuter,
                            BACKDROP_Z, 1.50F, spec.midRgb(), spec.coreRgb(), aOuter, true, true
                    );

                    // Layer 2 (Mid Constellation Conduit): counter-stepped secondary path into the upper wing socket
                    TRACE_X[0] = cornerEdge;
                    TRACE_Y[0] = 17.0F;
                    TRACE_X[1] = stepB;
                    TRACE_Y[1] = 17.0F;
                    TRACE_X[2] = stepB;
                    TRACE_Y[2] = 7.0F;
                    TRACE_X[3] = wingMid;
                    TRACE_Y[3] = 7.0F;
                    TRACE_X[4] = wingMid;
                    TRACE_Y[4] = pillTop + 3.0F;
                    TRACE_X[5] = wingInner;
                    TRACE_Y[5] = pillTop + 3.0F;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 6, eMid, hMid,
                            BACKDROP_Z, 1.25F, spec.secondaryRgb(), 0xFFFFFF, aMid, true, true
                    );

                    // Layer 3 (Celestial Crown Spire): rises from upper wing to lock into the tri-star apex above center
                    TRACE_X[0] = wingOuter;
                    TRACE_Y[0] = pillTop - 2.0F;
                    TRACE_X[1] = wingMid;
                    TRACE_Y[1] = pillTop - 2.0F;
                    TRACE_X[2] = wingMid;
                    TRACE_Y[2] = apexY;
                    TRACE_X[3] = cx;
                    TRACE_Y[3] = apexY;

                    SmoothVfxRenderer.addGlowingPolyline(
                            b, pose, TRACE_X, TRACE_Y, 4, eCrown, hCrown,
                            BACKDROP_Z, 1.20F, spec.accentRgb(), 0xFFFFFF, aCrown, true, true
                    );

                    // Multi-tiered celestial wing pillars & star tips once unfolded
                    if (ribbonAlpha > 0.05F) {
                        SmoothVfxRenderer.addGlowingSegment(b, pose, wingInner, pillTop - 1.0F, wingInner, pillBottom + 1.0F, BACKDROP_Z, 2.0F, spec.accentRgb(), (int) (190 * ribbonAlpha));
                        SmoothVfxRenderer.addGlowingSegment(b, pose, wingMid, pillTop + 4.0F, wingMid, pillBottom - 4.0F, BACKDROP_Z, 1.3F, spec.secondaryRgb(), (int) (150 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, wingOuter, pillMidY + 3.0F, BACKDROP_Z, 5.8F + 1.2F * pulse, spec.secondaryRgb(), (int) (215 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, wingInner, pillTop, BACKDROP_Z, 5.0F, spec.coreRgb(), (int) (210 * ribbonAlpha));
                        SmoothVfxRenderer.addSoftStar(b, pose, wingInner, pillBottom, BACKDROP_Z, 4.4F, spec.accentRgb(), (int) (195 * ribbonAlpha));
                    }
                }

                // Tri-Star Celestial Crown Crest centered above the cosmic ribbon
                if (hCrown > 0.78F && ribbonAlpha > 0.02F) {
                    float apexT = Mth.clamp((hCrown - 0.78F) / 0.22F, 0.0F, 1.0F) * ribbonAlpha;
                    float apexY = pillTop - 10.0F;
                    SmoothVfxRenderer.addHorizontallyFeatheredBar(
                            b, pose, cx, apexY - 1.0F, apexY + 1.0F, 26.0F * apexT, 24.0F * apexT, BACKDROP_Z, spec.secondaryRgb(), (int) (130 * apexT)
                    );
                    SmoothVfxRenderer.addRadialGlow(b, pose, cx, apexY, BACKDROP_Z, 20.0F, 10.0F, spec.accentRgb(), (int) (160 * apexT), 20);
                    SmoothVfxRenderer.addSoftStar(b, pose, cx, apexY, BACKDROP_Z, 9.0F + 1.6F * pulse, 0xFFFFFF, (int) (245 * apexT));
                    SmoothVfxRenderer.addSoftStar(b, pose, cx - 26.0F, apexY, BACKDROP_Z, 4.8F + 0.8F * pulse, spec.secondaryRgb(), (int) (205 * apexT));
                    SmoothVfxRenderer.addSoftStar(b, pose, cx + 26.0F, apexY, BACKDROP_Z, 4.8F + 0.8F * pulse, spec.secondaryRgb(), (int) (205 * apexT));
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
                for (int i = 0; i < 10; i++) {
                    float life = (t * 0.62F + i * 0.10F) % 1.0F;
                    float px = cx + (((i - 4.5F) / 5.0F) * fullHalfW) + Mth.sin(t * 3.0F + i) * 3.5F;
                    float py = Mth.lerp(life, pillBottom - 1.0F, pillTop - 6.0F);
                    int rgb = life < 0.4F ? spec.coreRgb() : spec.midRgb();
                    SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 2.2F, 2.8F, rgb, (int) (160 * (1.0F - life) * alpha), 10);
                }
            }
            case GOLDEN -> {
                for (int i = 0; i < 8; i++) {
                    float angle = t * 1.30F + i * (Mth.TWO_PI / 8.0F);
                    float twinkle = 0.5F + 0.5F * Mth.sin(t * 3.5F + i * 1.4F);
                    float sx = iconCx + Mth.cos(angle) * 17.5F;
                    float sy = iconCy + Mth.sin(angle) * 13.0F;
                    int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.accentRgb();
                    SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.2F + 1.8F * twinkle, rgb, (int) ((100 + 105 * twinkle) * alpha));
                }
            }
            case ELECTRIC -> {
                for (int i = 0; i < 8; i++) {
                    float angle = -t * 1.55F + i * (Mth.TWO_PI / 8.0F);
                    float twinkle = 0.5F + 0.5F * Mth.sin(t * 3.8F + i * 1.6F);
                    float sx = iconCx + Mth.cos(angle) * 19.0F;
                    float sy = iconCy + Mth.sin(angle) * 14.0F;
                    int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.secondaryRgb();
                    SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.2F + 2.1F * twinkle, rgb, (int) ((105 + 110 * twinkle) * alpha));
                }
            }
            case COSMIC -> {
                // Miniature tilted dual-ring 3D starlight astrolabe strictly orbiting the centerpiece icon
                float rx = 22.0F;
                float ry = 9.0F;
                for (int i = 0; i < 10; i++) {
                    float a1 = t * 1.45F + i * (Mth.TWO_PI / 10.0F);
                    float ox1 = Mth.cos(a1) * rx;
                    float oy1 = Mth.sin(a1) * ry;
                    float tx1 = ox1 * 0.90F - oy1 * 0.43F;
                    float ty1 = ox1 * 0.43F + oy1 * 0.90F;
                    int col1 = (i % 2 == 0) ? spec.accentRgb() : 0xFFFFFF;
                    SmoothVfxRenderer.addSoftStar(b, pose, iconCx + tx1, iconCy + ty1, FOREGROUND_Z, (i % 2 == 0) ? 4.4F : 2.9F, col1, (int) (205 * alpha));

                    float a2 = -t * 1.20F + i * (Mth.TWO_PI / 10.0F);
                    float ox2 = Mth.cos(a2) * rx;
                    float oy2 = Mth.sin(a2) * ry;
                    float tx2 = ox2 * 0.90F + oy2 * 0.43F;
                    float ty2 = -ox2 * 0.43F + oy2 * 0.90F;
                    int col2 = (i % 2 == 0) ? spec.secondaryRgb() : spec.sparkRgb();
                    SmoothVfxRenderer.addSoftStar(b, pose, iconCx + tx2, iconCy + ty2, FOREGROUND_Z, (i % 2 == 0) ? 3.9F : 2.6F, col2, (int) (195 * alpha));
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
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F + p, 0.35F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.45F + p, 0.42F));
            }
            case GOLDEN -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.20F + p, 0.48F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.BEACON_POWER_SELECT, 1.35F + p, 0.46F));
            }
            case FLAME -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.BLAZE_SHOOT, 1.05F + p, 0.55F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.FIRECHARGE_USE, 0.90F + p, 0.45F));
            }
            case ELECTRIC -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.TRIDENT_THUNDER.value(), 1.35F + p, 0.45F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.60F + p, 0.60F));
            }
            case COSMIC -> {
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.END_PORTAL_SPAWN, 1.15F + p, 0.40F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.BEACON_ACTIVATE, 1.20F + p, 0.65F));
                soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.35F + p, 0.85F));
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
            int itemNameWidth,
            float nameScale
    ) {
    }
}
