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
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Top-center item showcases. All animation is local to the ribbon and its wings. */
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
        if (active != null) {
            active.entrance.stop();
        }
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

        clear();
        active = new ActiveShowcase(
                copy, effect, spec, ShowcaseEntrance.start(effect, spec.pitchOffset()), Util.getMillis(), durationMs,
                senderLine, itemName, senderWidth, itemNameWidth, nameScale
        );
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
            clear();
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            clear();
            return;
        }
        Font font = minecraft.font;
        int screenW = guiGraphics.guiWidth();

        float t = elapsedMs / 1000.0F;
        float phase = current.entrance.advance(t);
        float durationSec = current.durationMs / 1000.0F;

        float overlayZOffset = minecraft.screen == null
                ? resolveHudOverlayZOffset(minecraft.gui)
                : 1000.0F;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, overlayZOffset);
        try {
            renderTopHudRibbon(guiGraphics, font, current, screenW, t, durationSec, phase);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    private static void renderTopHudRibbon(
            GuiGraphics guiGraphics,
            Font font,
            ActiveShowcase current,
            int screenW,
            float t,
            float durationSec,
            float phase
    ) {
        FlexEffect effect = current.effect;
        FlexShowcaseVariants.Spec spec = current.spec;

        float unfoldT = Mth.clamp((phase - ShowcaseEntrance.IMPACT) / 0.42F, 0, 1);
        float unfold = easeOutCubic(unfoldT);

        float exitDuration = switch (effect) {
            case COSMIC -> 0.58F;
            case ELECTRIC -> 0.52F;
            case FLAME -> 0.48F;
            default -> 0.42F;
        };
        float exitStart = durationSec - exitDuration;
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;
        float fadeOut = 1.0F - exitT * exitT;
        float artFadeIn = Mth.clamp(phase / 0.17F, 0.0F, 1.0F);
        float ribbonAlpha = unfold * fadeOut;
        float artAlpha = artFadeIn * fadeOut;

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
        float pillTop = targetTop - exitT * exitT * 10.0F;
        float pillBottom = pillTop + pillH;
        float pillCenterY = pillTop + pillH * 0.5F;
        lastOccupiedBottomY = pillBottom + (effect == FlexEffect.COSMIC ? 9.0F : 6.0F);

        float cx = screenW * 0.5F;

        int scaledItemW = Mth.ceil(current.itemNameWidth * current.nameScale);
        int maxTextW = Math.max(32, Math.min(Math.round(screenW * 0.56F), screenW - 148));
        int textW = Math.min(maxTextW, Math.max(current.senderWidth, scaledItemW));
        float iconBox = switch (effect) {
            case COSMIC -> 40.0F;
            case ELECTRIC -> 36.0F;
            case FLAME -> 34.0F;
            default -> 30.0F;
        };
        float contentW = iconBox + 9.0F + textW;
        float maxHalfW = Math.max(62.0F, cx - 35);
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

        // Normal blending preserves the dark facets and saturated edges against bright skies.
        SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) -> {
            SmoothVfxRenderer.addHorizontallyFeatheredBar(b, pose, cx, pillTop, pillBottom,
                    liveHalfW, 24 * unfold, BACKDROP_Z, spec.bgTintRgb(), (int) (212 * ribbonAlpha));
            new ShowcaseArt(b, pose, spec, cx, pillTop, pillBottom, fullHalfW, t, phase, artAlpha).draw(effect);
        });
        if (ribbonAlpha <= 0.02F) return;

        float pulse = 0.5F + 0.5F * Mth.sin(t * 3.4F);
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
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

            // Variant-specific fan and concentric ripples on the reveal beat.
            float speed = Mth.clamp(spec.raySpeed(), -0.48F, 0.48F);
            int rays = spec.rayCount();
            for (int i = 0; i < rays; i++) {
                float angle = t * speed + i * (Mth.TWO_PI / rays);
                int rgb = i % 2 == 0 ? spec.midRgb() : spec.secondaryRgb();
                float length = outerRx * spec.rayLengthScale() * (0.72F + 0.28F * unfold);
                SmoothVfxRenderer.addFeatheredBeam(b, pose, iconCx, iconCy, BACKDROP_Z, angle,
                        length, Math.min(0.24F, 1.6F / rays), rgb, (int) (78 * ribbonAlpha));
            }
            for (int i = 0; i < spec.ringCount(); i++) {
                float life = (phase - ShowcaseEntrance.IMPACT - i * 0.16F) / 0.72F;
                if (life > 0 && life < 1) {
                    float radius = Mth.lerp(easeOutQuad(life), 5, outerRx + i);
                    int rgb = i == 0 ? spec.coreRgb() : i == 1 ? spec.accentRgb() : spec.secondaryRgb();
                    SmoothVfxRenderer.addSmoothRing(b, pose, iconCx, iconCy, BACKDROP_Z,
                            radius, 1.6F, 3.4F, rgb, (int) (126 * (1 - life) * ribbonAlpha), 36);
                }
            }

            // A few glints follow the item rim without crossing the rendered stack.
            int glints = switch (effect) {
                case COSMIC -> 7;
                case ELECTRIC, GOLDEN -> 4;
                case EMERALD -> 2;
                default -> 0;
            };
            for (int i = 0; i < glints; i++) {
                float angle = (speed < 0 ? -t : t) + i * Mth.TWO_PI / glints;
                float x = iconCx + Mth.cos(angle) * (iconBox * 0.5F + 1.5F);
                float y = iconCy + Mth.sin(angle) * (pillH * 0.47F);
                float radius = 3.2F + 1.3F * Mth.sin(2.7F * t + i);
                SmoothVfxRenderer.addSoftStar(b, pose, x, y, BACKDROP_Z, radius, spec.sparkRgb(),
                        (int) (205 * ribbonAlpha));
            }

            // A final glint travels over the engraving, below the text.
            float sweep = (phase - 0.83F) / 0.72F;
            if (sweep > 0 && sweep < 1) {
                float dx = Mth.lerp(sweep, -fullHalfW, fullHalfW);
                float x = cx + (spec.raySpeed() < 0 ? -dx : dx);
                int alpha = (int) (65 * Mth.sin(sweep * Mth.PI) * ribbonAlpha);
                SmoothVfxRenderer.addGlowingSegment(b, pose, x + 6, pillTop, x - 6, pillBottom,
                        BACKDROP_Z, 4, spec.coreRgb(), alpha);
            }
        });

        float itemEnterT = Mth.clamp((phase - 0.5F) / 0.43F, 0, 1);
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

        float textEnter = Mth.clamp((phase - 0.67F) / 0.27F, 0, 1);
        int textAlpha = Mth.clamp((int) (255 * textEnter * fadeOut), 0, 255);
        if (textAlpha > 12) {
            float nameHeight = 9.0F * current.nameScale;
            float totalTextH = 11.0F + nameHeight;
            float senderY = pillTop + (pillH - totalTextH) * 0.5F;
            float itemY = senderY + 11.5F;

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z + 2.0F);
            FormattedCharSequence sender = fit(font, current.senderLine, current.senderWidth, textW);
            FormattedCharSequence item = fit(font, current.itemName, current.itemNameWidth, (int) (textW / current.nameScale));
            guiGraphics.drawString(font, sender, Math.round(textX), Math.round(senderY),
                    withAlpha(spec.accentRgb(), textAlpha), true);

            if (current.nameScale > 1.001F) {
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(textX, itemY, 0.0F);
                guiGraphics.pose().scale(current.nameScale, current.nameScale, 1.0F);
                guiGraphics.drawString(font, item, 0, 0, withAlpha(0xFFFFFF, textAlpha), true);
                guiGraphics.pose().popPose();
            } else {
                guiGraphics.drawString(font, item, Math.round(textX), Math.round(itemY), withAlpha(0xFFFFFF, textAlpha), true);
            }
            guiGraphics.pose().popPose();
        }
    }

    private static FormattedCharSequence fit(Font font, Component text, int width, int limit) {
        if (width <= limit) return text.getVisualOrderText();
        FormattedText truncated = font.substrByWidth(text, limit - font.width("…"));
        return Language.getInstance().getVisualOrder(FormattedText.composite(truncated, Component.literal("…")));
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
            ShowcaseEntrance entrance,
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
