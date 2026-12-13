package com.flexurloot.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public final class SmoothVfxRenderer {
    private SmoothVfxRenderer() {
    }

    public static void drawPass(GuiGraphics guiGraphics, boolean additive, PassDrawer drawer) {
        guiGraphics.flush();
        Matrix4f pose = guiGraphics.pose().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }

        try {
            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            drawer.draw(builder, pose);
            MeshData mesh = builder.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        }
    }

    /**
     * Smooth 2-stage radial bloom fading to 0 alpha at the outer boundary (no rectangular edges or banding).
     */
    public static void addRadialGlow(
            BufferBuilder b,
            Matrix4f pose,
            float cx,
            float cy,
            float z,
            float rx,
            float ry,
            int rgb,
            int centerAlpha,
            int segments
    ) {
        if (centerAlpha <= 1 || rx <= 0.0F || ry <= 0.0F) {
            return;
        }
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int aCenter = Mth.clamp(centerAlpha, 0, 255);
        int aMid = Mth.clamp((int) (centerAlpha * 0.36F), 0, 255);
        float rxMid = rx * 0.46F;
        float ryMid = ry * 0.46F;

        float step = Mth.TWO_PI / segments;
        float cosStep = Mth.cos(step);
        float sinStep = Mth.sin(step);
        float c0 = 1.0F;
        float s0 = 0.0F;

        for (int i = 0; i < segments; i++) {
            float c1 = (i + 1 == segments) ? 1.0F : (c0 * cosStep - s0 * sinStep);
            float s1 = (i + 1 == segments) ? 0.0F : (s0 * cosStep + c0 * sinStep);

            float mx0 = cx + c0 * rxMid;
            float my0 = cy + s0 * ryMid;
            float mx1 = cx + c1 * rxMid;
            float my1 = cy + s1 * ryMid;

            float ox0 = cx + c0 * rx;
            float oy0 = cy + s0 * ry;
            float ox1 = cx + c1 * rx;
            float oy1 = cy + s1 * ry;

            // Inner core fan triangle (center -> mid0 -> mid1)
            b.addVertex(pose, cx, cy, z).setColor(r, g, bl, aCenter);
            b.addVertex(pose, mx0, my0, z).setColor(r, g, bl, aMid);
            b.addVertex(pose, mx1, my1, z).setColor(r, g, bl, aMid);

            // Outer smooth feathering band (mid -> outer at 0 alpha)
            b.addVertex(pose, mx0, my0, z).setColor(r, g, bl, aMid);
            b.addVertex(pose, ox0, oy0, z).setColor(r, g, bl, 0);
            b.addVertex(pose, ox1, oy1, z).setColor(r, g, bl, 0);

            b.addVertex(pose, mx0, my0, z).setColor(r, g, bl, aMid);
            b.addVertex(pose, ox1, oy1, z).setColor(r, g, bl, 0);
            b.addVertex(pose, mx1, my1, z).setColor(r, g, bl, aMid);

            c0 = c1;
            s0 = s1;
        }
    }

    /**
     * Feathered volumetric light ray cone that fades to 0 alpha along BOTH side edges AND at the far tip.
     */
    public static void addFeatheredBeam(
            BufferBuilder b,
            Matrix4f pose,
            float cx,
            float cy,
            float z,
            float angleRad,
            float length,
            float halfAngleRad,
            int rgb,
            int coreAlpha
    ) {
        if (coreAlpha <= 1 || length <= 0.0F) {
            return;
        }
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int a0 = Mth.clamp(coreAlpha, 0, 255);
        int aMid = Mth.clamp((int) (coreAlpha * 0.42F), 0, 255);

        float cosC = Mth.cos(angleRad);
        float sinC = Mth.sin(angleRad);
        float cosL = Mth.cos(angleRad - halfAngleRad);
        float sinL = Mth.sin(angleRad - halfAngleRad);
        float cosR = Mth.cos(angleRad + halfAngleRad);
        float sinR = Mth.sin(angleRad + halfAngleRad);

        float midLen = length * 0.48F;

        float midCx = cx + cosC * midLen;
        float midCy = cy + sinC * midLen;
        float tipCx = cx + cosC * length;
        float tipCy = cy + sinC * length;

        float midLx = cx + cosL * midLen;
        float midLy = cy + sinL * midLen;
        float tipLx = cx + cosL * length;
        float tipLy = cy + sinL * length;

        float midRx = cx + cosR * midLen;
        float midRy = cy + sinR * midLen;
        float tipRx = cx + cosR * length;
        float tipRy = cy + sinR * length;

        // Left feathered half
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a0);
        b.addVertex(pose, midLx, midLy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, midCx, midCy, z).setColor(r, g, bl, aMid);

        b.addVertex(pose, midCx, midCy, z).setColor(r, g, bl, aMid);
        b.addVertex(pose, midLx, midLy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, tipLx, tipLy, z).setColor(r, g, bl, 0);

        b.addVertex(pose, midCx, midCy, z).setColor(r, g, bl, aMid);
        b.addVertex(pose, tipLx, tipLy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, tipCx, tipCy, z).setColor(r, g, bl, 0);

        // Right feathered half
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a0);
        b.addVertex(pose, midCx, midCy, z).setColor(r, g, bl, aMid);
        b.addVertex(pose, midRx, midRy, z).setColor(r, g, bl, 0);

        b.addVertex(pose, midCx, midCy, z).setColor(r, g, bl, aMid);
        b.addVertex(pose, tipCx, tipCy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, tipRx, tipRy, z).setColor(r, g, bl, 0);

        b.addVertex(pose, midCx, midCy, z).setColor(r, g, bl, aMid);
        b.addVertex(pose, tipRx, tipRy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, midRx, midRy, z).setColor(r, g, bl, 0);
    }

    /**
     * Continuous smooth glowing circular ring with feathered inner and outer edges (zero dots or raw seams).
     */
    public static void addSmoothRing(
            BufferBuilder b,
            Matrix4f pose,
            float cx,
            float cy,
            float z,
            float radius,
            float innerFeather,
            float outerFeather,
            int rgb,
            int peakAlpha,
            int segments
    ) {
        if (peakAlpha <= 1 || radius <= 0.0F) {
            return;
        }
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int aPeak = Mth.clamp(peakAlpha, 0, 255);

        float rIn = Math.max(0.0F, radius - innerFeather);
        float rOut = radius + outerFeather;
        float step = Mth.TWO_PI / segments;
        float cosStep = Mth.cos(step);
        float sinStep = Mth.sin(step);
        float c0 = 1.0F;
        float s0 = 0.0F;

        for (int i = 0; i < segments; i++) {
            float c1 = (i + 1 == segments) ? 1.0F : (c0 * cosStep - s0 * sinStep);
            float s1 = (i + 1 == segments) ? 0.0F : (s0 * cosStep + c0 * sinStep);

            float ix0 = cx + c0 * rIn;
            float iy0 = cy + s0 * rIn;
            float ix1 = cx + c1 * rIn;
            float iy1 = cy + s1 * rIn;

            float mx0 = cx + c0 * radius;
            float my0 = cy + s0 * radius;
            float mx1 = cx + c1 * radius;
            float my1 = cy + s1 * radius;

            float ox0 = cx + c0 * rOut;
            float oy0 = cy + s0 * rOut;
            float ox1 = cx + c1 * rOut;
            float oy1 = cy + s1 * rOut;

            // Inner fade (0 -> peak)
            b.addVertex(pose, ix0, iy0, z).setColor(r, g, bl, 0);
            b.addVertex(pose, mx0, my0, z).setColor(r, g, bl, aPeak);
            b.addVertex(pose, mx1, my1, z).setColor(r, g, bl, aPeak);

            b.addVertex(pose, ix0, iy0, z).setColor(r, g, bl, 0);
            b.addVertex(pose, mx1, my1, z).setColor(r, g, bl, aPeak);
            b.addVertex(pose, ix1, iy1, z).setColor(r, g, bl, 0);

            // Outer fade (peak -> 0)
            b.addVertex(pose, mx0, my0, z).setColor(r, g, bl, aPeak);
            b.addVertex(pose, ox0, oy0, z).setColor(r, g, bl, 0);
            b.addVertex(pose, ox1, oy1, z).setColor(r, g, bl, 0);

            b.addVertex(pose, mx0, my0, z).setColor(r, g, bl, aPeak);
            b.addVertex(pose, ox1, oy1, z).setColor(r, g, bl, 0);
            b.addVertex(pose, mx1, my1, z).setColor(r, g, bl, aPeak);

            c0 = c1;
            s0 = s1;
        }
    }

    /**
     * Mitered 4-side screen edge vignette with smooth GPU vertex-color falloff to 0 alpha (zero banding).
     */
    public static void addSmoothEdgeVignette(
            BufferBuilder b,
            Matrix4f pose,
            float w,
            float h,
            float z,
            float thickness,
            int rgb,
            int edgeAlpha
    ) {
        if (edgeAlpha <= 1 || thickness <= 0.0F) {
            return;
        }
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int a = Mth.clamp(edgeAlpha, 0, 255);
        float t = Math.min(thickness, Math.min(w, h) * 0.45F);

        // Top mitered trapezoid
        addQuad(b, pose, 0, 0, r, g, bl, a, w, 0, r, g, bl, a, w - t, t, r, g, bl, 0, t, t, r, g, bl, 0, z);
        // Bottom mitered trapezoid
        addQuad(b, pose, t, h - t, r, g, bl, 0, w - t, h - t, r, g, bl, 0, w, h, r, g, bl, a, 0, h, r, g, bl, a, z);
        // Left mitered trapezoid
        addQuad(b, pose, 0, 0, r, g, bl, a, t, t, r, g, bl, 0, t, h - t, r, g, bl, 0, 0, h, r, g, bl, a, z);
        // Right mitered trapezoid
        addQuad(b, pose, w - t, t, r, g, bl, 0, w, 0, r, g, bl, a, w, h, r, g, bl, a, w - t, h - t, r, g, bl, 0, z);
    }

    public static void addVerticalGradient(
            BufferBuilder b,
            Matrix4f pose,
            float x0,
            float y0,
            float x1,
            float y1,
            float z,
            int rgb,
            int topAlpha,
            int bottomAlpha
    ) {
        if (topAlpha <= 1 && bottomAlpha <= 1) {
            return;
        }
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int aTop = Mth.clamp(topAlpha, 0, 255);
        int aBot = Mth.clamp(bottomAlpha, 0, 255);
        addQuad(b, pose, x0, y0, r, g, bl, aTop, x1, y0, r, g, bl, aTop, x1, y1, r, g, bl, aBot, x0, y1, r, g, bl, aBot, z);
    }

    /**
     * Smooth horizontally feathered rectangle (fades to 0 alpha on both left and right edges).
     */
    public static void addHorizontallyFeatheredBar(
            BufferBuilder b,
            Matrix4f pose,
            float cx,
            float y0,
            float y1,
            float solidHalfW,
            float fadeEdgeW,
            float z,
            int rgb,
            int centerAlpha
    ) {
        if (centerAlpha <= 1) {
            return;
        }
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int a = Mth.clamp(centerAlpha, 0, 255);

        float xL0 = cx - solidHalfW - fadeEdgeW;
        float xL1 = cx - solidHalfW;
        float xR0 = cx + solidHalfW;
        float xR1 = cx + solidHalfW + fadeEdgeW;

        // Left feather
        addQuad(b, pose, xL0, y0, r, g, bl, 0, xL1, y0, r, g, bl, a, xL1, y1, r, g, bl, a, xL0, y1, r, g, bl, 0, z);
        // Solid middle
        if (solidHalfW > 0.0F) {
            addQuad(b, pose, xL1, y0, r, g, bl, a, xR0, y0, r, g, bl, a, xR0, y1, r, g, bl, a, xL1, y1, r, g, bl, a, z);
        }
        // Right feather
        addQuad(b, pose, xR0, y0, r, g, bl, a, xR1, y0, r, g, bl, 0, xR1, y1, r, g, bl, 0, xR0, y1, r, g, bl, a, z);
    }

    /**
     * Soft glowing line segment: bright center spine fading smoothly to 0 alpha on both perpendicular sides.
     */
    public static void addGlowingSegment(
            BufferBuilder b,
            Matrix4f pose,
            float x0,
            float y0,
            float x1,
            float y1,
            float z,
            float halfWidth,
            int rgb,
            int coreAlpha
    ) {
        if (coreAlpha <= 1 || halfWidth <= 0.0F) {
            return;
        }
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 0.05F) {
            return;
        }
        float nx = (-dy / len) * halfWidth;
        float ny = (dx / len) * halfWidth;

        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int a = Mth.clamp(coreAlpha, 0, 255);

        // Left glow strip (edge 0 -> spine a)
        addQuad(b, pose,
                x0 + nx, y0 + ny, r, g, bl, 0,
                x1 + nx, y1 + ny, r, g, bl, 0,
                x1, y1, r, g, bl, a,
                x0, y0, r, g, bl, a, z);
        // Right glow strip (spine a -> edge 0)
        addQuad(b, pose,
                x0, y0, r, g, bl, a,
                x1, y1, r, g, bl, a,
                x1 - nx, y1 - ny, r, g, bl, 0,
                x0 - nx, y0 - ny, r, g, bl, 0, z);
    }

    /**
     * Draws a partial or full glowing polyline trace along waypoints {@code (xs[i], ys[i])} between
     * normalized arc-length fractions {@code [startFrac, endFrac]}. Renders an outer colored glow
     * spine, a crisp bright core spine, subtle glowing corner nodes at bends, and an optional
     * leading spark at the head of the trace.
     */
    public static void addGlowingPolyline(
            BufferBuilder b,
            Matrix4f pose,
            float[] xs,
            float[] ys,
            int count,
            float startFrac,
            float endFrac,
            float z,
            float halfWidth,
            int outerRgb,
            int coreRgb,
            int alpha,
            boolean drawCornerNodes,
            boolean drawTipSpark
    ) {
        if (alpha <= 1 || count < 2 || halfWidth <= 0.0F) {
            return;
        }
        float clampedStart = Mth.clamp(startFrac, 0.0F, 1.0F);
        float clampedEnd = Mth.clamp(endFrac, 0.0F, 1.0F);
        if (clampedEnd - clampedStart <= 0.001F) {
            return;
        }

        float totalLen = 0.0F;
        for (int i = 0; i < count - 1; i++) {
            float dx = xs[i + 1] - xs[i];
            float dy = ys[i + 1] - ys[i];
            totalLen += Mth.sqrt(dx * dx + dy * dy);
        }
        if (totalLen < 0.05F) {
            return;
        }

        float startDist = clampedStart * totalLen;
        float endDist = clampedEnd * totalLen;
        float walked = 0.0F;
        float tipX = xs[0];
        float tipY = ys[0];
        boolean hasTip = false;

        int outerAlpha = Mth.clamp((int) (alpha * 0.62F), 0, 255);
        int coreAlpha = Mth.clamp(alpha, 0, 255);
        float outerHalfW = halfWidth * 2.15F;
        float coreHalfW = Math.max(0.65F, halfWidth * 0.72F);

        for (int i = 0; i < count - 1; i++) {
            float x0 = xs[i];
            float y0 = ys[i];
            float x1 = xs[i + 1];
            float y1 = ys[i + 1];
            float dx = x1 - x0;
            float dy = y1 - y0;
            float segLen = Mth.sqrt(dx * dx + dy * dy);
            if (segLen < 0.05F) {
                continue;
            }

            float segStart = walked;
            float segEnd = walked + segLen;
            walked = segEnd;

            if (segEnd <= startDist || segStart >= endDist) {
                continue;
            }

            float t0 = Math.max(0.0F, (startDist - segStart) / segLen);
            float t1 = Math.min(1.0F, (endDist - segStart) / segLen);
            float sx = Mth.lerp(t0, x0, x1);
            float sy = Mth.lerp(t0, y0, y1);
            float ex = Mth.lerp(t1, x0, x1);
            float ey = Mth.lerp(t1, y0, y1);

            addGlowingSegment(b, pose, sx, sy, ex, ey, z, outerHalfW, outerRgb, outerAlpha);
            addGlowingSegment(b, pose, sx, sy, ex, ey, z, coreHalfW, coreRgb, coreAlpha);

            if (drawCornerNodes && i > 0 && segStart >= startDist && segStart <= endDist) {
                addRadialGlow(b, pose, x0, y0, z, halfWidth * 2.6F, halfWidth * 2.6F, outerRgb, outerAlpha, 10);
                addSoftStar(b, pose, x0, y0, z, halfWidth * 2.4F, coreRgb, coreAlpha);
            }

            tipX = ex;
            tipY = ey;
            hasTip = true;
        }

        if (drawTipSpark && hasTip && clampedEnd < 0.995F) {
            addRadialGlow(b, pose, tipX, tipY, z, halfWidth * 3.4F, halfWidth * 3.4F, outerRgb, coreAlpha, 12);
            addSoftStar(b, pose, tipX, tipY, z, halfWidth * 3.6F, coreRgb, coreAlpha);
        }
    }

    /**
     * Smooth 4-pointed star sparkle fading to 0 alpha at every tip.
     */
    public static void addSoftStar(
            BufferBuilder b,
            Matrix4f pose,
            float cx,
            float cy,
            float z,
            float radius,
            int rgb,
            int alpha
    ) {
        if (alpha <= 1 || radius <= 0.0F) {
            return;
        }
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int bl = rgb & 0xFF;
        int a = Mth.clamp(alpha, 0, 255);
        float waist = radius * 0.24F;

        // 4 diamond arms fading from center (a) to tip (0)
        // Top
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx - waist, cy - waist, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx, cy - radius, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx, cy - radius, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx + waist, cy - waist, z).setColor(r, g, bl, 0);
        // Right
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx + waist, cy - waist, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx + radius, cy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx + radius, cy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx + waist, cy + waist, z).setColor(r, g, bl, 0);
        // Bottom
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx + waist, cy + waist, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx, cy + radius, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx, cy + radius, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx - waist, cy + waist, z).setColor(r, g, bl, 0);
        // Left
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx - waist, cy + waist, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx - radius, cy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx, cy, z).setColor(r, g, bl, a);
        b.addVertex(pose, cx - radius, cy, z).setColor(r, g, bl, 0);
        b.addVertex(pose, cx - waist, cy - waist, z).setColor(r, g, bl, 0);
    }

    private static void addQuad(
            BufferBuilder b,
            Matrix4f pose,
            float x0, float y0, int r0, int g0, int b0, int a0,
            float x1, float y1, int r1, int g1, int b1, int a1,
            float x2, float y2, int r2, int g2, int b2, int a2,
            float x3, float y3, int r3, int g3, int b3, int a3,
            float z
    ) {
        b.addVertex(pose, x0, y0, z).setColor(r0, g0, b0, a0);
        b.addVertex(pose, x1, y1, z).setColor(r1, g1, b1, a1);
        b.addVertex(pose, x2, y2, z).setColor(r2, g2, b2, a2);

        b.addVertex(pose, x0, y0, z).setColor(r0, g0, b0, a0);
        b.addVertex(pose, x2, y2, z).setColor(r2, g2, b2, a2);
        b.addVertex(pose, x3, y3, z).setColor(r3, g3, b3, a3);
    }

    @FunctionalInterface
    public interface PassDrawer {
        void draw(BufferBuilder builder, Matrix4f pose);
    }
}
