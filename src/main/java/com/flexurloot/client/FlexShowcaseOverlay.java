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

public final class FlexShowcaseOverlay {
    private static final float BACKDROP_Z = 300.0F;
    private static final float ITEM_BASE_Z = 450.0F;
    private static final float FOREGROUND_Z = 650.0F;
    private static final float FALLBACK_HUD_Z_OFFSET = 4800.0F;

    @Nullable
    private static final MethodHandle GUI_LAYER_COUNT_HANDLE = resolveGuiLayerCountHandle();

    @Nullable
    private static ActiveShowcase active;

    private static @Nullable MethodHandle resolveGuiLayerCountHandle() {
        try {
            return MethodHandles.publicLookup().unreflect(Gui.class.getMethod("getLayerCount"));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static float resolveHudOverlayZOffset(Gui gui) {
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
        if (!FlexUrLootClientConfig.isChatShowFullscreenShowcase()
                || stack == null || stack.isEmpty() || effect == null || !effect.hasShowcase()) {
            return false;
        }
        long durationMs = switch (effect) {
            case EMERALD -> 1950L;
            case GOLDEN -> 2350L;
            case FLAME -> 2600L;
            case ELECTRIC -> 3100L;
            case COSMIC -> 3800L;
            default -> 2200L;
        };
        FlexShowcaseVariants.Spec spec = FlexShowcaseVariants.get(effect, variantIndex);
        ItemStack copy = stack.copy();
        Font font = Minecraft.getInstance().font;
        Component senderLine = Component.literal(spec.emblemLeft())
                .append(senderName.copy())
                .append(spec.emblemRight());
        MutableComponent itemName = buildStyledItemName(copy);
        float nameScale = switch (effect) {
            case GOLDEN -> 1.04F;
            case FLAME -> 1.12F;
            case ELECTRIC -> 1.22F;
            case COSMIC -> 1.38F;
            default -> 1.0F;
        };
        int senderWidth = font.width(senderLine);
        int itemNameWidth = font.width(itemName);
        int[] ringColors = new int[]{spec.coreRgb(), spec.accentRgb(), spec.secondaryRgb()};

        active = new ActiveShowcase(
                copy, effect, spec, Util.getMillis(), durationMs,
                senderLine, itemName, senderWidth, itemNameWidth, nameScale, ringColors
        );
        playShowcaseSound(effect, spec);
        return true;
    }

    public static void render(GuiGraphics guiGraphics) {
        ActiveShowcase current = active;
        if (current == null) {
            return;
        }

        long elapsedMs = Util.getMillis() - current.startMs;
        if (elapsedMs >= current.durationMs) {
            active = null;
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            active = null;
            return;
        }
        Font font = minecraft.font;
        int screenW = guiGraphics.guiWidth();
        int screenH = guiGraphics.guiHeight();

        float progress = elapsedMs / (float) current.durationMs;
        float t = elapsedMs / 1000.0F;
        float durationSec = current.durationMs / 1000.0F;

        // Elevate above all vanilla/modded GuiLayerManager layers (with safe fallback for older NeoForge 21.1.x builds)
        float overlayZOffset = minecraft.screen == null
                ? resolveHudOverlayZOffset(minecraft.gui)
                : 1000.0F;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, overlayZOffset);
        try {
            switch (current.effect) {
                case EMERALD -> renderEmeraldToast(guiGraphics, font, current, screenW, t, durationSec, progress);
                case GOLDEN -> renderGoldenMedallion(guiGraphics, font, current, screenW, screenH, t, durationSec, progress);
                case FLAME -> renderFlameCrest(guiGraphics, font, current, screenW, screenH, t, durationSec, progress);
                case ELECTRIC -> renderElectricStorm(guiGraphics, font, current, screenW, screenH, t, durationSec, progress);
                case COSMIC -> renderCosmicFullScreen(guiGraphics, font, current, screenW, screenH, t, durationSec, progress);
                default -> {
                }
            }
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    // ==================== EMERALD (10 Compact Top-Center HUD Toast Variations) ====================

    private static void renderEmeraldToast(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase current,
            int screenW,
            float t,
            float durationSec,
            float progress
    ) {
        FlexShowcaseVariants.Spec spec = current.spec;
        int v = spec.index();

        float enterT = Mth.clamp(t / 0.24F, 0.0F, 1.0F);
        float exitDuration = 0.36F;
        float exitStart = Math.max(0.45F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;

        float fadeIn = Mth.clamp(t / 0.16F, 0.0F, 1.0F);
        float fadeOut = 1.0F - exitT * exitT;
        float masterAlpha = fadeIn * fadeOut;

        float slideY = Mth.lerp(easeOutCubic(enterT), -18.0F, 22.0F) - exitT * exitT * 10.0F;
        float cx = screenW * 0.5F;

        int textW = Math.max(current.senderWidth, current.itemNameWidth);
        float iconBox = 30.0F;
        float contentW = iconBox + 8.0F + textW;
        float solidHalfW = Math.max(54.0F, contentW * 0.5F + 10.0F);
        float pillH = 30.0F;
        float pillTop = slideY;
        float pillCenterY = pillTop + pillH * 0.5F;

        float contentLeft = cx - contentW * 0.5F;
        float iconCx = contentLeft + iconBox * 0.5F;
        float iconCy = pillCenterY;
        float textX = contentLeft + iconBox + 8.0F;

        SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) ->
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillTop, pillTop + pillH, solidHalfW, 28.0F, BACKDROP_Z, spec.bgTintRgb(), (int) (172 * masterAlpha)
                )
        );

        float pulse = 0.5F + 0.5F * Mth.sin(t * 5.2F);
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            // Top & bottom glowing accent rails
            SmoothVfxRenderer.addHorizontallyFeatheredBar(
                    b, pose, cx, pillTop - 0.5F, pillTop + 1.0F, solidHalfW * 0.80F, 26.0F, BACKDROP_Z, spec.accentRgb(), (int) ((150 + 55 * pulse) * masterAlpha)
            );
            SmoothVfxRenderer.addHorizontallyFeatheredBar(
                    b, pose, cx, pillTop + pillH - 1.0F, pillTop + pillH + 0.5F, solidHalfW * 0.60F, 24.0F, BACKDROP_Z, spec.secondaryRgb(), (int) ((120 + (v == 9 ? 55 * pulse : 0)) * masterAlpha)
            );

            // Base jewel glow behind icon
            SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, 24.0F, 20.0F, spec.outerRgb(), (int) ((95 + 35 * pulse) * masterAlpha), 24);
            SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, 14.0F, 13.0F, spec.coreRgb(), (int) ((82 + 35 * pulse) * masterAlpha), 18);

            // Variant-specific backdrop choreography
            if (spec.rayCount() > 0 && v != 8) {
                float baseA = t * spec.raySpeed();
                for (int i = 0; i < spec.rayCount(); i++) {
                    float angle = baseA + i * (Mth.TWO_PI / spec.rayCount());
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, iconCx, iconCy, BACKDROP_Z, angle, 26.0F * spec.rayLengthScale(), 0.22F, spec.midRgb(), (int) (85 * masterAlpha));
                }
            }
            if (v == 8) {
                // Malachite Crest: vertical light pillar behind icon
                SmoothVfxRenderer.addVerticalGradient(b, pose, iconCx - 7.0F, pillTop - 10.0F, iconCx + 7.0F, iconCy, BACKDROP_Z, spec.accentRgb(), 0, (int) (115 * masterAlpha));
                SmoothVfxRenderer.addVerticalGradient(b, pose, iconCx - 7.0F, iconCy, iconCx + 7.0F, pillTop + pillH + 10.0F, BACKDROP_Z, spec.accentRgb(), (int) (115 * masterAlpha), 0);
            }
            if (spec.ringCount() > 0) {
                for (int r = 0; r < spec.ringCount(); r++) {
                    float delay = r * 0.16F;
                    if (progress > delay && progress < delay + 0.52F) {
                        float rp = (progress - delay) / 0.52F;
                        float radius = Mth.lerp(easeOutQuad(rp), 7.0F, 27.0F);
                        SmoothVfxRenderer.addSmoothRing(b, pose, iconCx, iconCy, BACKDROP_Z, radius, 2.2F, 4.0F, spec.coreRgb(), (int) (155 * (1.0F - rp) * masterAlpha), 28);
                    }
                }
            }
            if (v == 1) {
                // Jade Mist: twin outward sheen waves from center
                if (t > 0.14F && t < 0.78F) {
                    float sp = (t - 0.14F) / 0.64F;
                    float dx = Mth.lerp(sp, 2.0F, solidHalfW + 14.0F);
                    int sa = (int) (130 * Mth.sin(sp * Mth.PI) * masterAlpha);
                    SmoothVfxRenderer.addGlowingSegment(b, pose, cx - dx, pillTop + 2.0F, cx - dx, pillTop + pillH - 2.0F, BACKDROP_Z, 3.0F, spec.coreRgb(), sa);
                    SmoothVfxRenderer.addGlowingSegment(b, pose, cx + dx, pillTop + 2.0F, cx + dx, pillTop + pillH - 2.0F, BACKDROP_Z, 3.0F, spec.coreRgb(), sa);
                }
            } else if (v == 7) {
                // Beryl Gleam: rapid double diagonal sheen sweeps
                for (int s = 0; s < 2; s++) {
                    float start = 0.14F + s * 0.34F;
                    if (t > start && t < start + 0.42F) {
                        float sp = (t - start) / 0.42F;
                        float sx = Mth.lerp(sp, cx - solidHalfW - 12.0F, cx + solidHalfW + 12.0F);
                        int sa = (int) (135 * Mth.sin(sp * Mth.PI) * masterAlpha);
                        SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 6.0F, pillTop + 1.0F, sx + 6.0F, pillTop + pillH - 1.0F, BACKDROP_Z, 3.0F, spec.coreRgb(), sa);
                    }
                }
            } else if (t > 0.18F && t < 0.76F) {
                float sp = (t - 0.18F) / 0.58F;
                float sx = Mth.lerp(sp, cx - solidHalfW - 14.0F, cx + solidHalfW + 14.0F);
                int sa = (int) (120 * Mth.sin(sp * Mth.PI) * masterAlpha);
                SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 6.0F, pillTop + 1.0F, sx + 6.0F, pillTop + pillH - 1.0F, BACKDROP_Z, 3.2F, spec.coreRgb(), sa);
            }
        });

        float itemExitScale = computeItemExitScale(exitT);
        float itemScale = 1.55F * easeOutBack(enterT) * (1.0F + 0.03F * Mth.sin(t * 5.0F)) * itemExitScale;
        if (fadeIn > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, iconCx, iconCy, itemScale);
        }

        float exitBurst = computeExitBurstAlpha(exitT);
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            switch (v) {
                case 1 -> {
                    // Rising jade mist motes
                    for (int i = 0; i < 9; i++) {
                        float life = (t * 0.85F + i * 0.11F) % 1.0F;
                        float px = cx + (((i - 4) / 4.5F) * solidHalfW) + Mth.sin(t * 5.0F + i) * 3.0F;
                        float py = Mth.lerp(life, pillTop + pillH, pillTop - 8.0F);
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 2.2F, 2.8F, spec.sparkRgb(), (int) (175 * (1.0F - life) * masterAlpha), 10);
                    }
                }
                case 2 -> {
                    // Corner prism diamond flashes
                    for (int i = 0; i < 4; i++) {
                        float tw = 0.5F + 0.5F * Mth.sin(t * 7.5F + i * 1.57F);
                        float sx = cx + ((i & 1) == 0 ? -solidHalfW * 0.88F : solidHalfW * 0.88F);
                        float sy = (i < 2) ? pillTop + 1.5F : pillTop + pillH - 1.5F;
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.5F + 3.8F * tw, spec.sparkRgb(), (int) ((110 + 140 * tw) * masterAlpha));
                    }
                }
                case 3 -> {
                    // Figure-8 Lissajous aurora sparkles across ribbon
                    for (int i = 0; i < 6; i++) {
                        float ph = t * 2.2F + i * (Mth.TWO_PI / 6.0F);
                        float sx = cx + Mth.sin(ph) * (solidHalfW * 0.86F);
                        float sy = pillCenterY + Mth.sin(ph * 2.0F) * (pillH * 0.42F);
                        int rgb = (i % 2 == 0) ? spec.accentRgb() : spec.secondaryRgb();
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 3.0F, rgb, (int) (210 * masterAlpha));
                    }
                }
                case 6 -> {
                    // Forest Dew: gentle falling luminous dewdrops
                    for (int i = 0; i < 10; i++) {
                        float life = (t * 0.72F + i * 0.10F) % 1.0F;
                        float px = cx + (((i - 4.5F) / 5.0F) * solidHalfW);
                        float py = Mth.lerp(life, pillTop - 6.0F, pillTop + pillH + 6.0F);
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 1.8F, 3.2F, spec.sparkRgb(), (int) (190 * Mth.sin(life * Mth.PI) * masterAlpha), 10);
                    }
                }
                case 9 -> {
                    // Spring Nova: arrival star burst outward from icon
                    if (progress < 0.60F) {
                        float bp = progress / 0.60F;
                        for (int i = 0; i < 10; i++) {
                            float a = i * (Mth.TWO_PI / 10.0F) + 0.2F;
                            float dist = Mth.lerp(easeOutQuad(bp), 6.0F, 34.0F);
                            SmoothVfxRenderer.addSoftStar(b, pose, iconCx + Mth.cos(a) * dist, iconCy + Mth.sin(a) * (dist * 0.72F), FOREGROUND_Z, 3.8F * (1.0F - bp * 0.4F), spec.sparkRgb(), (int) (230 * (1.0F - bp) * masterAlpha));
                        }
                    }
                }
                default -> {
                    // Classic / Viridian / Crystal / Beryl / Malachite orbiting jewel stars
                    for (int i = 0; i < 6; i++) {
                        float angle = t * (v == 8 ? -1.8F : 1.6F) + i * (Mth.TWO_PI / 6.0F);
                        float twinkle = 0.5F + 0.5F * Mth.sin(t * 6.5F + i * 1.7F);
                        float sx = iconCx + Mth.cos(angle) * 16.5F;
                        float sy = iconCy + Mth.sin(angle) * 12.5F;
                        int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.secondaryRgb();
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.2F + 2.3F * twinkle, rgb, (int) ((110 + 130 * twinkle) * masterAlpha));
                    }
                }
            }
            if (exitBurst > 0.01F) {
                SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, FOREGROUND_Z, 22.0F, 22.0F, spec.coreRgb(), (int) (185 * exitBurst), 20);
                SmoothVfxRenderer.addSoftStar(b, pose, iconCx, iconCy, FOREGROUND_Z, 12.0F * exitBurst, 0xFFFFFF, (int) (220 * exitBurst));
            }
        });

        int textAlpha = Mth.clamp((int) (255 * masterAlpha), 0, 255);
        if (textAlpha > 12) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z + 2.0F);
            guiGraphics.drawString(font, current.senderLine, Math.round(textX), Math.round(pillTop + 5.0F), withAlpha(spec.accentRgb(), textAlpha), true);
            guiGraphics.drawString(font, current.itemName, Math.round(textX), Math.round(pillTop + 17.0F), withAlpha(0xFFFFFF, textAlpha), true);
            guiGraphics.pose().popPose();
        }
    }

    // ==================== GOLDEN (10 Upper-Center Radiant Medallion Variations) ====================

    private static void renderGoldenMedallion(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase current,
            int screenW,
            int screenH,
            float t,
            float durationSec,
            float progress
    ) {
        FlexShowcaseVariants.Spec spec = current.spec;
        int v = spec.index();

        float enterT = Mth.clamp(t / 0.26F, 0.0F, 1.0F);
        float exitDuration = 0.40F;
        float exitStart = Math.max(0.45F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;

        float fadeIn = Mth.clamp(t / 0.16F, 0.0F, 1.0F);
        float fadeOut = 1.0F - exitT * exitT;
        float masterAlpha = fadeIn * fadeOut;

        float cx = screenW * 0.5F;
        float cy = Math.max(52.0F, screenH * 0.23F) - exitT * 8.0F;

        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            // Sunburst Flare arrival flash (variant 2)
            if (v == 2 && t < 0.24F) {
                float fl = 1.0F - (t / 0.24F);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 115.0F, 95.0F, spec.coreRgb(), (int) (175 * fl * fl), 28);
            }

            // Dawn Crest wide horizontal horizon flare (variant 9)
            if (v == 9) {
                float flareW = Math.min(screenW * 0.34F, 160.0F);
                SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, cy - 4.0F, cy + 4.0F, flareW * 0.35F, flareW * 0.65F, BACKDROP_Z, spec.accentRgb(), (int) (115 * masterAlpha));
                SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, cy - 1.5F, cy + 1.5F, flareW * 0.25F, flareW * 0.55F, BACKDROP_Z, spec.coreRgb(), (int) (140 * masterAlpha));
            }

            // Rays per variant
            float rayLen = 78.0F * spec.rayLengthScale();
            if (v == 1) {
                // Imperial Halo: 6+6 counter-rotating fine rays
                for (int i = 0; i < 6; i++) {
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, t * spec.raySpeed() + i * (Mth.TWO_PI / 6.0F), rayLen, 0.11F, spec.accentRgb(), (int) (85 * masterAlpha));
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, -t * spec.raySpeed() * 0.8F + i * (Mth.TWO_PI / 6.0F) + 0.52F, rayLen * 0.82F, 0.09F, spec.secondaryRgb(), (int) (78 * masterAlpha));
                }
            } else if (v == 5) {
                // Celestial Aureole: crisp 4-point cathedral cross + 4 diagonal accent rays
                for (int i = 0; i < 4; i++) {
                    float a = i * Mth.HALF_PI + Mth.sin(t * 1.4F) * 0.05F;
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, a, rayLen * 1.12F, 0.085F, spec.coreRgb(), (int) (125 * masterAlpha));
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, a + Mth.HALF_PI * 0.5F, rayLen * 0.68F, 0.11F, spec.accentRgb(), (int) (75 * masterAlpha));
                }
            } else {
                float baseAngle = t * spec.raySpeed();
                for (int i = 0; i < spec.rayCount(); i++) {
                    float angle = baseAngle + i * (Mth.TWO_PI / spec.rayCount());
                    float breath = (v == 4) ? (0.85F + 0.18F * Mth.sin(t * 5.0F + i)) : 1.0F;
                    int rgb = (i % 2 == 0) ? spec.accentRgb() : spec.secondaryRgb();
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, rayLen * breath, 0.14F, rgb, (int) (84 * masterAlpha));
                }
            }

            // Gilded Eclipse continuous halo ring (variant 3)
            if (v == 3) {
                float pulseR = 36.0F + 2.5F * Mth.sin(t * 4.5F);
                SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, pulseR, 3.0F, 6.5F, spec.accentRgb(), (int) (170 * masterAlpha), 40);
                SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, pulseR, 1.2F, 2.5F, 0xFFFFFF, (int) (145 * masterAlpha), 40);
            }

            // Expanding rings
            for (int r = 0; r < spec.ringCount(); r++) {
                float delay = r * 0.14F;
                if (progress > delay && progress < delay + 0.46F) {
                    float rp = (progress - delay) / 0.46F;
                    float radius = Mth.lerp(easeOutQuad(rp), 14.0F, 84.0F + r * 14.0F);
                    int rgb = (r == 0) ? spec.secondaryRgb() : spec.accentRgb();
                    SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, radius, 4.5F, 9.0F, rgb, (int) (148 * (1.0F - rp) * masterAlpha), 36);
                }
            }

            float pulse = 0.5F + 0.5F * Mth.sin(t * 4.5F);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 64.0F, 58.0F, spec.outerRgb(), (int) ((78 + 26 * pulse) * masterAlpha), 32);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 42.0F, 40.0F, spec.midRgb(), (int) ((105 + 35 * pulse) * masterAlpha), 28);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 22.0F, 22.0F, spec.coreRgb(), (int) ((105 + 40 * pulse) * masterAlpha), 22);
        });

        float responsiveCap = Math.min(screenW, screenH) / 62.0F;
        float baseScale = Math.min(3.1F, Math.max(2.3F, responsiveCap));
        float itemExitScale = computeItemExitScale(exitT);
        float itemScale = baseScale * easeOutBack(enterT) * (1.0F + 0.045F * Mth.sin(t * 4.4F)) * itemExitScale;
        float bobY = Mth.sin(t * 4.8F) * 2.0F;

        if (fadeIn > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, cx, cy + bobY, itemScale);
        }

        float exitBurst = computeExitBurstAlpha(exitT);
        float nominalSize = 16.0F * baseScale;
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            // Diagonal glint sweep (double on Pharaoh Radiance variant 8)
            int sweeps = (v == 8) ? 2 : 1;
            for (int s = 0; s < sweeps; s++) {
                float sweepCycle = (t * 0.85F + s * 0.45F) % 1.0F;
                if (sweepCycle < 0.30F && itemExitScale > 0.4F) {
                    float sp = sweepCycle / 0.30F;
                    float sx = cx + Mth.lerp(sp, -nominalSize * 0.55F, nominalSize * 0.55F);
                    SmoothVfxRenderer.addGlowingSegment(
                            b, pose,
                            sx - 5.0F, cy + bobY - nominalSize * 0.45F,
                            sx + 5.0F, cy + bobY + nominalSize * 0.45F,
                            FOREGROUND_Z, 2.4F, spec.coreRgb(), (int) (175 * masterAlpha)
                    );
                }
            }

            switch (v) {
                case 2 -> {
                    // Sunburst Flare: radial outward stardust spray
                    for (int i = 0; i < 18; i++) {
                        int seed = hash(i * 67 + 13);
                        float life = (t * 0.85F + ((seed & 255) / 255.0F)) % 1.0F;
                        float a = ((seed >>> 8) & 255) / 255.0F * Mth.TWO_PI;
                        float d = Mth.lerp(easeOutQuad(life), nominalSize * 0.35F, nominalSize * 1.85F);
                        SmoothVfxRenderer.addSoftStar(b, pose, cx + Mth.cos(a) * d, cy + bobY + Mth.sin(a) * (d * 0.75F), FOREGROUND_Z, 3.6F * (1.0F - life * 0.5F), spec.sparkRgb(), (int) (230 * (1.0F - life) * masterAlpha));
                    }
                }
                case 4, 9 -> {
                    // Amber Blossom / Dawn Crest: rising warm golden motes
                    for (int i = 0; i < 16; i++) {
                        int seed = hash(i * 59 + 23);
                        float life = (t * 0.68F + ((seed & 255) / 255.0F)) % 1.0F;
                        float px = cx + ((((seed >>> 8) & 255) / 127.5F) - 1.0F) * nominalSize * 1.45F + Mth.sin(t * 4.5F + i) * 6.0F;
                        float py = Mth.lerp(life, cy + bobY + nominalSize * 0.65F, cy + bobY - nominalSize * 1.15F);
                        int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.secondaryRgb();
                        SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 2.6F + 2.4F * (1.0F - life), rgb, (int) (220 * Mth.sin(life * Mth.PI) * masterAlpha));
                    }
                }
                case 6 -> {
                    // Midas Cascade: shimmering downward shower of golden sparks
                    for (int i = 0; i < 18; i++) {
                        int seed = hash(i * 83 + 5);
                        float life = (t * 0.72F + ((seed & 255) / 255.0F)) % 1.0F;
                        float px = cx + ((((seed >>> 8) & 255) / 127.5F) - 1.0F) * nominalSize * 1.50F;
                        float py = Mth.lerp(life, cy + bobY - nominalSize * 0.95F, cy + bobY + nominalSize * 0.95F);
                        int rgb = (i % 3 == 0) ? 0xFFFFFF : spec.sparkRgb();
                        SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 2.5F + 2.2F * (1.0F - life), rgb, (int) (225 * Mth.sin(life * Mth.PI) * masterAlpha));
                    }
                }
                case 7 -> {
                    // Champagne Prism: double tilted elliptical starlight orbits
                    float rx = nominalSize * 0.90F;
                    float ry = nominalSize * 0.34F;
                    for (int i = 0; i < 8; i++) {
                        float a1 = t * 2.2F + i * (Mth.TWO_PI / 8.0F);
                        float ox1 = Mth.cos(a1) * rx;
                        float oy1 = Mth.sin(a1) * ry;
                        SmoothVfxRenderer.addSoftStar(b, pose, cx + ox1 * 0.92F - oy1 * 0.38F, cy + bobY + ox1 * 0.38F + oy1 * 0.92F, FOREGROUND_Z, 4.2F, spec.accentRgb(), (int) (225 * masterAlpha));

                        float a2 = -t * 1.9F + i * (Mth.TWO_PI / 8.0F);
                        float ox2 = Mth.cos(a2) * rx;
                        float oy2 = Mth.sin(a2) * ry;
                        SmoothVfxRenderer.addSoftStar(b, pose, cx + ox2 * 0.92F + oy2 * 0.38F, cy + bobY - ox2 * 0.38F + oy2 * 0.92F, FOREGROUND_Z, 3.8F, spec.secondaryRgb(), (int) (215 * masterAlpha));
                    }
                }
                default -> {
                    // Orbiting twinkling golden stars
                    for (int i = 0; i < 14; i++) {
                        int seed = hash(i * 61 + 17);
                        float angle = t * (i < 6 ? 1.55F : -0.9F) + i * (Mth.TWO_PI / 14.0F);
                        float orbitR = (i < 6 ? nominalSize * 0.68F : nominalSize * (0.85F + ((seed & 31) / 31.0F) * 0.55F));
                        float sx = cx + Mth.cos(angle) * orbitR;
                        float sy = cy + bobY + Mth.sin(angle) * (orbitR * 0.72F);
                        float twinkle = 0.5F + 0.5F * Mth.sin(t * (5.5F + (i % 4)) + i * 1.4F);
                        int rgb = (i % 3 == 0) ? 0xFFFFFF : ((i % 2 == 0) ? spec.sparkRgb() : spec.accentRgb());
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.4F + 3.0F * twinkle, rgb, (int) ((115 + 135 * twinkle) * masterAlpha));
                    }
                }
            }

            if (exitBurst > 0.01F) {
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy + bobY, FOREGROUND_Z, 38.0F, 38.0F, spec.secondaryRgb(), (int) (195 * exitBurst), 24);
                SmoothVfxRenderer.addSoftStar(b, pose, cx, cy + bobY, FOREGROUND_Z, 18.0F * exitBurst, 0xFFFFFF, (int) (235 * exitBurst));
            }
        });

        renderBanner(guiGraphics, font, current, cx, cy + nominalSize * 0.5F + 10.0F, t, masterAlpha);
    }

    // ==================== FLAME (10 Elevated-Center Inferno Crest Variations) ====================

    private static void renderFlameCrest(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase current,
            int screenW,
            int screenH,
            float t,
            float durationSec,
            float progress
    ) {
        FlexShowcaseVariants.Spec spec = current.spec;
        int v = spec.index();

        float enterT = Mth.clamp(t / 0.26F, 0.0F, 1.0F);
        float exitDuration = 0.42F;
        float exitStart = Math.max(0.45F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;

        float fadeIn = Mth.clamp(t / 0.16F, 0.0F, 1.0F);
        float fadeOut = 1.0F - exitT * exitT;
        float masterAlpha = fadeIn * fadeOut;

        float cx = screenW * 0.5F;
        float cy = Math.max(62.0F, screenH * 0.28F) - exitT * 9.0F;

        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            // Subtle warm bottom rim haze matching the variant's fire color (e.g. Soul Fire cyan on v=3!)
            SmoothVfxRenderer.addVerticalGradient(b, pose, 0, screenH - 38.0F, screenW, screenH, BACKDROP_Z, spec.midRgb(), 0, (int) (46 * masterAlpha));

            // Superheated Core arrival heat flash (variant 9)
            if (v == 9 && t < 0.22F) {
                float fl = 1.0F - (t / 0.22F);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 145.0F, 125.0F, spec.coreRgb(), (int) (185 * fl * fl), 32);
            }

            // Phoenix Plume sweeping symmetrical flame wings left & right (variant 5)
            if (v == 5) {
                float flap = Mth.sin(t * 6.0F) * 0.08F;
                for (int side = -1; side <= 1; side += 2) {
                    float baseDir = (side < 0) ? Mth.PI : 0.0F;
                    for (int feather = 0; feather < 4; feather++) {
                        float spread = (feather - 1.5F) * 0.22F + flap * side;
                        float angle = baseDir + spread * side - 0.18F * side;
                        float len = 148.0F - feather * 14.0F;
                        int rgb = (feather % 2 == 0) ? spec.midRgb() : spec.accentRgb();
                        SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, len, 0.14F, rgb, (int) (108 * masterAlpha));
                    }
                }
            }

            // Dynamic flame rays
            float baseAngle = t * spec.raySpeed();
            for (int i = 0; i < spec.rayCount(); i++) {
                float angle = baseAngle + i * (Mth.TWO_PI / spec.rayCount());
                float lenPulse = (104.0F + 14.0F * Mth.sin(t * 9.0F + i * 1.3F)) * spec.rayLengthScale();
                int rgb = (i % 2 == 0) ? spec.midRgb() : spec.accentRgb();
                SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, lenPulse, 0.145F, rgb, (int) (88 * masterAlpha));
            }

            // Localized heatwave rings
            for (int r = 0; r < spec.ringCount(); r++) {
                float delay = r * 0.12F;
                if (progress > delay && progress < delay + 0.46F) {
                    float rp = (progress - delay) / 0.46F;
                    float radius = Mth.lerp(easeOutQuad(rp), 16.0F, 118.0F + r * 14.0F);
                    int rgb = (r == 0) ? spec.accentRgb() : spec.midRgb();
                    SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, radius, 5.5F, 11.0F, rgb, (int) (155 * (1.0F - rp) * masterAlpha), 42);
                }
            }

            float flicker = 0.5F + 0.5F * Mth.sin(t * 13.0F);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 94.0F, 86.0F, spec.outerRgb(), (int) ((82 + 28 * flicker) * masterAlpha), 36);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 66.0F, 62.0F, spec.midRgb(), (int) ((112 + 38 * flicker) * masterAlpha), 32);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 42.0F, 40.0F, spec.accentRgb(), (int) ((110 + 42 * flicker) * masterAlpha), 28);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 24.0F, 24.0F, spec.coreRgb(), (int) ((100 + 40 * flicker) * masterAlpha), 24);
        });

        float responsiveCap = Math.min(screenW, screenH) / 52.0F;
        float baseScale = Math.min(3.8F, Math.max(2.7F, responsiveCap));
        float itemExitScale = computeItemExitScale(exitT);
        float itemScale = baseScale * easeOutBack(enterT) * (1.0F + 0.045F * Mth.sin(t * 10.0F)) * itemExitScale;
        float bobY = Mth.sin(t * 8.5F) * 2.2F;

        if (fadeIn > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, cx, cy + bobY, itemScale);
        }

        float nominalItemSize = 16.0F * baseScale;
        float exitBurst = computeExitBurstAlpha(exitT);

        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            switch (v) {
                case 1 -> {
                    // Solar Forge: radial anvil-spark shower bursting outward with gravity arc
                    for (int i = 0; i < 26; i++) {
                        int seed = hash(i * 89 + 7);
                        float life = (t * 0.92F + ((seed & 255) / 255.0F)) % 1.0F;
                        float a = (((seed >>> 8) & 255) / 255.0F) * Mth.TWO_PI;
                        float spd = 65.0F + (((seed >>> 16) & 63) / 63.0F) * 55.0F;
                        float px = cx + Mth.cos(a) * spd * life;
                        float py = cy + bobY + Mth.sin(a) * (spd * 0.72F) * life + 38.0F * life * life;
                        int rgb = life < 0.4F ? spec.coreRgb() : spec.midRgb();
                        int pAlpha = (int) (230 * (1.0F - life) * masterAlpha);
                        SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 3.6F * (1.0F - life * 0.4F), rgb, pAlpha);
                    }
                }
                case 2, 6 -> {
                    // Crimson Blaze / Wildfire Spiral: spiraling helical fire vortex around the crest
                    for (int i = 0; i < 24; i++) {
                        float life = (t * 0.80F + i / 24.0F) % 1.0F;
                        float arm = (i % 2 == 0) ? 0.0F : Mth.PI;
                        float angle = arm + life * 4.8F + t * (v == 6 ? 2.4F : -2.0F);
                        float dist = Mth.lerp(life, nominalItemSize * 0.35F, nominalItemSize * 1.85F);
                        float px = cx + Mth.cos(angle) * dist;
                        float py = cy + bobY + Mth.sin(angle) * (dist * 0.75F) - life * 24.0F;
                        int rgb = life < 0.35F ? spec.coreRgb() : (life < 0.70F ? spec.midRgb() : spec.outerRgb());
                        int pAlpha = (int) (225 * (1.0F - life * life) * masterAlpha);
                        float r = 2.6F + (1.0F - life) * 3.0F;
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, r, r, rgb, pAlpha, 12);
                    }
                }
                case 7 -> {
                    // Cinder Storm: high-speed wind-swept diagonal ember streaks
                    for (int i = 0; i < 22; i++) {
                        int seed = hash(i * 101 + 3);
                        float life = (t * (1.05F + ((seed & 31) / 31.0F) * 0.6F) + ((seed >>> 5) & 255) / 255.0F) % 1.0F;
                        float yOff = ((((seed >>> 13) & 255) / 127.5F) - 1.0F) * nominalItemSize * 1.15F;
                        float px = cx + Mth.lerp(life, -nominalItemSize * 2.1F, nominalItemSize * 2.1F);
                        float py = cy + bobY + yOff - life * 28.0F;
                        int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.midRgb();
                        int pAlpha = (int) (220 * Mth.sin(life * Mth.PI) * masterAlpha);
                        SmoothVfxRenderer.addGlowingSegment(b, pose, px - 10.0F, py + 2.5F, px + 4.0F, py - 1.0F, FOREGROUND_Z, 1.8F, rgb, pAlpha);
                    }
                }
                default -> {
                    // Rising embers (Soulfire wisps, Magma droplets, Phoenix feathers, Dragonfire stars, Inferno embers)
                    for (int i = 0; i < 24; i++) {
                        int seed = hash(i * 73 + 11);
                        float speed = 0.58F + ((seed & 63) / 63.0F) * 0.65F;
                        float life = (t * speed + ((seed >>> 6) & 255) / 255.0F) % 1.0F;
                        float spread = (i < 14) ? nominalItemSize * 0.92F : nominalItemSize * 1.65F;
                        float baseX = cx + ((((seed >>> 14) & 255) / 127.5F) - 1.0F) * spread;
                        float swayAmp = (v == 3) ? 13.0F : 8.0F;
                        float px = baseX + Mth.sin(t * 7.0F + i * 1.3F) * swayAmp;
                        float startY = cy + bobY + nominalItemSize * 0.62F;
                        float endY = cy + bobY - nominalItemSize * (1.15F + (i % 3) * 0.25F);
                        float py = Mth.lerp(life, startY, endY);

                        int rgb = life < 0.35F ? spec.coreRgb() : (life < 0.72F ? spec.midRgb() : spec.outerRgb());
                        int pAlpha = (int) (220 * (1.0F - life * life) * masterAlpha);
                        float radius = (v == 4 ? 3.2F : 2.4F) + (1.0F - life) * 2.8F;
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, radius, radius * 1.5F, rgb, pAlpha, 12);
                        if (v == 8 || i % 4 == 0) {
                            SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 2.2F + (1.0F - life) * 2.5F, spec.sparkRgb(), pAlpha);
                        }
                    }
                }
            }

            if (exitBurst > 0.01F) {
                float burstR = nominalItemSize * (0.58F + 0.36F * exitT);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy + bobY, FOREGROUND_Z, burstR, burstR, spec.coreRgb(), (int) (205 * exitBurst), 26);
                SmoothVfxRenderer.addSoftStar(b, pose, cx, cy + bobY, FOREGROUND_Z, nominalItemSize * 0.40F * exitBurst, 0xFFFFFF, (int) (240 * exitBurst));
            }
        });

        renderBanner(guiGraphics, font, current, cx, cy + nominalItemSize * 0.5F + 12.0F, t, masterAlpha);
    }

    // ==================== ELECTRIC (10 Near-Center High-Voltage Storm Variations) ====================

    private static void renderElectricStorm(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase current,
            int screenW,
            int screenH,
            float t,
            float durationSec,
            float progress
    ) {
        FlexShowcaseVariants.Spec spec = current.spec;
        int v = spec.index();

        float enterT = Mth.clamp(t / 0.26F, 0.0F, 1.0F);
        float exitDuration = 0.44F;
        float exitStart = Math.max(0.45F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;

        float fadeIn = Mth.clamp(t / 0.16F, 0.0F, 1.0F);
        float fadeOut = 1.0F - exitT * exitT;
        float masterAlpha = fadeIn * fadeOut;

        float shakeX = 0.0F;
        float shakeY = 0.0F;
        if (t < 0.24F) {
            float decay = 1.0F - (t / 0.24F);
            int step = (int) (t * 45.0F);
            shakeX = ((hash(step * 17) & 1) == 0 ? 1 : -1) * 2.2F * decay;
            shakeY = ((hash(step * 31 + 5) & 1) == 0 ? 1 : -1) * 1.6F * decay;
        }

        float cx = screenW * 0.5F + shakeX;
        float cy = Math.max(72.0F, screenH * 0.34F) - exitT * 9.0F + shakeY;

        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            // Subtle luminous electric edge charge (no dark full-screen dim)
            SmoothVfxRenderer.addSmoothEdgeVignette(b, pose, screenW, screenH, BACKDROP_Z, 26.0F, spec.midRgb(), (int) (52 * masterAlpha));

            // Initial flash (twin flash on Thunderhead variant 7)
            if (t < 0.18F) {
                float flash = 1.0F - (t / 0.18F);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, Math.min(screenW, screenH) * 0.62F, Math.min(screenW, screenH) * 0.52F, spec.coreRgb(), (int) (145 * flash * flash), 32);
            } else if (v == 7 && t > 0.36F && t < 0.52F) {
                float flash = 1.0F - ((t - 0.36F) / 0.16F);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, Math.min(screenW, screenH) * 0.55F, Math.min(screenW, screenH) * 0.45F, spec.accentRgb(), (int) (135 * flash * flash), 28);
            }

            // Cyber Pulse wide horizontal neon plasma slash (variant 6)
            if (v == 6) {
                float slashW = Math.min(screenW * 0.46F, 240.0F);
                float slashPulse = 0.7F + 0.3F * Mth.sin(t * 16.0F);
                SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, cy - 6.0F, cy + 6.0F, slashW * 0.35F, slashW * 0.65F, BACKDROP_Z, spec.midRgb(), (int) (125 * slashPulse * masterAlpha));
                SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, cy - 2.0F, cy + 2.0F, slashW * 0.25F, slashW * 0.55F, BACKDROP_Z, 0xFFFFFF, (int) (165 * slashPulse * masterAlpha));
            }

            // Tesla Coil / Arc Reactor continuous glowing plasma rings (variants 1 & 4)
            if (v == 1 || v == 4) {
                float r1 = 56.0F + 4.0F * Mth.sin(t * 10.0F);
                float r2 = 82.0F - 4.0F * Mth.sin(t * 8.0F);
                SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, r1, 3.0F, 6.0F, spec.accentRgb(), (int) (155 * masterAlpha), 44);
                SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, r2, 2.5F, 5.0F, spec.secondaryRgb(), (int) (115 * masterAlpha), 44);
            }

            // Counter-rotating electric rays
            int halfRays = Math.max(4, spec.rayCount() / 2);
            float rayLen = 168.0F * spec.rayLengthScale();
            float a1 = -t * spec.raySpeed();
            for (int i = 0; i < halfRays; i++) {
                float angle = a1 + i * (Mth.TWO_PI / halfRays);
                SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, rayLen, 0.11F, spec.midRgb(), (int) (96 * masterAlpha));
            }
            float a2 = t * spec.raySpeed() * 0.75F + 0.52F;
            for (int i = 0; i < halfRays; i++) {
                float angle = a2 + i * (Mth.TWO_PI / halfRays);
                SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, rayLen * 0.80F, 0.08F, spec.secondaryRgb(), (int) (90 * masterAlpha));
            }

            // Expanding plasma shockwaves
            float maxRingR = Math.min(screenW, screenH) * 0.44F;
            for (int r = 0; r < spec.ringCount(); r++) {
                float delay = r * 0.11F;
                if (progress > delay && progress < delay + 0.48F) {
                    float rp = (progress - delay) / 0.48F;
                    float radius = Mth.lerp(easeOutQuad(rp), 18.0F, maxRingR);
                    int rgb = (r == 0) ? spec.coreRgb() : spec.midRgb();
                    SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, radius, 7.0F, 14.0F, rgb, (int) (175 * (1.0F - rp) * masterAlpha), 48);
                }
            }

            float zapPulse = 0.5F + 0.5F * Mth.sin(t * 20.0F);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 128.0F, 114.0F, spec.outerRgb(), (int) ((95 + 36 * zapPulse) * masterAlpha), 36);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 86.0F, 80.0F, spec.midRgb(), (int) ((125 + 45 * zapPulse) * masterAlpha), 32);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 50.0F, 48.0F, spec.accentRgb(), (int) ((125 + 50 * zapPulse) * masterAlpha), 28);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 28.0F, 28.0F, spec.coreRgb(), (int) ((125 + 55 * zapPulse) * masterAlpha), 24);
        });

        float responsiveCap = Math.min(screenW, screenH) / 46.0F;
        float baseScale = Math.min(4.7F, Math.max(3.1F, responsiveCap));
        float itemExitScale = computeItemExitScale(exitT);
        float itemScale = baseScale * easeOutBack(enterT) * (1.0F + 0.05F * Mth.sin(t * 14.0F)) * itemExitScale;
        float bobY = t < 0.28F ? Mth.sin(t * 48.0F) * 2.0F : Mth.sin(t * 6.0F) * 1.6F;

        if (fadeIn > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, cx, cy + bobY, itemScale);
        }

        float nominalItemSize = 16.0F * baseScale;
        float exitBurst = computeExitBurstAlpha(exitT);

        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            int frame = (int) (t * 16.0F);
            int haloRgb = spec.midRgb();
            int midRgb = spec.accentRgb();

            if (v == 2) {
                // Stormbreaker: 3 dramatic overhead downward lightning strikes crashing from top edge!
                for (int k = 0; k < 3; k++) {
                    int seed = hash(frame * 199 + k * 61);
                    float sx = cx + (k - 1) * 78.0F + ((((seed & 255) / 127.5F) - 1.0F) * 26.0F);
                    float ex = cx + (k - 1) * (nominalItemSize * 0.25F);
                    addNeonBolt(b, pose, sx, 0.0F, ex, cy + bobY, 7, 14.0F, seed, FOREGROUND_Z, haloRgb, midRgb, masterAlpha);
                }
            } else if (v == 5) {
                // Static Overdrive: crackling perimeter chain-lightning ring around the item!
                int nodes = 7;
                float ringR = nominalItemSize * 0.92F;
                for (int k = 0; k < nodes; k++) {
                    float a0 = t * 1.8F + k * (Mth.TWO_PI / nodes);
                    float a1 = t * 1.8F + ((k + 1) % nodes) * (Mth.TWO_PI / nodes);
                    int seed = hash(frame * 151 + k * 41);
                    addNeonBolt(
                            b, pose,
                            cx + Mth.cos(a0) * ringR, cy + bobY + Mth.sin(a0) * (ringR * 0.82F),
                            cx + Mth.cos(a1) * ringR, cy + bobY + Mth.sin(a1) * (ringR * 0.82F),
                            4, 9.0F, seed, FOREGROUND_Z, haloRgb, midRgb, masterAlpha
                    );
                }
            } else {
                // Converging neon lightning arcs (extra dense on Plasma Cascade variant 9)
                int boltCount = (v == 9) ? 6 : 5;
                float outerArcRx = Math.min(screenW * 0.36F, 185.0F);
                float outerArcRy = Math.min(screenH * 0.30F, 130.0F);
                for (int k = 0; k < boltCount; k++) {
                    int seed = hash(frame * 193 + k * 47);
                    float angle = ((seed & 255) / 255.0F) * Mth.TWO_PI;
                    float distFactor = 0.72F + (((seed >>> 8) & 63) / 63.0F) * 0.38F;
                    float sx = cx + Mth.cos(angle) * outerArcRx * distFactor;
                    float sy = cy + bobY + Mth.sin(angle) * outerArcRy * distFactor;
                    float targetAngle = angle + ((((seed >>> 14) & 63) / 31.5F) - 1.0F) * 0.55F;
                    float ex = cx + Mth.cos(targetAngle) * (nominalItemSize * 0.40F);
                    float ey = cy + bobY + Mth.sin(targetAngle) * (nominalItemSize * 0.40F);
                    addNeonBolt(b, pose, sx, sy, ex, ey, 6, 12.5F, seed, FOREGROUND_Z, haloRgb, midRgb, masterAlpha);
                }
            }

            // Magnetic Vortex twin elliptical electric orbital trails (variant 8)
            if (v == 8) {
                float rx = nominalItemSize * 0.96F;
                float ry = nominalItemSize * 0.38F;
                for (int i = 0; i < 10; i++) {
                    float a1 = t * 3.0F + i * (Mth.TWO_PI / 10.0F);
                    float ox1 = Mth.cos(a1) * rx;
                    float oy1 = Mth.sin(a1) * ry;
                    SmoothVfxRenderer.addSoftStar(b, pose, cx + ox1 * 0.90F - oy1 * 0.43F, cy + bobY + ox1 * 0.43F + oy1 * 0.90F, FOREGROUND_Z, 5.2F, spec.accentRgb(), (int) (235 * masterAlpha));

                    float a2 = -t * 2.6F + i * (Mth.TWO_PI / 10.0F);
                    float ox2 = Mth.cos(a2) * rx;
                    float oy2 = Mth.sin(a2) * ry;
                    SmoothVfxRenderer.addSoftStar(b, pose, cx + ox2 * 0.90F + oy2 * 0.43F, cy + bobY - ox2 * 0.43F + oy2 * 0.90F, FOREGROUND_Z, 4.6F, 0xFFFFFF, (int) (225 * masterAlpha));
                }
            }

            // Radial sparks
            float sparkMaxDist = Math.min(screenW, screenH) * 0.38F;
            for (int i = 0; i < 28; i++) {
                int seed = hash(i * 97 + 19);
                float life = (t * (0.90F + ((seed & 31) / 31.0F) * 0.75F) + ((seed >>> 5) & 255) / 255.0F) % 1.0F;
                float angle = ((seed >>> 13) & 255) / 255.0F * Mth.TWO_PI;
                float dist = Mth.lerp(easeOutQuad(life), nominalItemSize * 0.36F, sparkMaxDist);
                float px = cx + Mth.cos(angle) * dist;
                float py = cy + bobY + Mth.sin(angle) * (dist * 0.85F);
                int rgb = (i % 3 == 0) ? 0xFFFFFF : spec.sparkRgb();
                int pAlpha = (int) (225 * (1.0F - life) * masterAlpha);
                SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 3.6F * (1.0F - life * 0.4F), rgb, pAlpha);
            }

            if (exitBurst > 0.01F) {
                float burstR = nominalItemSize * (0.60F + 0.42F * exitT);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy + bobY, FOREGROUND_Z, burstR, burstR, spec.coreRgb(), (int) (215 * exitBurst), 28);
                SmoothVfxRenderer.addSoftStar(b, pose, cx, cy + bobY, FOREGROUND_Z, nominalItemSize * 0.45F * exitBurst, 0xFFFFFF, (int) (245 * exitBurst));
            }
        });

        renderBanner(guiGraphics, font, current, cx, cy + nominalItemSize * 0.5F + 13.0F, t, masterAlpha);
    }

    // ==================== COSMIC (10 True Full-Screen Supernova Variations) ====================

    private static void renderCosmicFullScreen(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase current,
            int screenW,
            int screenH,
            float t,
            float durationSec,
            float progress
    ) {
        FlexShowcaseVariants.Spec spec = current.spec;
        int v = spec.index();

        float enterT = Mth.clamp(t / 0.28F, 0.0F, 1.0F);
        float exitDuration = 0.46F;
        float exitStart = Math.max(0.5F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;
        float fadeOut = 1.0F - exitT * exitT;
        float fadeIn = Mth.clamp(t / 0.18F, 0.0F, 1.0F);
        float masterAlpha = fadeIn * fadeOut;

        float shakeX = 0.0F;
        float shakeY = 0.0F;
        if (t < 0.34F) {
            float decay = 1.0F - (t / 0.34F);
            int step = (int) (t * 40.0F);
            shakeX = ((hash(step * 23) & 1) == 0 ? 1 : -1) * 4.0F * decay;
            shakeY = ((hash(step * 41 + 9) & 1) == 0 ? 1 : -1) * 3.0F * decay;
        }

        float cx = screenW * 0.5F + shakeX;
        float cy = screenH * 0.43F - exitT * 10.0F + shakeY;

        // Layer 1A: Full-screen deep space dim & themed nebula vignette
        SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) -> {
            SmoothVfxRenderer.addVerticalGradient(b, pose, 0, 0, screenW, screenH, BACKDROP_Z, spec.bgTintRgb(), (int) (145 * masterAlpha), (int) (155 * masterAlpha));
            SmoothVfxRenderer.addSmoothEdgeVignette(b, pose, screenW, screenH, BACKDROP_Z, 84.0F, spec.outerRgb(), (int) (165 * masterAlpha));
        });

        // Layer 1B: Full-screen additive volumetric cosmic backdrop
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) ->
                renderCosmicBackdropBloom(b, pose, screenW, screenH, cx, cy, t, progress, masterAlpha, spec, current.ringColors)
        );

        // Layer 2: Giant centerpiece item with synchronized shrink-out BEFORE backdrop fades
        float responsiveCap = Math.min(screenW, screenH) / 42.0F;
        float baseScale = Math.min(7.0F, Math.max(3.6F, responsiveCap));
        float itemExitScale = computeItemExitScale(exitT);
        float itemScale = baseScale * easeOutBack(enterT) * (1.0F + 0.075F * Mth.sin(t * 3.8F)) * itemExitScale;
        float bobY = Mth.sin(t * 3.0F) * 4.8F;

        if (fadeIn > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, cx, cy + bobY, itemScale);
        }

        float nominalItemSize = 16.0F * baseScale;
        float exitBurst = computeExitBurstAlpha(exitT);

        // Layer 3A: Foreground additive VFX + closing supernova burst
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            renderCosmicForegroundBloom(b, pose, screenW, screenH, cx, cy + bobY, nominalItemSize, t, masterAlpha, spec);
            if (exitBurst > 0.01F) {
                float burstRadius = nominalItemSize * (0.55F + 0.45F * exitT);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy + bobY, FOREGROUND_Z, burstRadius, burstRadius, spec.accentRgb(), (int) (215 * exitBurst), 28);
                SmoothVfxRenderer.addSoftStar(b, pose, cx, cy + bobY, FOREGROUND_Z, nominalItemSize * 0.45F * exitBurst, 0xFFFFFF, (int) (250 * exitBurst));
            }
        });

        renderBanner(guiGraphics, font, current, cx, cy + nominalItemSize * 0.5F + 14.0F, t, masterAlpha);
    }

    private static void renderCosmicBackdropBloom(
            BufferBuilder b,
            Matrix4f pose,
            int w,
            int h,
            float cx,
            float cy,
            float t,
            float progress,
            float alpha,
            FlexShowcaseVariants.Spec spec,
            int[] ringColors
    ) {
        int v = spec.index();

        // Neon aurora edge vignettes in variant colors
        SmoothVfxRenderer.addSmoothEdgeVignette(b, pose, w, h, BACKDROP_Z, 72.0F, spec.outerRgb(), (int) (105 * alpha));
        SmoothVfxRenderer.addSmoothEdgeVignette(b, pose, w, h, BACKDROP_Z, 34.0F, spec.accentRgb(), (int) (75 * alpha));

        // Initial radial supernova bloom flash
        if (t < 0.28F) {
            float flash = 1.0F - (t / 0.28F);
            SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, Math.max(w, h) * 0.95F, Math.max(w, h) * 0.95F, spec.coreRgb(), (int) (200 * flash * flash), 36);
        }

        // Signature full-screen backdrop phenomena per variant!
        switch (v) {
            case 2 -> {
                // Astral Quasar: massive twin vertical relativistic polar jets + horizontal accretion flare!
                float jetW = 34.0F + 8.0F * Mth.sin(t * 9.0F);
                SmoothVfxRenderer.addVerticalGradient(b, pose, cx - jetW, 0, cx + jetW, cy, BACKDROP_Z, spec.midRgb(), (int) (75 * alpha), (int) (175 * alpha));
                SmoothVfxRenderer.addVerticalGradient(b, pose, cx - jetW, cy, cx + jetW, h, BACKDROP_Z, spec.midRgb(), (int) (175 * alpha), (int) (75 * alpha));
                SmoothVfxRenderer.addVerticalGradient(b, pose, cx - 10.0F, 0, cx + 10.0F, h, BACKDROP_Z, 0xFFFFFF, (int) (135 * alpha), (int) (135 * alpha));
                SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, cy - 9.0F, cy + 9.0F, w * 0.16F, w * 0.34F, BACKDROP_Z, spec.accentRgb(), (int) (145 * alpha));
            }
            case 4 -> {
                // Aurora Borealis: shimmering vertical emerald-cyan & violet sky curtains across full screen!
                for (int i = 0; i < 14; i++) {
                    float xPos = (i + 0.5F) * (w / 14.0F) + Mth.sin(t * 1.4F + i * 0.8F) * 18.0F;
                    float swayH = h * (0.48F + 0.20F * Mth.sin(t * 2.0F + i * 1.1F));
                    int col = (i % 3 == 0) ? spec.secondaryRgb() : spec.accentRgb();
                    SmoothVfxRenderer.addVerticalGradient(b, pose, xPos - 24.0F, 0, xPos + 24.0F, swayH, BACKDROP_Z, col, (int) (105 * alpha), 0);
                }
            }
            case 5 -> {
                // Eclipse Nova: blazing solar-gold corona ring framing the centerpiece!
                float coronaR = 72.0F + 4.0F * Mth.sin(t * 5.0F);
                SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, coronaR, 8.0F, 22.0F, spec.accentRgb(), (int) (215 * alpha), 56);
                SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, coronaR, 2.5F, 5.0F, 0xFFFFFF, (int) (190 * alpha), 56);
            }
            case 8 -> {
                // Void Ascension: sky-to-floor luminous vertical ascension pillar!
                float pillarW = 54.0F + 10.0F * Mth.sin(t * 4.5F);
                SmoothVfxRenderer.addVerticalGradient(b, pose, cx - pillarW, 0, cx + pillarW, h, BACKDROP_Z, spec.midRgb(), (int) (95 * alpha), (int) (145 * alpha));
                SmoothVfxRenderer.addVerticalGradient(b, pose, cx - 18.0F, 0, cx + 18.0F, h, BACKDROP_Z, spec.secondaryRgb(), (int) (115 * alpha), (int) (160 * alpha));
            }
            default -> {
            }
        }

        // Full-screen starfield (extra dense on Nebula Prism variant 6)
        int starCount = (v == 6) ? 72 : 56;
        for (int i = 0; i < starCount; i++) {
            int seed = hash(i * 157 + 29 + v * 31);
            float sx = ((seed & 1023) / 1023.0F) * w;
            float sy = (((seed >>> 10) & 1023) / 1023.0F) * h;
            float twinkle = 0.5F + 0.5F * Mth.sin(t * (3.4F + (i % 5)) + i * 1.3F);
            int sAlpha = (int) ((65 + 190 * twinkle) * alpha);
            int rgb = (i % 4 == 0) ? spec.secondaryRgb() : ((i % 4 == 1) ? spec.accentRgb() : 0xFFFFFF);
            if (i % 5 == 0) {
                SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, BACKDROP_Z, 3.0F + 3.8F * twinkle, rgb, sAlpha);
            } else {
                SmoothVfxRenderer.addRadialGlow(b, pose, sx, sy, BACKDROP_Z, 1.8F + 1.4F * twinkle, 1.8F + 1.4F * twinkle, rgb, sAlpha, 10);
            }
        }

        // Full-screen counter-rotating cosmic god-rays
        float rayLen = Math.max(w, h) * 0.72F * spec.rayLengthScale();
        int halfRays = Math.max(6, spec.rayCount() / 2);
        float a1 = t * spec.raySpeed();
        for (int i = 0; i < halfRays; i++) {
            float angle = a1 + i * (Mth.TWO_PI / halfRays);
            SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, rayLen, 0.13F, spec.midRgb(), (int) (102 * alpha));
        }
        float a2 = -t * spec.raySpeed() * 1.35F + 0.39F;
        for (int i = 0; i < halfRays; i++) {
            float angle = a2 + i * (Mth.TWO_PI / halfRays);
            SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, rayLen * 0.86F, 0.09F, spec.secondaryRgb(), (int) (94 * alpha));
        }

        // Full-screen expanding cosmic shockwaves
        for (int r = 0; r < spec.ringCount(); r++) {
            float delay = r * 0.11F;
            if (progress > delay && progress < delay + 0.56F) {
                float rp = (progress - delay) / 0.56F;
                float radius = Mth.lerp(easeOutQuad(rp), 22.0F, Math.max(w, h) * 0.75F);
                SmoothVfxRenderer.addSmoothRing(b, pose, cx, cy, BACKDROP_Z, radius, 10.0F, 20.0F, ringColors[r % ringColors.length], (int) (200 * (1.0F - rp) * alpha), 56);
            }
        }

        // 5-layer silky radial cosmic nebula vortex
        float pulse = 0.5F + 0.5F * Mth.sin(t * 4.2F);
        float counter = 1.0F - pulse;
        SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 165.0F, 148.0F, spec.outerRgb(), (int) ((115 + 35 * pulse) * alpha), 44);
        SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 122.0F, 114.0F, spec.midRgb(), (int) ((120 + 45 * pulse) * alpha), 40);
        SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 88.0F, 84.0F, spec.accentRgb(), (int) ((115 + 50 * counter) * alpha), 36);
        SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 60.0F, 58.0F, spec.secondaryRgb(), (int) ((115 + 55 * pulse) * alpha), 32);
        SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, 34.0F, 34.0F, spec.coreRgb(), (int) ((135 + 65 * pulse) * alpha), 28);
    }

    private static void renderCosmicForegroundBloom(
            BufferBuilder b,
            Matrix4f pose,
            int w,
            int h,
            float cx,
            float cy,
            float itemSize,
            float t,
            float alpha,
            FlexShowcaseVariants.Spec spec
    ) {
        int v = spec.index();

        // 3D tilted orbital starlight rings (triple on Nebula Prism v=6, giant crown rings on Celestial Crown v=9)
        float rx = itemSize * (v == 9 ? 1.05F : 0.80F);
        float ry = itemSize * 0.34F;
        for (int i = 0; i < 12; i++) {
            float a1 = t * 2.5F + i * (Mth.TWO_PI / 12.0F);
            float ox1 = Mth.cos(a1) * rx;
            float oy1 = Mth.sin(a1) * ry;
            float tx1 = ox1 * 0.898F - oy1 * 0.438F;
            float ty1 = ox1 * 0.438F + oy1 * 0.898F;
            int col1 = (i % 2 == 0) ? spec.accentRgb() : 0xFFFFFF;
            float size1 = (i % 3 == 0) ? 7.5F : 4.8F;
            SmoothVfxRenderer.addRadialGlow(b, pose, cx + tx1, cy + ty1, FOREGROUND_Z, size1 * 0.75F, size1 * 0.75F, col1, (int) (130 * alpha), 12);
            SmoothVfxRenderer.addSoftStar(b, pose, cx + tx1, cy + ty1, FOREGROUND_Z, size1, col1, (int) (240 * alpha));

            float a2 = -t * 2.1F + i * (Mth.TWO_PI / 12.0F);
            float ox2 = Mth.cos(a2) * rx;
            float oy2 = Mth.sin(a2) * ry;
            float tx2 = ox2 * 0.898F + oy2 * 0.438F;
            float ty2 = -ox2 * 0.438F + oy2 * 0.898F;
            int col2 = (i % 2 == 0) ? spec.secondaryRgb() : spec.sparkRgb();
            float size2 = (i % 3 == 0) ? 7.0F : 4.4F;
            SmoothVfxRenderer.addRadialGlow(b, pose, cx + tx2, cy + ty2, FOREGROUND_Z, size2 * 0.75F, size2 * 0.75F, col2, (int) (125 * alpha), 12);
            SmoothVfxRenderer.addSoftStar(b, pose, cx + tx2, cy + ty2, FOREGROUND_Z, size2, col2, (int) (235 * alpha));

            if (v == 6) {
                // Third horizontal ring on Nebula Prism!
                float a3 = t * 1.7F + i * (Mth.TWO_PI / 12.0F);
                float hx = Mth.cos(a3) * (rx * 1.18F);
                float hy = Mth.sin(a3) * (ry * 0.70F);
                SmoothVfxRenderer.addSoftStar(b, pose, cx + hx, cy + hy, FOREGROUND_Z, 5.2F, 0xFFFFFF, (int) (225 * alpha));
            }
        }

        // Signature full-screen foreground particle choreography per Cosmic variant!
        switch (v) {
            case 1 -> {
                // Andromeda Spiral: 4-arm spinning galactic spiral spanning the whole screen
                for (int i = 0; i < 48; i++) {
                    int arm = i & 3;
                    float frac = (i / 4) / 12.0F;
                    float life = (frac + t * 0.32F) % 1.0F;
                    float angle = arm * Mth.HALF_PI + life * 4.4F + t * 0.65F;
                    float dist = Mth.lerp(life, itemSize * 0.35F, Math.max(w, h) * 0.56F);
                    float px = cx + Mth.cos(angle) * dist;
                    float py = cy + Mth.sin(angle) * (dist * 0.78F);
                    int rgb = (arm % 2 == 0) ? spec.accentRgb() : spec.secondaryRgb();
                    int pAlpha = (int) (240 * Mth.sin(life * Mth.PI) * alpha);
                    SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 3.2F + 3.5F * (1.0F - life), rgb, pAlpha);
                }
            }
            case 3 -> {
                // Ender Singularity: inward-pulling Ender void vortex particles
                for (int i = 0; i < 44; i++) {
                    int seed = hash(i * 131 + 17);
                    float life = (t * (0.55F + ((seed & 31) / 31.0F) * 0.45F) + ((seed >>> 5) & 255) / 255.0F) % 1.0F;
                    float baseAngle = ((seed >>> 13) & 255) / 255.0F * Mth.TWO_PI;
                    float angle = baseAngle - life * 2.2F;
                    float dist = Mth.lerp(life, Math.max(w, h) * 0.56F, itemSize * 0.25F);
                    float px = cx + Mth.cos(angle) * dist;
                    float py = cy + Mth.sin(angle) * dist;
                    int rgb = (i % 3 == 0) ? spec.secondaryRgb() : spec.accentRgb();
                    int pAlpha = (int) (235 * Mth.sin(life * Mth.PI) * alpha);
                    SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 3.2F, 3.2F, rgb, pAlpha, 10);
                    if (i % 4 == 0) {
                        SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 4.8F, 0xFFFFFF, pAlpha);
                    }
                }
            }
            case 7 -> {
                // Starfall Sovereign: full-screen diagonal meteor shower with luminous glowing tails!
                for (int i = 0; i < 20; i++) {
                    int seed = hash(i * 149 + 43);
                    float life = (t * (0.68F + ((seed & 31) / 31.0F) * 0.55F) + ((seed >>> 5) & 255) / 255.0F) % 1.0F;
                    float startX = (((seed >>> 13) & 511) / 511.0F) * (w * 1.25F);
                    float startY = -20.0F + (((seed >>> 22) & 255) / 255.0F) * (h * 0.35F);
                    float px = startX - life * (w * 0.55F);
                    float py = startY + life * (h * 0.85F);
                    int rgb = (i % 2 == 0) ? 0xFFFFFF : spec.accentRgb();
                    int pAlpha = (int) (240 * Mth.sin(life * Mth.PI) * alpha);
                    SmoothVfxRenderer.addGlowingSegment(b, pose, px + 26.0F, py - 34.0F, px, py, FOREGROUND_Z, 2.2F, spec.midRgb(), (int) (pAlpha * 0.7F));
                    SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 5.8F, rgb, pAlpha);
                }
            }
            case 8 -> {
                // Void Ascension: 44 ascending glowing nebula orbs rising from bottom to top
                for (int i = 0; i < 44; i++) {
                    int seed = hash(i * 107 + 29);
                    float life = (t * (0.48F + ((seed & 31) / 31.0F) * 0.45F) + ((seed >>> 5) & 255) / 255.0F) % 1.0F;
                    float px = (((seed >>> 13) & 511) / 511.0F) * w + Mth.sin(t * 3.0F + i) * 14.0F;
                    float py = Mth.lerp(life, h + 12.0F, -16.0F);
                    int rgb = (i % 3 == 0) ? spec.secondaryRgb() : ((i % 3 == 1) ? spec.accentRgb() : 0xFFFFFF);
                    int pAlpha = (int) (230 * Mth.sin(life * Mth.PI) * alpha);
                    SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 3.6F, 4.6F, rgb, pAlpha, 10);
                    if (i % 3 == 0) {
                        SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 5.0F, 0xFFFFFF, pAlpha);
                    }
                }
            }
            default -> {
                // Spiraling outward cosmic stardust motes
                for (int i = 0; i < 40; i++) {
                    int seed = hash(i * 113 + 37);
                    float life = (t * (0.42F + ((seed & 31) / 31.0F) * 0.52F) + ((seed >>> 5) & 255) / 255.0F) % 1.0F;
                    float baseAngle = ((seed >>> 13) & 255) / 255.0F * Mth.TWO_PI;
                    float angle = baseAngle + life * 1.45F;
                    float dist = Mth.lerp(easeOutQuad(life), itemSize * 0.35F, Math.max(w, h) * 0.58F);
                    float px = cx + Mth.cos(angle) * dist;
                    float py = cy + Mth.sin(angle) * dist;
                    int rgb = (i % 3 == 0) ? spec.accentRgb() : ((i % 3 == 1) ? spec.secondaryRgb() : 0xFFFFFF);
                    int pAlpha = (int) (235 * (1.0F - life * life) * alpha);
                    if (i % 3 == 0) {
                        SmoothVfxRenderer.addSoftStar(b, pose, px, py, FOREGROUND_Z, 5.2F * (1.0F - life * 0.4F), rgb, pAlpha);
                    } else {
                        float r = 2.8F * (1.0F - life * 0.4F);
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, r, r, rgb, pAlpha, 10);
                    }
                }
            }
        }
    }

    // ==================== Banner & Helpers ====================

    private static void renderBanner(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase showcase,
            float cx,
            float topY,
            float t,
            float alpha
    ) {
        int textAlpha = Mth.clamp((int) (255 * alpha), 0, 255);
        if (textAlpha <= 12) {
            return;
        }

        FlexShowcaseVariants.Spec spec = showcase.spec;
        int accentRgb = spec.accentRgb();
        int secondaryRgb = spec.secondaryRgb();

        float nameScale = showcase.nameScale;
        int senderWidth = showcase.senderWidth;
        int nameWidth = Math.round(showcase.itemNameWidth * nameScale);
        float solidHalfW = Math.max(46.0F, Math.max(senderWidth, nameWidth) * 0.5F + 10.0F);
        float pillH = Math.round(24 + 9 * nameScale);
        float shimmer = 0.5F + 0.5F * Mth.sin(t * 7.0F);

        SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) ->
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, topY - 4.0F, topY + pillH, solidHalfW, 30.0F, FOREGROUND_Z, spec.bgTintRgb(), (int) (158 * alpha)
                )
        );

        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            int lineAlpha = (int) ((165 + 75 * shimmer) * alpha);
            SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, topY - 4.5F, topY - 2.5F, solidHalfW * 0.72F, 34.0F, FOREGROUND_Z, accentRgb, lineAlpha);
            if (showcase.effect == FlexEffect.COSMIC || showcase.effect == FlexEffect.ELECTRIC || showcase.effect == FlexEffect.GOLDEN) {
                SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, topY + pillH - 1.5F, topY + pillH + 0.5F, solidHalfW * 0.55F, 28.0F, FOREGROUND_Z, secondaryRgb, (int) (170 * alpha));
            }
        });

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z + 2.0F);

        guiGraphics.drawString(
                font,
                showcase.senderLine,
                Math.round(cx - senderWidth * 0.5F),
                Math.round(topY + 1),
                withAlpha(accentRgb, textAlpha),
                true
        );

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(cx, topY + 14.0F, 0.0F);
        guiGraphics.pose().scale(nameScale, nameScale, 1.0F);
        guiGraphics.drawString(
                font,
                showcase.itemName,
                Math.round(-showcase.itemNameWidth * 0.5F),
                0,
                withAlpha(0xFFFFFF, textAlpha),
                true
        );
        guiGraphics.pose().popPose();

        guiGraphics.pose().popPose();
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
        float itemExitT = Mth.clamp(exitT / 0.54F, 0.0F, 1.0F);
        if (itemExitT < 0.20F) {
            float up = itemExitT / 0.20F;
            return 1.0F + 0.07F * up;
        }
        float down = (itemExitT - 0.20F) / 0.80F;
        return 1.07F * (1.0F - down * down * down);
    }

    private static float computeExitBurstAlpha(float exitT) {
        if (exitT <= 0.20F || exitT >= 0.94F) {
            return 0.0F;
        }
        float norm = (exitT - 0.20F) / 0.74F;
        return Mth.sin(norm * Mth.PI) * (1.0F - norm * 0.35F);
    }

    private static void addNeonBolt(
            BufferBuilder b,
            Matrix4f pose,
            float x0,
            float y0,
            float x1,
            float y1,
            int segments,
            float jitter,
            int seed,
            float z,
            int haloRgb,
            int midRgb,
            float alpha
    ) {
        float prevX = x0;
        float prevY = y0;
        for (int i = 1; i <= segments; i++) {
            float f = i / (float) segments;
            float nx = Mth.lerp(f, x0, x1);
            float ny = Mth.lerp(f, y0, y1);
            if (i < segments) {
                int s = hash(seed + i * 53);
                nx += (((s & 255) / 127.5F) - 1.0F) * jitter;
                ny += ((((s >>> 8) & 255) / 127.5F) - 1.0F) * jitter;
            }
            SmoothVfxRenderer.addGlowingSegment(b, pose, prevX, prevY, nx, ny, z, 5.5F, haloRgb, (int) (115 * alpha));
            SmoothVfxRenderer.addGlowingSegment(b, pose, prevX, prevY, nx, ny, z, 2.6F, midRgb, (int) (195 * alpha));
            SmoothVfxRenderer.addGlowingSegment(b, pose, prevX, prevY, nx, ny, z, 1.1F, 0xFFFFFF, (int) (245 * alpha));
            prevX = nx;
            prevY = ny;
        }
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

    private static float easeOutQuad(float x) {
        return 1.0F - (1.0F - x) * (1.0F - x);
    }

    private static int withAlpha(int rgb, int alpha) {
        int clamped = Mth.clamp(alpha, 0, 255);
        return (clamped << 24) | (rgb & 0xFFFFFF);
    }

    private static int hash(int x) {
        x = ((x >>> 16) ^ x) * 0x45d9f3b;
        x = ((x >>> 16) ^ x) * 0x45d9f3b;
        return (x >>> 16) ^ x;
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
            float nameScale,
            int[] ringColors
    ) {
    }
}
