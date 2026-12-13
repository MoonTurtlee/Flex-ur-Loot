package com.flexurloot.client;

import com.flexurloot.flex.FlexEffect;
import com.mojang.blaze3d.vertex.BufferBuilder;
import org.joml.Matrix4f;

import static net.minecraft.util.Mth.*;

/**
 * Vector artwork for one frame. Distances are measured outwards from the center
 * of the HUD, so both halves meet even after changing the GUI scale.
 */
final class ShowcaseArt {
    private static final float Z = 300;
    private static final float HIT = ShowcaseEntrance.IMPACT;
    // Render-thread scratch space. The two halves are emitted sequentially.
    private static final float[] TRACK_X = new float[8];
    private static final float[] TRACK_Y = new float[8];

    private final BufferBuilder b;
    private final Matrix4f pose;
    private final FlexShowcaseVariants.Spec spec;
    private final float cx, top, bottom, mid, half, space;
    private final float time, phase, opacity, gather, open, settle;
    private final int variant, dark, outer, midColor, accent, light, alt;
    private int side;

    ShowcaseArt(BufferBuilder b, Matrix4f pose, FlexShowcaseVariants.Spec spec,
                float cx, float top, float bottom, float half, float time, float phase, float opacity) {
        this.b = b;
        this.pose = pose;
        this.spec = spec;
        this.cx = cx;
        this.top = top;
        this.bottom = bottom;
        this.mid = (top + bottom) * 0.5F;
        this.half = half;
        this.space = Math.min(86, cx - half - 3);
        this.time = time;
        this.phase = phase;
        this.opacity = opacity;
        gather = smooth(0, HIT);
        open = smooth(HIT - 0.08F, 0.83F);
        settle = smooth(0.64F, 1);
        variant = spec.index();
        dark = spec.bgTintRgb();
        outer = spec.outerRgb();
        midColor = spec.midRgb();
        accent = spec.accentRgb();
        light = spec.coreRgb();
        alt = spec.secondaryRgb();
    }

    void draw(FlexEffect effect) {
        if (opacity < 0.01F) return;
        for (side = -1; side <= 1; side += 2) {
            switch (effect) {
                case EMERALD -> emerald();
                case GOLDEN -> golden();
                case FLAME -> flame();
                case ELECTRIC -> electric();
                case COSMIC -> cosmic();
                default -> {}
            }
        }
    }

    private void emerald() {
        // Dew condenses into two flying gems, then splits into a spray of cut leaves.
        float flight = 1 - smooth(HIT, 0.63F);
        if (variant == 1 || variant == 6) {
            for (int i = 0; i < 4; i++) {
                float fall = smooth(i * 0.05F, HIT + i * 0.04F);
                float x = (0.26F + i * 0.24F) * half + sin(fall * PI) * 5;
                float y = lerp(fall, 1, mid);
                glow(x, y, 7, 12, midColor, 132 * flight);
                gem(x, y, 2.2F, 5, flight);
            }
        } else if (variant == 4 || variant == 9) {
            for (int i = 0; i < 5; i++) {
                float a = (i - 2) * 0.73F;
                float r = 6 + 18 * gather;
                shard(0, mid, r * cos(a), mid + r * sin(a), 3 * gather, flight);
            }
        } else {
            float seedX = (1 - gather) * Math.min(half + 50, cx - 8);
            float seedY = lerp(gather, 6, mid) + 10 * sin(PI * gather);
            glow(seedX, seedY, 13, 10, midColor, 130 * flight);
            gem(seedX, seedY, 3.5F, 6, flight);
        }
        if (open <= 0) return;
        float root = half + 2;
        float width = Math.min(34, space - 3);
        float sway = sin(time * 2.7F + variant) * 1.5F;
        boolean crystal = variant == 2 || variant == 5 || variant == 8;
        glow(root + 7, mid, width, 20, outer, 136 * open);
        int count = crystal ? 5 : variant == 3 || variant == 9 ? 4 : 3;
        for (int i = 0; i < count; i++) {
            float u = i / (float) (count - 1);
            float sprout = smooth(0.4F + u * 0.22F, 0.74F + u * 0.26F);
            float dx = width * (0.37F + 0.61F * sin(u * PI)) * sprout;
            float dy = lerp(u, -18, 13) * sprout + sway;
            if (crystal) {
                shard(root, mid + 3, root + dx, mid + dy, 4 * sprout, open);
            } else {
                plume(root, mid + 3, root + dx * 0.53F, mid + dy * 0.52F + 7 * sprout,
                        root + dx, mid + dy - 2, 4.5F * sprout, midColor, u < 0.5F ? alt : light, open);
            }
        }
        gem(root, mid + 2, 4 * open, 7 * open, open);
        for (int i = 0; i < 4; i++) {
            float u = (time * 0.51F + i * 0.25F) % 1;
            float x = root + (0.5F + 0.4F * sin(i * 2 + u * PI)) * width;
            float y = lerp(variant == 6 ? u : 1 - u, top - 8, bottom);
            star(x, y, 2.6F, spec.sparkRgb(), 215 * sin(PI * u) * settle);
        }
    }

    private void golden() {
        // An embossed half sun rises above the name. Its two laurels open feather by feather.
        boolean crown = variant == 1 || variant == 5 || variant == 8;
        float sunY = lerp(open, mid, top - 1);
        float sunR = (variant == 3 ? 11 : 8) * smooth(0, HIT);
        if (side > 0) {
            glow(0, sunY, 42, 19, outer, 184);
            glow(0, sunY, 26, 14, midColor, 135);
            if (crown) {
                for (int i = -2; i <= 2; i++) {
                    float rise = smooth(Math.abs(i) * 0.09F, HIT + Math.abs(i) * 0.11F);
                    float height = (18 - Math.abs(i) * 3) * rise;
                    shard(i * 6, sunY + 1, i * 10, sunY - height, 5 * rise, rise);
                    star(i * 10, sunY - height, 4, light, 255 * rise);
                }
            } else {
                int rays = spec.rayCount() + 3;
                for (int i = 0; i < rays; i++) {
                    float a = PI * i / (rays - 1);
                    float length = (i % 2 == 0 ? 18 : 13) * gather * (0.93F + 0.07F * cos(3 * time + i));
                    shard(cos(a) * sunR, sunY - sin(a) * sunR, cos(a) * length, sunY - sin(a) * length,
                            variant == 4 ? 2.3F : 1.3F, gather);
                }
                arc(0, sunY, sunR, sunR, 0, PI, PI + PI * gather, 1.6F, light, 245);
                if (variant != 3) {
                    glow(0, sunY - 2, 9, 7, accent, 215);
                    star(0, sunY - 3, 8, light, 255 * gather);
                }
            }
        }
        float width = Math.min(52, space * 0.78F);
        float root = half - 1;
        if (variant == 2 || variant == 4 || variant == 7) {
            // A folding fan instead of the laurel, opening from bottom to top.
            for (int i = 0; i < 6; i++) {
                float grow = smooth(0.21F + i * 0.09F, 0.55F + i * 0.09F);
                float a = (0.32F * i - 0.55F) * grow;
                float dx = width * cos(a) * grow;
                float dy = -26 * sin(a);
                plume(root, mid + 4, root + dx * 0.68F, mid + dy * 0.62F + 8,
                        root + dx, mid + dy + 3, 4.4F * grow, midColor, i % 2 == 0 ? light : alt, grow);
                star(root + dx, mid + dy + 3, 4, light, 240 * grow);
            }
            gem(root, mid + 4, 3 * open, 6 * open, open);
            return;
        }
        float arcY = bottom - 3;
        float arcH = variant == 9 ? 18 : 31;
        float curl = smooth(0.18F, 0.88F);
        arc(root, arcY - arcH, width, arcH, 0, PI / 2, PI / 2 - 1.52F * curl, 1.5F, accent, 218 * curl);
        int leaves = variant == 1 || variant == 8 ? 7 : 5;
        for (int i = 0; i < leaves; i++) {
            float u = (i + 0.35F) / leaves;
            float grow = smooth(0.27F + u * 0.42F, 0.55F + u * 0.45F);
            float a = u * 1.38F;
            float x = root + width * sin(a);
            float y = arcY - arcH * (1 - cos(a));
            float dx = width * 0.21F * grow;
            float dy = (10 + 5 * u) * grow;
            plume(x, y, x - dx * 0.12F, y - dy * 0.85F, x - dx * 0.55F, y - dy,
                    2.9F * grow, outer, light, grow);
            plume(x, y, x + dx, y - 1, x + dx * 1.45F, y - dy * 0.58F,
                    2.5F * grow, midColor, alt, grow);
            if (variant == 6) {
                float life = (time * 0.5F + u) % 1;
                star(x, y + 13 * life, 4, light, 198 * sin(PI * life) * grow);
            }
        }
        float tip = PI / 2 - 1.52F * curl;
        star(root + width * cos(tip), arcY - arcH + arcH * sin(tip), 5, light, 240 * curl);
        gem(half * 0.46F, top, 3.4F * settle, 4.8F * settle, settle);
    }

    private void flame() {
        // Opposing fireballs dive together and roll back up as a pair of flame wings.
        float reach = Math.min(cx - 5, half + 148);
        float x = reach * (1 - gather);
        float y = lerp(gather, 5, mid + 6) + sin(gather * PI) * 14;
        float burn = 1 - smooth(HIT, 0.68F);
        if (burn > 0 && (variant == 2 || variant == 3 || variant == 6)) {
            float a = gather * PI * 1.6F;
            float rx = (1 - gather) * half + 11;
            float ry = 22 * (1 - gather) + 4;
            arc(0, mid, rx, ry, 0, a - 2.7F, a, 5, midColor, 192 * burn);
            arc(0, mid, rx, ry, 0, a - 1.4F, a, 1.6F, light, 246 * burn);
            glow(rx * cos(a), mid + ry * sin(a), 14, 12, accent, 218 * burn);
        } else if (burn > 0 && (variant == 4 || variant == 9)) {
            for (int i = 0; i < 6; i++) {
                float u = smooth(0.026F * i, HIT + 0.018F * i);
                float px = (1 - u) * (i + 1) * half / 6;
                float py = lerp(u, 1, mid + 6);
                shard(px + 4, py - 19, px, py, 2.7F, burn);
                glow(px, py, 9, 10, midColor, 168 * burn);
            }
        } else if (burn > 0) {
            plume(reach, 4, x + (reach - x) * 0.48F, y + 14, x, y, 7 * burn, outer, midColor, burn);
            glow(x, y, 21, 16, midColor, 216 * burn);
            star(x, y, 10, light, 250 * burn);
        }
        if (open <= 0) return;
        float width = Math.min(space * 0.86F, variant == 5 || variant == 8 ? 78 : 58);
        float root = half - 3;
        float base = bottom - 4;
        float swell = sin(PI * smooth(HIT, 1.28F));
        glow(root + width * 0.31F, mid, width * 0.94F, 27, outer, (155 + 55 * swell) * open);
        int tongues = variant == 5 ? 7 : variant == 4 ? 3 : 5;
        for (int i = tongues - 1; i >= 0; i--) {
            float u = i / (float) (tongues - 1);
            float grow = smooth(0.38F + 0.22F * u, 0.69F + 0.31F * u);
            float wave = sin(time * 4.2F + 5 * u + variant + side * 0.42F);
            float dx = width * (0.18F + u * 0.82F) * grow;
            float height = (22 + 12 * sin(u * PI) + wave * 4 + swell * 6) * grow;
            if (variant == 5 || variant == 7) height *= 0.42F + u * 0.72F;
            float foot = root + width * u * 0.25F;
            float tipX = root + dx;
            float tipY = base - height;
            float bend = (variant == 2 || variant == 6 ? wave * 0.6F : 0.16F * wave) + 0.34F;
            float control = foot + (tipX - foot) * (1 + bend);
            plume(foot, base, control, base - height * 0.33F, tipX, tipY,
                    7.4F * grow, i % 2 == 0 ? outer : alt, midColor, grow);
            plume(foot, base, control, base - height * 0.38F, tipX, tipY + height * 0.28F,
                    3.5F * grow, midColor, light, grow * 0.9F);
        }
        for (int i = 0; i < 9; i++) {
            float life = (time * 0.74F + i * 0.618F) % 1;
            float drift = variant == 7 ? life : sin(i * 5 + time * 2) * 0.24F;
            float px = root + width * (0.21F + i * 0.069F + drift * 0.35F);
            float py = base - 9 - 38 * life;
            float r = (variant == 4 ? 2.4F : 1.2F) * sin(PI * life);
            shard(px, py + 2 * r, px + r, py - r, r, open * sin(PI * life));
        }
        // The narrow central crest stays above the lettering.
        plume(0, top + 1, 13, top - 5, 6 + 3 * sin(3 * time), top - 15 * settle,
                4 * settle, outer, accent, settle);
        if (side > 0) gem(0, top - 3, 3 * settle, 7 * settle, settle);
    }

    private void electric() {
        // Retain the right-angled circuit traces here. The return stroke branches once,
        // with a fixed profile per variant instead of randomizing the bolt every frame.
        float socket = half + Math.min(16, space * 0.46F);
        float span = cx - socket - 3;
        float charge = smooth(0.19F, 0.52F);
        float release = smooth(0.56F, 1.22F);
        boolean coils = variant == 1 || variant == 4 || variant == 8;
        if (coils) {
            for (int i = 0; i < 3; i++) {
                float wind = smooth(i * 0.07F, HIT + i * 0.08F);
                float rx = 9 + (1 - wind) * Math.min(63, span - 9);
                float ry = 9 + (1 - wind) * 13;
                arc(socket, mid, rx, ry, 0, PI * i, PI * i + TWO_PI * wind, 2,
                        i % 2 == 0 ? alt : midColor, 225 * (1 - open));
            }
        } else {
            for (int i = 0; i < 3; i++) {
                float y = mid + (i - 1) * 13;
                float turn = socket + span * (0.77F - i * 0.25F);
                float startY = 4 + i * 9;
                point(0, cx - 2, startY);
                point(1, turn, startY);
                point(2, turn, y);
                point(3, socket, y);
                point(4, socket, mid);
                float head = smooth(i * 0.07F, 0.35F + i * 0.055F);
                trace(5, release * 0.88F, head, 1.3F, i == 1 ? midColor : alt, 190 - release * 75, true);
            }
        }
        float discharge = smooth(0.22F, HIT) * (1 - smooth(0.49F, 0.67F));
        if (discharge > 0) {
            boolean vertical = variant == 2 || variant == 7;
            for (int i = 0; i <= 7; i++) {
                float u = i / 7F;
                float offset = (i % 2 == 0 ? 1 : -1) * sin(u * PI) * (6 + 4 * sin(i + variant));
                point(i, vertical ? socket + offset : lerp(u, socket, 0),
                        vertical ? lerp(u, 1, mid) : mid + offset);
            }
            trace(8, 0, smooth(0.22F, HIT), 2.2F, midColor, 230 * discharge, false);
            float branchX = (TRACK_X[3] - cx) * side;
            float branchY = TRACK_Y[3];
            plume(branchX, branchY, branchX - 5, branchY - 7, branchX - 22, branchY - 8,
                    1.4F, accent, light, discharge * smooth(0.34F, HIT));
        }
        glow(socket, mid, 25, 22, outer, 210 * charge);
        float r = (10 + (1 - settle) * 4) * charge;
        if (variant == 1 || variant == 8) {
            for (int i = -1; i <= 1; i += 2) {
                arc(socket, mid, r * 1.55F, r * 0.65F, i * 0.84F, 0, TWO_PI * charge, 1.5F, alt, 185);
            }
        }
        int corners = variant == 4 ? 8 : 6;
        for (int i = 0; i < corners; i++) {
            float a = TWO_PI * i / corners + (1 - settle) * PI / 3;
            float next = a + TWO_PI / corners;
            float x = socket + r * cos(a);
            float y = mid + r * sin(a);
            float ex = socket + r * cos(next);
            float ey = mid + r * sin(next);
            tri(socket, mid, dark, x, y, outer, ex, ey, dark, 218 * charge);
            line(x, y, ex, ey, 1.35F, i % 2 == 0 ? light : accent, 225 * charge);
            if (variant == 5 || variant == 9) star(x, y, 3, light, 182 * charge);
        }
        bolt(socket, mid, 0.82F * charge);
        if (side > 0) {
            glow(0, top - 6, 23, 13, midColor, 146 * open);
            bolt(0, top - 7, 1.08F * open);
        }
        for (int i = 0; i < 3; i++) {
            float d = socket + r + 4 + i * 6;
            if (d > cx - 6) break;
            float power = settle * (0.68F + 0.32F * sin(time * 3 - i));
            shard(d, mid + 5, d + 4, mid - 5, 1.8F, power);
        }
    }

    private void bolt(float x, float y, float scale) {
        tri(x + 4 * scale, y - 9 * scale, light, x - 5 * scale, y + scale, accent,
                x + scale, y + scale, light, 250);
        tri(x - 4 * scale, y + 9 * scale, light, x + 5 * scale, y - scale, light,
                x - scale, y - scale, accent, 250);
    }

    private void cosmic() {
        // Two comets spiral into an eclipse. The collapsed disc lifts into the crest
        // while a second, much wider orbit carries a constellation out to each side.
        float radius = (1 - gather) * Math.min(cx - 8, half + 170);
        float angle = gather * (variant == 1 ? TWO_PI : PI) * Math.signum(spec.raySpeed());
        float x = radius * cos(angle);
        float y = mid + (1 - gather) * (side * 28 * sin(angle) - 12);
        float trail = 1 - smooth(HIT, 0.64F);
        if (trail > 0 && (variant == 4 || variant == 7 || variant == 8)) {
            // Curtains of light and falling stars draw down towards the eclipse.
            for (int i = 0; i < 12; i++) {
                float fall = smooth(0.018F * i, HIT + i * 0.012F);
                float px = (0.07F + 0.08F * i) * half * (1 - fall * 0.65F);
                float py = fall * (mid + 7 * sin(i + time));
                float tail = variant == 7 ? 26 : 5 * sin(i);
                plume(px + tail, 0, px + tail * 0.4F, py * 0.6F, px, py,
                        variant == 7 ? 1.2F : 5.4F, outer, i % 2 == 0 ? alt : midColor, trail * 0.77F);
                star(px, py, 5, light, 226 * trail);
            }
        } else if (trail > 0) {
            int tint = side > 0 ? alt : midColor;
            for (int i = 1; i <= 3; i++) {
                float a = angle - Math.signum(angle) * i * 0.43F;
                float distance = Math.min(cx, radius + i * (34 + 36 * (1 - gather)));
                plume(distance * cos(a), mid + side * 26 * sin(a) - 8,
                        distance * cos((angle + a) / 2), y + side * 15 * sin(a),
                        x, y, (5 - i) * trail, outer, tint, trail * 0.72F);
            }
            glow(x, y, 27, 15, tint, 184 * trail);
            star(x, y, 11, light, 255 * trail);
        }

        float cy = lerp(open, mid, top - 11);
        float size = smooth(0.08F, 0.38F) * lerp(open, 17, 8.5F);
        if (side > 0 && size > 0) {
            glow(0, cy, size * 3.5F, size * 1.94F, midColor, 188 * gather);
            // Solid umbra, bright rim and an inclined accretion disk.
            for (int i = 0; i < 32; i++) {
                float a = TWO_PI * i / 32;
                float end = TWO_PI * (i + 1) / 32;
                tri(0, cy, dark, size * cos(a), cy + size * sin(a), dark,
                        size * cos(end), cy + size * sin(end), dark, 254 * gather);
            }
            arc(0, cy, size, size, 0, 0, TWO_PI, 2.3F, accent, 252 * gather);
            arc(0, cy, size * 2.3F, size * 0.45F, -0.2F, -0.36F, PI + 0.36F, 1.6F, alt, 235 * gather);
            if (variant != 3 && variant != 5) star(0, cy, 6, light, 240 * settle);
            if (variant == 2 || variant == 8) {
                glow(0, cy, 3, 22, light, 154 * gather);
            }
        }
        if (open <= 0) return;
        float width = Math.min(space - 3, 79);
        float root = half - 3;
        float planet = root + width * 0.34F;
        float drift = sin(time * 1.85F + variant) * 2;
        float tilt = -0.27F + 0.11F * sin(time * 1.46F);
        glow(planet, mid, width * 1.22F, 28, outer, 205 * open);
        glow(planet, mid, width * 0.7F, 15, midColor, 135 * open);
        plume(root, mid + 12, planet + width * 0.12F, mid - 8, root + width, top - 5,
                10 * open, outer, midColor, 0.58F * open);
        if (variant == 4 || variant == 8) {
            for (int i = 0; i < 16; i++) {
                float dx = i * width / 16;
                float h = 19 + 9 * sin(i * 0.5F + time * 2);
                glow(root + dx, mid - 6 * sin(i * 0.5F + time), 4, h, i < 9 ? midColor : alt, 105 * open);
            }
        }
        int rings = variant == 6 ? 3 : 2;
        for (int i = 0; i < rings; i++) {
            float turn = smooth(HIT + i * 0.11F, 0.8F + i * 0.1F);
            float rx = width * (0.53F - 0.095F * i);
            float ry = 10 + 3 * i;
            float tiltAngle = i == 0 ? tilt : i == 1 ? -tilt - 0.09F : -0.68F;
            arc(planet, mid + drift, rx, ry, tiltAngle, PI, PI + TWO_PI * turn,
                    1.4F, i == 0 ? alt : accent, 191 * open);
            float a = PI + TWO_PI * turn + (time * (i == 0 ? 0.94F : -1.21F) + variant * 0.17F) * settle;
            float dx = rx * cos(a);
            float dy = ry * sin(a);
            float px = planet + dx * cos(tiltAngle) - dy * sin(tiltAngle);
            float py = mid + drift + dx * sin(tiltAngle) + dy * cos(tiltAngle);
            star(px, py, 5, light, 248 * turn);
        }
        star(planet, mid + drift, 11 + drift, light, 255 * open);
        gem(planet, mid + drift, 3 * open, 5 * open, open);
        float prevX = 0, prevY = top - 11;
        for (int i = 1; i <= 7; i++) {
            float u = i / 7F;
            float px = (half + width * 0.7F) * u;
            float py = top - 12 + 5 * sin(i * 2.48F + variant) + drift + 8 * u * u;
            float rise = smooth(0.48F + 0.38F * u, 0.62F + 0.38F * u);
            line(prevX, prevY, px, py, 1.05F, alt, 131 * rise);
            star(px, py, (i % 2 == 0 ? 3.2F : 5.4F), light, 248 * rise);
            if (variant == 9) gem(px, py, 1.8F * rise, 3 * rise, rise);
            prevX = px;
            prevY = py;
        }
        for (int i = 0; i < 18; i++) {
            float u = (i * 0.618F + time * 0.23F) % 1;
            float px = root + width * (0.5F + 0.49F * sin(i * 13.1F + time * 0.22F));
            float py = lerp(variant == 7 ? u : 1 - u, top - 15, bottom + 5);
            float a = 210 * sin(PI * u) * open;
            if (variant == 7) line(px, py, px + 5, py - 9, 0.95F, alt, a * 0.7F);
            star(px, py, 1.8F + i % 3, i % 2 == 0 ? alt : light, a);
        }
    }

    private float smooth(float start, float end) {
        float u = clamp((phase - start) / (end - start), 0, 1);
        return u * u * (3 - 2 * u);
    }

    private void point(int i, float x, float y) {
        TRACK_X[i] = cx + side * x;
        TRACK_Y[i] = y;
    }

    private void trace(int count, float start, float end, float width, int rgb, float alpha, boolean nodes) {
        SmoothVfxRenderer.addGlowingPolyline(b, pose, TRACK_X, TRACK_Y, count, start, end,
                Z, width, rgb, light, (int) (alpha * opacity), nodes, true);
    }

    private void line(float x, float y, float ex, float ey, float width, int color, float alpha) {
        SmoothVfxRenderer.addGlowingSegment(b, pose, cx + side * x, y, cx + side * ex, ey, Z,
                width, color, (int) (alpha * opacity));
    }

    private void star(float x, float y, float r, int rgb, float alpha) {
        SmoothVfxRenderer.addSoftStar(b, pose, cx + side * x, y, Z, r, rgb, (int) (alpha * opacity));
    }

    private void glow(float x, float y, float rx, float ry, int rgb, float alpha) {
        SmoothVfxRenderer.addRadialGlow(b, pose, cx + side * x, y, Z, rx, ry, rgb, (int) (alpha * opacity), 20);
    }

    private void arc(float x, float y, float rx, float ry, float tilt, float from, float to,
                     float width, int color, float alpha) {
        if (alpha < 1 || rx <= 0 || ry <= 0 || from == to) return;
        float c = cos(tilt), s = sin(tilt);
        int n = Math.max(3, ceil(Math.abs(to - from) * 7));
        float px = 0, py = 0, nx = 0, ny = 0;
        for (int i = 0; i <= n; i++) {
            float a = lerp((float) i / n, from, to);
            float dx = rx * cos(a), dy = ry * sin(a);
            float ex = x + dx * c - dy * s, ey = y + dx * s + dy * c;
            // Use a shared normal at each sample. Disconnected line segments
            // otherwise leave pinholes along the outer perimeter of tight orbits.
            float tx = -rx * sin(a), ty = ry * cos(a);
            float scale = width / Math.max(0.01F, sqrt(tx * tx + ty * ty));
            float ox = (ty * c + tx * s) * scale, oy = (ty * s - tx * c) * scale;
            if (i > 0) {
                int edge = color & 0xFFFFFF;
                int spine = edge | ((int) (alpha * opacity) << 24);
                for (int k = -1; k <= 1; k += 2) {
                    float x0 = cx + side * px, x1 = cx + side * ex;
                    float l = x0 + side * k * nx, r = x1 + side * k * ox;
                    b.addVertex(pose, x0, py, Z).setColor(spine);
                    b.addVertex(pose, l, py + k * ny, Z).setColor(edge);
                    b.addVertex(pose, x1, ey, Z).setColor(spine);
                    b.addVertex(pose, x1, ey, Z).setColor(spine);
                    b.addVertex(pose, l, py + k * ny, Z).setColor(edge);
                    b.addVertex(pose, r, ey + k * oy, Z).setColor(edge);
                }
            }
            nx = ox;
            ny = oy;
            px = ex;
            py = ey;
        }
    }

    private void gem(float x, float y, float rx, float ry, float alpha) {
        shard(x, y + ry, x, y - ry, rx, alpha);
        star(x, y - ry * 0.48F, rx * 1.6F, light, 235 * alpha);
    }

    private void shard(float x, float y, float ex, float ey, float radius, float alpha) {
        float dx = ex - x, dy = ey - y;
        float len = sqrt(dx * dx + dy * dy);
        if (alpha <= 0 || len < 0.1F || radius <= 0) return;
        float mx = x + dx * 0.54F, my = y + dy * 0.54F;
        float nx = -dy / len * radius, ny = dx / len * radius;
        tri(x, y, outer, mx + nx, my + ny, midColor, ex, ey, light, 240 * alpha);
        tri(x, y, accent, mx - nx, my - ny, light, ex, ey, alt, 247 * alpha);
    }

    // Tapered quadratic Bézier strip with a bright central fold. Each pair of
    // neighboring cross-sections shares an edge so translucent feathers don't band.
    private void plume(float x, float y, float bx, float by, float ex, float ey, float radius,
                       int base, int tip, float alpha) {
        if (alpha <= 0 || radius <= 0) return;
        float px = x, py = y, nx = 0, ny = 0;
        for (int i = 1; i <= 14; i++) {
            float u = i / 14F, v = 1 - u;
            float dx = v * (bx - x) + u * (ex - bx);
            float dy = v * (by - y) + u * (ey - by);
            float w = radius * sin(PI * u) / Math.max(0.01F, sqrt(dx * dx + dy * dy));
            float qx = v * v * x + 2 * u * v * bx + u * u * ex;
            float qy = v * v * y + 2 * u * v * by + u * u * ey;
            float ox = -dy * w, oy = dx * w;
            for (int edge = -1; edge <= 1; edge += 2) {
                int rim = edge == 1 ? base : outer;
                float a = (edge == 1 ? 242 : 190) * alpha;
                tri(px, py, tip, px + edge * nx, py + edge * ny, rim, qx, qy, tip, a);
                tri(qx, qy, tip, px + edge * nx, py + edge * ny, rim, qx + edge * ox, qy + edge * oy, rim, a);
            }
            px = qx;
            py = qy;
            nx = ox;
            ny = oy;
        }
    }

    private void tri(float x, float y, int a, float x1, float y1, int c, float x2, float y2, int d, float alpha) {
        int value = (int) (alpha * opacity);
        if (value < 1) return;
        int mask = value << 24;
        b.addVertex(pose, cx + side * x, y, Z).setColor(mask | a);
        b.addVertex(pose, cx + side * x1, y1, Z).setColor(mask | c);
        b.addVertex(pose, cx + side * x2, y2, Z).setColor(mask | d);
    }
}
