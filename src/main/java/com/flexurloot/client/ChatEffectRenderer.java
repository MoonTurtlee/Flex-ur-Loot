package com.flexurloot.client;

import com.flexurloot.flex.FlexEffect;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public final class ChatEffectRenderer {
    private static final float BACKDROP_Z = 5.0F;
    private static final float OVERLAY_Z = 215.0F;

    private ChatEffectRenderer() {
    }

    public static double currentTimeSeconds() {
        return (Util.getMillis() % 600_000L) / 1000.0;
    }

    public static float phaseOffset(float x, float y) {
        return x * 0.17F + y * 0.11F;
    }

    public static float computeScaleMultiplier(FlexEffect effect, double t, float phase) {
        return switch (effect) {
            case EMERALD -> 1.0F + 0.03F * (float) Math.sin(t * 3.4 + phase);
            case GOLDEN -> 1.0F + 0.055F * (float) Math.sin(t * 4.2 + phase);
            case FLAME -> 1.0F + 0.04F * (float) Math.sin(t * 11.0 + phase);
            case ELECTRIC -> {
                double cycle = (t * 1.15 + phase) % 1.0;
                yield cycle < 0.14 ? 1.09F : 1.0F;
            }
            case COSMIC -> 1.0F + 0.085F * (float) Math.sin(t * 3.6 + phase);
            default -> 1.0F;
        };
    }

    public static float computeOffsetX(FlexEffect effect, double t, float phase) {
        if (effect == FlexEffect.ELECTRIC) {
            double cycle = (t * 1.15 + phase) % 1.0;
            if (cycle < 0.14) {
                int step = (int) (t * 28.0);
                return ((hash(step * 31 + 7) & 1) == 0 ? 0.45F : -0.45F);
            }
        }
        return 0.0F;
    }

    public static float computeOffsetY(FlexEffect effect, double t, float phase) {
        return switch (effect) {
            case FLAME -> -0.2F + 0.2F * (float) Math.sin(t * 13.0 + phase);
            case ELECTRIC -> {
                double cycle = (t * 1.15 + phase) % 1.0;
                if (cycle < 0.14) {
                    int step = (int) (t * 28.0);
                    yield ((hash(step * 17 + 13) & 1) == 0 ? 0.35F : -0.35F);
                }
                yield 0.0F;
            }
            case COSMIC -> 0.65F * (float) Math.sin(t * 3.2 + phase);
            default -> 0.0F;
        };
    }

    public static void renderBackdrop(
            GuiGraphics guiGraphics,
            FlexEffect effect,
            float cx,
            float cy,
            float iconSize,
            double t,
            float phase
    ) {
        if (!effect.isAnimated()) {
            return;
        }
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) ->
                emitBackdrop(b, pose, effect, cx, cy, iconSize, t, phase)
        );
    }

    public static void emitBackdrop(
            BufferBuilder b,
            Matrix4f pose,
            FlexEffect effect,
            float cx,
            float cy,
            float iconSize,
            double t,
            float phase
    ) {
        if (!effect.isAnimated()) {
            return;
        }

        float rx = Math.max(5.2F, iconSize * 0.72F);
        float ry = Math.max(4.4F, Math.min(5.2F, iconSize * 0.58F));

        switch (effect) {
            case EMERALD -> {
                float pulse = 0.5F + 0.5F * (float) Math.sin(t * 3.4 + phase);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 0.92F, ry * 0.92F, 0x10B981, (int) (72 + 36 * pulse), 16);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 0.54F, ry * 0.56F, 0x6EE7B7, (int) (68 + 38 * pulse), 12);
            }
            case GOLDEN -> {
                float pulse = 0.5F + 0.5F * (float) Math.sin(t * 4.2 + phase);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx, ry, 0xFFB703, (int) (95 + 45 * pulse), 16);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 0.62F, ry * 0.64F, 0xFFF3B0, (int) (90 + 50 * pulse), 12);
            }
            case FLAME -> {
                float flicker = 0.5F + 0.5F * (float) Math.sin(t * 15.0 + phase);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy + 0.4F, BACKDROP_Z, rx * 1.05F, ry * 1.02F, 0xE63946, (int) (105 + 45 * flicker), 16);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy + 0.7F, BACKDROP_Z, rx * 0.76F, ry * 0.78F, 0xFF7B00, (int) (125 + 50 * flicker), 14);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy + 1.0F, BACKDROP_Z, rx * 0.48F, ry * 0.52F, 0xFFEE70, (int) (105 + 55 * flicker), 12);
            }
            case ELECTRIC -> {
                double cycle = (t * 1.15 + phase) % 1.0;
                boolean zap = cycle < 0.14;
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 1.08F, ry * 1.05F, 0x0096C7, zap ? 165 : 100, 16);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 0.68F, ry * 0.70F, zap ? 0xE8FFFF : 0x48CAE4, zap ? 190 : 110, 14);
            }
            case COSMIC -> {
                float pulse = 0.5F + 0.5F * (float) Math.sin(t * 3.8 + phase);
                float counter = 1.0F - pulse;
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 1.25F, ry * 1.15F, 0x7B2CBF, (int) (145 + 55 * pulse), 18);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 0.92F, ry * 0.90F, 0xE056FD, (int) (130 + 60 * counter), 16);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 0.58F, ry * 0.60F, 0x72EFDD, (int) (110 + 70 * pulse), 14);
                SmoothVfxRenderer.addRadialGlow(b, pose, cx, cy, BACKDROP_Z, rx * 0.34F, ry * 0.36F, 0xFFFFFF, (int) (105 + 75 * pulse), 12);

                float baseAngle = (float) (t * 0.9 + phase);
                for (int i = 0; i < 4; i++) {
                    float angle = baseAngle + i * (Mth.HALF_PI);
                    int rgb = (i % 2 == 0) ? 0xFF6BFF : 0x7CF5FF;
                    SmoothVfxRenderer.addFeatheredBeam(b, pose, cx, cy, BACKDROP_Z, angle, rx * 1.18F, 0.22F, rgb, (int) (105 + 65 * pulse));
                }
            }
            default -> {
            }
        }
    }

    public static void renderOverlay(
            GuiGraphics guiGraphics,
            FlexEffect effect,
            float cx,
            float cy,
            float iconSize,
            double t,
            float phase
    ) {
        if (!effect.isAnimated()) {
            return;
        }
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) ->
                emitOverlay(b, pose, effect, cx, cy, iconSize, t, phase)
        );
    }

    public static void emitOverlay(
            BufferBuilder b,
            Matrix4f pose,
            FlexEffect effect,
            float cx,
            float cy,
            float iconSize,
            double t,
            float phase
    ) {
        if (!effect.isAnimated()) {
            return;
        }

        float radiusX = Math.max(4.5F, iconSize * 0.60F);
        float radiusY = Math.max(3.7F, Math.min(4.5F, iconSize * 0.49F));

        switch (effect) {
            case EMERALD -> renderEmeraldOverlay(b, pose, cx, cy, radiusX, radiusY, t, phase);
            case GOLDEN -> renderGoldenOverlay(b, pose, cx, cy, radiusX, radiusY, t, phase);
            case FLAME -> renderFlameOverlay(b, pose, cx, cy, radiusX, radiusY, t, phase);
            case ELECTRIC -> renderElectricOverlay(b, pose, cx, cy, radiusX, radiusY, t, phase);
            case COSMIC -> renderCosmicOverlay(b, pose, cx, cy, radiusX, radiusY, t, phase);
            default -> {
            }
        }
    }

    private static void renderEmeraldOverlay(BufferBuilder b, Matrix4f pose, float cx, float cy, float rx, float ry, double t, float phase) {
        for (int i = 0; i < 2; i++) {
            double angle = t * 1.05 + phase + i * Math.PI;
            float twinkle = 0.5F + 0.5F * (float) Math.sin(t * 5.6 + phase + i * 2.4);
            if (twinkle > 0.32F) {
                float px = cx + (float) Math.cos(angle) * (rx * 0.90F);
                float py = cy + (float) Math.sin(angle) * (ry * 0.86F);
                int alpha = (int) (110 + 125 * twinkle);
                int rgb = (i == 0) ? 0xA7F3D0 : 0x34D399;
                SmoothVfxRenderer.addSoftStar(b, pose, px, py, OVERLAY_Z, 0.95F + 0.75F * twinkle, rgb, alpha);
            }
        }
    }

    private static void renderGoldenOverlay(BufferBuilder b, Matrix4f pose, float cx, float cy, float rx, float ry, double t, float phase) {
        double sweepCycle = (t * 0.65 + phase * 0.2) % 1.0;
        if (sweepCycle < 0.28) {
            float progress = (float) (sweepCycle / 0.28);
            float sx = cx + Mth.lerp(progress, -rx * 0.85F, rx * 0.85F);
            SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 0.8F, cy - ry * 0.8F, sx + 0.8F, cy + ry * 0.8F, OVERLAY_Z, 1.3F, 0xFFF7C2, 165);
        }

        for (int i = 0; i < 3; i++) {
            double angle = t * 1.4 + phase + i * (Math.PI * 2.0 / 3.0);
            float twinkle = 0.5F + 0.5F * (float) Math.sin(t * 7.5 + phase + i * 2.1);
            if (twinkle > 0.30F) {
                float px = cx + (float) Math.cos(angle) * rx;
                float py = cy + (float) Math.sin(angle) * ry;
                int alpha = (int) (125 + 130 * twinkle);
                SmoothVfxRenderer.addSoftStar(b, pose, px, py, OVERLAY_Z, 1.1F + 0.9F * twinkle, 0xFFF6B0, alpha);
            }
        }
    }

    private static void renderFlameOverlay(BufferBuilder b, Matrix4f pose, float cx, float cy, float rx, float ry, double t, float phase) {
        for (int i = 0; i < 5; i++) {
            double life = (t * 1.65 + phase * 0.3 + i * 0.2) % 1.0;
            float baseX = ((i - 2) * 0.42F) * rx;
            float sway = (float) Math.sin(t * 8.0 + i * 1.9 + phase) * 0.9F;
            float px = cx + baseX + sway;
            float py = cy + Mth.lerp((float) life, ry * 0.95F, -ry * 1.15F);

            int rgb = life < 0.35 ? 0xFFF7A8 : (life < 0.72 ? 0xFF8C24 : 0xE63946);
            int alpha = (int) (240 * (1.0 - life * life));
            float r = (float) (1.35 - life * 0.45);
            SmoothVfxRenderer.addRadialGlow(b, pose, px, py, OVERLAY_Z, r, r * 1.35F, rgb, alpha, 10);
        }
    }

    private static void renderElectricOverlay(BufferBuilder b, Matrix4f pose, float cx, float cy, float rx, float ry, double t, float phase) {
        int frame = (int) (t * 15.0 + phase * 7.0);
        for (int k = 0; k < 2; k++) {
            int seed = hash(frame * 131 + k * 37);
            float startAngle = (seed & 255) / 255.0F * Mth.TWO_PI;
            float x0 = cx + Mth.cos(startAngle) * rx;
            float y0 = cy + Mth.sin(startAngle) * ry;

            float midAngle = startAngle + (((seed >> 8) & 1) == 0 ? 0.65F : -0.65F);
            float x1 = cx + Mth.cos(midAngle) * (rx * 0.72F);
            float y1 = cy + Mth.sin(midAngle) * (ry * 0.72F);

            float endAngle = midAngle + (((seed >> 9) & 1) == 0 ? 0.55F : -0.55F);
            float x2 = cx + Mth.cos(endAngle) * rx;
            float y2 = cy + Mth.sin(endAngle) * ry;

            SmoothVfxRenderer.addGlowingSegment(b, pose, x0, y0, x1, y1, OVERLAY_Z, 1.1F, 0x56E8FF, 210);
            SmoothVfxRenderer.addGlowingSegment(b, pose, x1, y1, x2, y2, OVERLAY_Z, 0.9F, 0xFFFFFF, 240);
            SmoothVfxRenderer.addSoftStar(b, pose, x1, y1, OVERLAY_Z, 1.5F, 0xFFFFFF, 235);
        }
    }

    private static void renderCosmicOverlay(BufferBuilder b, Matrix4f pose, float cx, float cy, float rx, float ry, double t, float phase) {
        double sweepCycle = (t * 0.75 + phase * 0.2) % 1.0;
        if (sweepCycle < 0.25) {
            float progress = (float) (sweepCycle / 0.25);
            float sx = cx + Mth.lerp(progress, -rx, rx);
            SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 0.9F, cy - ry * 0.85F, sx + 0.9F, cy + ry * 0.85F, OVERLAY_Z, 1.4F, 0xE0FBFF, 180);
        }

        double a1 = t * 3.1 + phase;
        float x1 = cx + (float) Math.cos(a1) * (rx * 1.05F);
        float y1 = cy + (float) Math.sin(a1) * (ry * 0.85F) + (float) Math.cos(a1) * 0.75F;
        SmoothVfxRenderer.addRadialGlow(b, pose, x1, y1, OVERLAY_Z, 1.6F, 1.6F, 0xFF6BFF, 150, 10);
        SmoothVfxRenderer.addSoftStar(b, pose, x1, y1, OVERLAY_Z, 2.0F, 0xFF9BFF, 245);

        double a2 = -t * 2.7 + phase + Math.PI * 0.66;
        float x2 = cx + (float) Math.cos(a2) * (rx * 1.05F);
        float y2 = cy + (float) Math.sin(a2) * (ry * 0.85F) - (float) Math.cos(a2) * 0.75F;
        SmoothVfxRenderer.addRadialGlow(b, pose, x2, y2, OVERLAY_Z, 1.5F, 1.5F, 0x7CF5FF, 145, 10);
        SmoothVfxRenderer.addSoftStar(b, pose, x2, y2, OVERLAY_Z, 1.9F, 0xB8FBFF, 240);

        double a3 = t * 4.0 + phase + Math.PI * 1.33;
        float x3 = cx + (float) Math.cos(a3) * (rx * 0.75F);
        float y3 = cy + (float) Math.sin(a3) * (ry * 0.95F);
        SmoothVfxRenderer.addSoftStar(b, pose, x3, y3, OVERLAY_Z, 1.7F, 0xFFFFFF, 245);

        for (int i = 0; i < 4; i++) {
            float twinkle = 0.5F + 0.5F * (float) Math.sin(t * 7.2 + phase + i * 1.57);
            if (twinkle > 0.35F) {
                float sx = cx + ((i & 1) == 0 ? -0.92F : 0.92F) * rx;
                float sy = cy + (i < 2 ? -0.88F : 0.88F) * ry;
                int alpha = (int) (255 * ((twinkle - 0.35F) / 0.65F));
                int starRgb = (i % 2 == 0) ? 0xFFFFFF : 0xFFE6FF;
                SmoothVfxRenderer.addSoftStar(b, pose, sx, sy, OVERLAY_Z, 1.2F + 1.0F * twinkle, starRgb, alpha);
            }
        }
    }

    private static int hash(int x) {
        x = ((x >>> 16) ^ x) * 0x45d9f3b;
        x = ((x >>> 16) ^ x) * 0x45d9f3b;
        return (x >>> 16) ^ x;
    }
}
