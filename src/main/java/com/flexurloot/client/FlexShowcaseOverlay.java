package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.network.FlexShowcasePayload;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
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

/**
 * Renders compact, photosensitivity-safe top-center HUD alert ribbons when prestigious items
 * are shared nearby (or replayed from chat). Never dims, shakes, vignettes, or flashes the screen.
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
        if (!FlexUrLootClientConfig.isChatShowHudShowcase()
                || stack == null || stack.isEmpty() || effect == null || !effect.hasShowcase()) {
            return false;
        }
        long durationMs = switch (effect) {
            case EMERALD -> 1950L;
            case GOLDEN -> 2200L;
            case FLAME -> 2350L;
            case ELECTRIC -> 2500L;
            case COSMIC -> 2700L;
            default -> 2100L;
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
            renderTopHudRibbon(guiGraphics, font, current, screenW, t, durationSec, progress);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    // ==================== Unified Photosensitivity-Safe Top-Center HUD Ribbon ====================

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

        float enterT = Mth.clamp(t / 0.26F, 0.0F, 1.0F);
        float exitDuration = 0.38F;
        float exitStart = Math.max(0.50F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;

        float fadeIn = Mth.clamp(t / 0.20F, 0.0F, 1.0F);
        float fadeOut = 1.0F - exitT * exitT;
        float masterAlpha = fadeIn * fadeOut;

        float pillH = switch (effect) {
            case COSMIC -> 32.0F;
            case ELECTRIC -> 31.0F;
            default -> 30.0F;
        };
        float slideY = Mth.lerp(easeOutCubic(enterT), -18.0F, 20.0F) - exitT * exitT * 10.0F;
        float cx = screenW * 0.5F;

        int textW = Math.max(current.senderWidth, current.itemNameWidth);
        float iconBox = effect == FlexEffect.COSMIC ? 32.0F : 30.0F;
        float contentW = iconBox + 8.0F + textW;
        float maxHalfW = Math.max(54.0F, screenW * 0.42F);
        float solidHalfW = Math.min(maxHalfW, Math.max(56.0F, contentW * 0.5F + 12.0F));
        float pillTop = slideY;
        float pillCenterY = pillTop + pillH * 0.5F;

        float contentLeft = cx - contentW * 0.5F;
        float iconCx = contentLeft + iconBox * 0.5F;
        float iconCy = pillCenterY;
        float textX = contentLeft + iconBox + 8.0F;

        // Soft feathered dark backdrop strictly around the top-center ribbon
        SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) ->
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillTop, pillTop + pillH, solidHalfW, 28.0F, BACKDROP_Z, spec.bgTintRgb(), (int) (176 * masterAlpha)
                )
        );

        // Gentle slow breathing (< 0.65 Hz) — never flickers or strobes
        float pulse = 0.5F + 0.5F * Mth.sin(t * 3.8F);
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            // Top & bottom glowing accent rails
            float topRailRatio = effect == FlexEffect.COSMIC ? 0.88F : 0.80F;
            float bottomRailRatio = (effect == FlexEffect.COSMIC || effect == FlexEffect.ELECTRIC || effect == FlexEffect.GOLDEN)
                    ? 0.72F : 0.60F;
            SmoothVfxRenderer.addHorizontallyFeatheredBar(
                    b, pose, cx, pillTop - 0.5F, pillTop + 1.0F, solidHalfW * topRailRatio, 26.0F,
                    BACKDROP_Z, spec.accentRgb(), (int) ((140 + 40 * pulse) * masterAlpha)
            );
            SmoothVfxRenderer.addHorizontallyFeatheredBar(
                    b, pose, cx, pillTop + pillH - 1.0F, pillTop + pillH + 0.5F, solidHalfW * bottomRailRatio, 24.0F,
                    BACKDROP_Z, spec.secondaryRgb(), (int) ((115 + 30 * pulse) * masterAlpha)
            );

            // Soft localized radial glow behind the item icon
            float outerRx = effect == FlexEffect.COSMIC ? 27.0F : 24.0F;
            float outerRy = effect == FlexEffect.COSMIC ? 22.0F : 20.0F;
            SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, outerRx, outerRy, spec.outerRgb(), (int) ((88 + 24 * pulse) * masterAlpha), 24);
            SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, 15.0F, 14.0F, spec.midRgb(), (int) ((76 + 24 * pulse) * masterAlpha), 20);
            SmoothVfxRenderer.addRadialGlow(b, pose, iconCx, iconCy, BACKDROP_Z, 10.0F, 10.0F, spec.coreRgb(), (int) ((64 + 20 * pulse) * masterAlpha), 16);

            // Localized slow decorative rays strictly behind the icon (GOLDEN / COSMIC / selected EMERALD variants)
            if (effect == FlexEffect.GOLDEN || effect == FlexEffect.COSMIC || (effect == FlexEffect.EMERALD && spec.rayCount() > 0 && v != 8)) {
                int rays = Math.min(8, Math.max(4, spec.rayCount() > 0 ? spec.rayCount() / 2 : 6));
                float rayLen = effect == FlexEffect.COSMIC ? 25.0F : 22.0F;
                float speed = Mth.clamp(spec.raySpeed(), -0.55F, 0.55F);
                float baseA = t * speed;
                for (int i = 0; i < rays; i++) {
                    float angle = baseA + i * (Mth.TWO_PI / rays);
                    int rgb = (i % 2 == 0) ? spec.midRgb() : spec.secondaryRgb();
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, iconCx, iconCy, BACKDROP_Z, angle, rayLen, 0.20F, rgb, (int) (68 * masterAlpha));
                }
            }

            // Gentle soft ring around the icon for tiers with rings
            if (spec.ringCount() > 0 && progress < 0.62F) {
                float rp = progress / 0.62F;
                float radius = Mth.lerp(easeOutQuad(rp), 8.0F, 24.0F);
                SmoothVfxRenderer.addSmoothRing(b, pose, iconCx, iconCy, BACKDROP_Z, radius, 2.0F, 3.8F, spec.accentRgb(), (int) (115 * (1.0F - rp) * masterAlpha), 28);
            }

            // Smooth single sheen sweep across the ribbon
            if (effect == FlexEffect.ELECTRIC || (effect == FlexEffect.EMERALD && v == 1)) {
                if (t > 0.18F && t < 0.90F) {
                    float sp = (t - 0.18F) / 0.72F;
                    float dx = Mth.lerp(sp, 2.0F, solidHalfW + 12.0F);
                    int sa = (int) (105 * Mth.sin(sp * Mth.PI) * masterAlpha);
                    SmoothVfxRenderer.addGlowingSegment(b, pose, cx - dx, pillTop + 2.0F, cx - dx, pillTop + pillH - 2.0F, BACKDROP_Z, 2.8F, spec.coreRgb(), sa);
                    SmoothVfxRenderer.addGlowingSegment(b, pose, cx + dx, pillTop + 2.0F, cx + dx, pillTop + pillH - 2.0F, BACKDROP_Z, 2.8F, spec.coreRgb(), sa);
                }
            } else if (t > 0.20F && t < 0.88F) {
                float sp = (t - 0.20F) / 0.68F;
                float sx = Mth.lerp(sp, cx - solidHalfW - 12.0F, cx + solidHalfW + 12.0F);
                int sa = (int) (100 * Mth.sin(sp * Mth.PI) * masterAlpha);
                SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 6.0F, pillTop + 1.0F, sx + 6.0F, pillTop + pillH - 1.0F, BACKDROP_Z, 3.0F, spec.coreRgb(), sa);
            }
        });

        float itemExitScale = computeItemExitScale(exitT);
        float baseItemScale = effect == FlexEffect.COSMIC ? 1.65F : 1.55F;
        float itemScale = baseItemScale * easeOutBack(enterT) * (1.0F + 0.025F * Mth.sin(t * 3.8F)) * itemExitScale;
        if (fadeIn > 0.05F && itemScale > 0.06F) {
            renderShowcaseItem(guiGraphics, current.stack, iconCx, iconCy, itemScale);
        }

        // Calm foreground sparkles/motes strictly localized to the top-center ribbon
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            switch (effect) {
                case FLAME -> {
                    // Slow-rising warm embers strictly around the top ribbon
                    for (int i = 0; i < 8; i++) {
                        float life = (t * 0.65F + i * 0.125F) % 1.0F;
                        float px = cx + (((i - 3.5F) / 4.2F) * solidHalfW) + Mth.sin(t * 3.2F + i) * 3.0F;
                        float py = Mth.lerp(life, pillTop + pillH - 1.0F, pillTop - 5.0F);
                        int rgb = life < 0.4F ? spec.coreRgb() : spec.midRgb();
                        SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 2.0F, 2.6F, rgb, (int) (155 * (1.0F - life) * masterAlpha), 10);
                    }
                }
                case GOLDEN -> {
                    // Gentle orbiting golden stars around the icon + subtle rail sparkles
                    for (int i = 0; i < 6; i++) {
                        float angle = t * 1.35F + i * (Mth.TWO_PI / 6.0F);
                        float twinkle = 0.5F + 0.5F * Mth.sin(t * 3.8F + i * 1.4F);
                        float sx = iconCx + Mth.cos(angle) * 16.0F;
                        float sy = iconCy + Mth.sin(angle) * 12.0F;
                        int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.accentRgb();
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.0F + 1.8F * twinkle, rgb, (int) ((95 + 100 * twinkle) * masterAlpha));
                    }
                }
                case ELECTRIC -> {
                    // Calm glowing stars orbiting the icon + rail corner accents (no strobing bolts)
                    for (int i = 0; i < 6; i++) {
                        float angle = -t * 1.65F + i * (Mth.TWO_PI / 6.0F);
                        float twinkle = 0.5F + 0.5F * Mth.sin(t * 4.2F + i * 1.7F);
                        float sx = iconCx + Mth.cos(angle) * 16.5F;
                        float sy = iconCy + Mth.sin(angle) * 12.5F;
                        int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.secondaryRgb();
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.0F + 2.0F * twinkle, rgb, (int) ((100 + 105 * twinkle) * masterAlpha));
                    }
                }
                case COSMIC -> {
                    // Delicate dual-orbit starlight around icon + gentle ribbon shimmer
                    for (int i = 0; i < 8; i++) {
                        float dir = (i % 2 == 0) ? 1.45F : -1.15F;
                        float angle = t * dir + i * (Mth.TWO_PI / 8.0F);
                        float twinkle = 0.5F + 0.5F * Mth.sin(t * 3.6F + i * 1.3F);
                        float rx = (i % 2 == 0) ? 17.0F : 13.5F;
                        float ry = (i % 2 == 0) ? 12.5F : 10.5F;
                        float sx = iconCx + Mth.cos(angle) * rx;
                        float sy = iconCy + Mth.sin(angle) * ry;
                        int rgb = (i % 3 == 0) ? 0xFFFFFF : ((i % 2 == 0) ? spec.accentRgb() : spec.secondaryRgb());
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.2F + 2.0F * twinkle, rgb, (int) ((105 + 105 * twinkle) * masterAlpha));
                    }
                    for (int i = 0; i < 4; i++) {
                        float tw = 0.5F + 0.5F * Mth.sin(t * 3.4F + i * 1.57F);
                        float sx = cx + ((i & 1) == 0 ? -solidHalfW * 0.84F : solidHalfW * 0.84F);
                        float sy = (i < 2) ? pillTop + 1.5F : pillTop + pillH - 1.5F;
                        SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.0F + 2.2F * tw, spec.sparkRgb(), (int) ((85 + 95 * tw) * masterAlpha));
                    }
                }
                default -> {
                    // EMERALD variants: gentle orbiting jewel stars / rising mist / falling dew
                    if (v == 1) {
                        for (int i = 0; i < 8; i++) {
                            float life = (t * 0.72F + i * 0.125F) % 1.0F;
                            float px = cx + (((i - 3.5F) / 4.2F) * solidHalfW) + Mth.sin(t * 3.5F + i) * 2.5F;
                            float py = Mth.lerp(life, pillTop + pillH, pillTop - 5.0F);
                            SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 2.0F, 2.6F, spec.sparkRgb(), (int) (145 * (1.0F - life) * masterAlpha), 10);
                        }
                    } else if (v == 6) {
                        for (int i = 0; i < 8; i++) {
                            float life = (t * 0.65F + i * 0.125F) % 1.0F;
                            float px = cx + (((i - 3.5F) / 4.5F) * solidHalfW);
                            float py = Mth.lerp(life, pillTop - 4.0F, pillTop + pillH + 4.0F);
                            SmoothVfxRenderer.addRadialGlow(b, pose, px, py, FOREGROUND_Z, 1.8F, 2.8F, spec.sparkRgb(), (int) (150 * Mth.sin(life * Mth.PI) * masterAlpha), 10);
                        }
                    } else {
                        for (int i = 0; i < 6; i++) {
                            float angle = t * (v == 8 ? -1.4F : 1.35F) + i * (Mth.TWO_PI / 6.0F);
                            float twinkle = 0.5F + 0.5F * Mth.sin(t * 4.0F + i * 1.7F);
                            float sx = iconCx + Mth.cos(angle) * 16.0F;
                            float sy = iconCy + Mth.sin(angle) * 12.0F;
                            int rgb = (i % 2 == 0) ? spec.sparkRgb() : spec.secondaryRgb();
                            SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, FOREGROUND_Z, 2.0F + 1.8F * twinkle, rgb, (int) ((95 + 100 * twinkle) * masterAlpha));
                        }
                    }
                }
            }
        });

        int textAlpha = Mth.clamp((int) (255 * masterAlpha), 0, 255);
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
