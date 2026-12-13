package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.ChatMentionService;
import com.flexurloot.network.MentionAlertPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Compact, photosensitivity-safe top-center HUD alert banner shown when another player
 * (or yourself) mentions you with @name in chat. Matches FlexShowcaseOverlay's visual style
 * and gracefully stacks beneath an active item showcase ribbon if both appear simultaneously.
 */
public final class MentionAlertOverlay {
    private static final long DURATION_MS = 3200L;
    private static final float BACKDROP_Z = 300.0F;
    private static final float AVATAR_Z = 450.0F;
    private static final float FOREGROUND_Z = 650.0F;

    private static final int BG_TINT_RGB = 0x100B06;
    private static final int OUTER_RGB = 0xD97706;
    private static final int ACCENT_RGB = ChatMentionService.MENTION_COLOR_RGB;
    private static final int SECONDARY_RGB = 0xFFE8A3;
    private static final int CORE_RGB = 0xFFFBEB;

    private static final float[] TRACE_X = new float[6];
    private static final float[] TRACE_Y = new float[6];

    @Nullable
    private static ActiveMention active;

    private MentionAlertOverlay() {
    }

    public static void clear() {
        active = null;
    }

    public static void trigger(MentionAlertPayload payload) {
        if (!FlexUrLootClientConfig.isChatShowMentionBanner() || payload == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;

        Component header = Component.literal("✦ ")
                .append(Component.translatable("chat.flexurloot.mention.alert", payload.senderName()));
        String preview = payload.previewText();
        int headerWidth = font.width(header);
        int previewWidth = preview.isEmpty() ? 0 : font.width(preview);

        active = new ActiveMention(
                payload.senderId(),
                header,
                preview,
                headerWidth,
                previewWidth,
                Util.getMillis()
        );
    }

    public static void render(GuiGraphics guiGraphics) {
        ActiveMention current = active;
        if (current == null) {
            return;
        }

        long elapsedMs = Util.getMillis() - current.startMs;
        if (elapsedMs >= DURATION_MS) {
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
        float t = elapsedMs / 1000.0F;
        float durationSec = DURATION_MS / 1000.0F;

        float overlayZOffset = minecraft.screen == null
                ? FlexShowcaseOverlay.resolveHudOverlayZOffset(minecraft.gui)
                : 1000.0F;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, overlayZOffset);
        try {
            renderBanner(guiGraphics, minecraft, font, current, screenW, t, durationSec);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    private static void renderBanner(
            GuiGraphics guiGraphics,
            Minecraft minecraft,
            Font font,
            ActiveMention current,
            int screenW,
            float t,
            float durationSec
    ) {
        float ribbonDelay = 0.09F;
        float unfoldT = Mth.clamp((t - ribbonDelay) / 0.28F, 0.0F, 1.0F);
        float unfold = easeOutCubic(unfoldT);

        float exitDuration = 0.40F;
        float exitStart = Math.max(0.75F, durationSec - exitDuration);
        float exitT = t > exitStart ? Mth.clamp((t - exitStart) / exitDuration, 0.0F, 1.0F) : 0.0F;
        float fadeOut = 1.0F - exitT * exitT;
        float traceFadeIn = Mth.clamp(t / 0.12F, 0.0F, 1.0F);
        float ribbonAlpha = unfold * fadeOut;
        float traceAlpha = traceFadeIn * fadeOut;

        boolean hasPreview = !current.preview.isEmpty();
        float pillH = hasPreview ? 30.0F : 22.0F;
        float occupiedBottom = FlexShowcaseOverlay.getOccupiedBottomY();
        float targetTop = occupiedBottom > 0.0F ? occupiedBottom + 6.0F : 19.0F;
        float pillTop = targetTop - (1.0F - unfold) * 5.0F - exitT * exitT * 9.0F;
        float pillBottom = pillTop + pillH;
        float pillMidY = pillTop + pillH * 0.5F;

        float cx = screenW * 0.5F;
        int maxTextW = Math.max(70, Math.round(screenW * 0.48F));
        String fittedPreview = fitString(font, current.preview, maxTextW);
        int fittedPreviewW = fittedPreview.isEmpty() ? 0 : font.width(fittedPreview);
        int textW = Math.min(maxTextW, Math.max(current.headerWidth, fittedPreviewW));

        float avatarBox = 24.0F;
        float contentW = avatarBox + 7.0F + textW;
        float maxHalfW = Math.max(60.0F, screenW * 0.38F);
        float fullHalfW = Math.min(maxHalfW, Math.max(62.0F, contentW * 0.5F + 12.0F));
        float liveHalfW = fullHalfW * Mth.lerp(unfold, 0.28F, 1.0F);

        float contentLeft = cx - contentW * 0.5F;
        float avatarCx = contentLeft + avatarBox * 0.5F;
        float avatarCy = pillMidY;
        float textX = contentLeft + avatarBox + 7.0F;

        // 1. Dark feathered pill backdrop
        if (ribbonAlpha > 0.02F) {
            SmoothVfxRenderer.drawPass(guiGraphics, false, (b, pose) ->
                    SmoothVfxRenderer.addHorizontallyFeatheredBar(
                            b, pose, cx, pillTop, pillBottom, liveHalfW, 24.0F * unfold, BACKDROP_Z, BG_TINT_RGB, (int) (184 * ribbonAlpha)
                    )
            );
        }

        // 2. Stepped 90° warm gold entry traces + rails + soft avatar halo
        float pulse = 0.5F + 0.5F * Mth.sin(t * 3.6F);
        SmoothVfxRenderer.drawPass(guiGraphics, true, (b, pose) -> {
            float head = easeOutCubic(Mth.clamp(t / 0.44F, 0.0F, 1.0F));
            float tail = easeInOutCubic(Mth.clamp((t - 0.26F) / 0.46F, 0.0F, 1.0F)) * 0.56F;
            float exitTail = Mth.lerp(exitT, tail, 0.96F);
            int traceA = (int) ((175 + 30 * pulse) * traceAlpha);

            for (int side = -1; side <= 1; side += 2) {
                float outerX = Mth.clamp(cx + side * Math.min(screenW * 0.34F, fullHalfW + 82.0F), 4.0F, screenW - 4.0F);
                float cornerX = cx + side * (fullHalfW + 7.0F);
                float startY = Math.max(4.0F, targetTop - 14.0F);

                TRACE_X[0] = outerX;
                TRACE_Y[0] = startY;
                TRACE_X[1] = outerX;
                TRACE_Y[1] = pillMidY;
                TRACE_X[2] = cornerX;
                TRACE_Y[2] = pillMidY;
                TRACE_X[3] = cornerX;
                TRACE_Y[3] = pillTop;
                TRACE_X[4] = cx + side * (fullHalfW * 0.55F);
                TRACE_Y[4] = pillTop;

                SmoothVfxRenderer.addGlowingPolyline(
                        b, pose, TRACE_X, TRACE_Y, 5, exitTail, head,
                        BACKDROP_Z, 1.20F, ACCENT_RGB, CORE_RGB, traceA, true, true
                );

                if (ribbonAlpha > 0.05F) {
                    SmoothVfxRenderer.addGlowingSegment(b, pose, cornerX, pillTop, cornerX, pillBottom, BACKDROP_Z, 1.4F, ACCENT_RGB, (int) (145 * ribbonAlpha));
                    SmoothVfxRenderer.addSoftStar(b, pose, cornerX, pillMidY, BACKDROP_Z, 4.2F + 0.8F * pulse, CORE_RGB, (int) (185 * ribbonAlpha));
                }
            }

            if (ribbonAlpha > 0.02F) {
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillTop - 0.5F, pillTop + 1.0F, liveHalfW * 0.88F, 22.0F * unfold,
                        BACKDROP_Z, ACCENT_RGB, (int) ((150 + 32 * pulse) * ribbonAlpha)
                );
                SmoothVfxRenderer.addHorizontallyFeatheredBar(
                        b, pose, cx, pillBottom - 1.0F, pillBottom + 0.5F, liveHalfW * 0.74F, 20.0F * unfold,
                        BACKDROP_Z, SECONDARY_RGB, (int) ((115 + 24 * pulse) * ribbonAlpha)
                );

                // Soft warm glow behind sender avatar
                SmoothVfxRenderer.addRadialGlow(b, pose, avatarCx, avatarCy, BACKDROP_Z, 21.0F, 18.0F, OUTER_RGB, (int) ((86 + 20 * pulse) * ribbonAlpha), 20);
                SmoothVfxRenderer.addRadialGlow(b, pose, avatarCx, avatarCy, BACKDROP_Z, 13.0F, 13.0F, ACCENT_RGB, (int) ((72 + 18 * pulse) * ribbonAlpha), 16);

                // Smooth sheen sweep across the mention banner
                float sheenStart = ribbonDelay + 0.18F;
                if (t > sheenStart && t < sheenStart + 0.64F) {
                    float sp = (t - sheenStart) / 0.64F;
                    float sx = Mth.lerp(sp, cx - fullHalfW - 10.0F, cx + fullHalfW + 10.0F);
                    int sa = (int) (96 * Mth.sin(sp * Mth.PI) * ribbonAlpha);
                    SmoothVfxRenderer.addGlowingSegment(b, pose, sx - 5.0F, pillTop + 1.0F, sx + 5.0F, pillBottom - 1.0F, BACKDROP_Z, 2.6F, CORE_RGB, sa);
                }
            }
        });

        // 3. Sender's framed player face (or '@' fallback emblem)
        float avatarAlpha = Mth.clamp((t - ribbonDelay - 0.03F) / 0.22F, 0.0F, 1.0F) * fadeOut;
        if (avatarAlpha > 0.05F) {
            int faceSize = 16;
            int faceX = Math.round(avatarCx - faceSize * 0.5F);
            int faceY = Math.round(avatarCy - faceSize * 0.5F);
            int borderAlpha = Mth.clamp((int) (220 * avatarAlpha), 0, 255);

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, AVATAR_Z);
            guiGraphics.fill(faceX - 1, faceY - 1, faceX + faceSize + 1, faceY + faceSize + 1, withAlpha(0x14100B, borderAlpha));

            PlayerSkin skin = resolveSenderSkin(minecraft, current.senderId);
            if (skin != null) {
                RenderSystem.enableBlend();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, avatarAlpha);
                try {
                    PlayerFaceRenderer.draw(guiGraphics, skin, faceX, faceY, faceSize);
                } finally {
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                }
            } else {
                int atW = font.width("@");
                guiGraphics.drawString(font, "@", faceX + (faceSize - atW) / 2, faceY + 4, withAlpha(ACCENT_RGB, borderAlpha), true);
            }

            FlexSelectionTray.drawBorder(guiGraphics, faceX - 1, faceY - 1, faceSize + 2, faceSize + 2, withAlpha(ACCENT_RGB, borderAlpha));
            guiGraphics.pose().popPose();
        }

        // 4. Header + message preview text
        float textEnter = Mth.clamp((t - ribbonDelay - 0.06F) / 0.22F, 0.0F, 1.0F);
        int textAlpha = Mth.clamp((int) (255 * textEnter * fadeOut), 0, 255);
        if (textAlpha > 12) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z + 2.0F);
            if (hasPreview) {
                float headerY = pillTop + 5.0F;
                float previewY = pillTop + 16.5F;
                guiGraphics.drawString(font, current.header, Math.round(textX), Math.round(headerY), withAlpha(ACCENT_RGB, textAlpha), true);
                guiGraphics.drawString(font, fittedPreview, Math.round(textX), Math.round(previewY), withAlpha(0xE2E8F4, textAlpha), true);
            } else {
                float headerY = pillTop + (pillH - font.lineHeight) * 0.5F + 0.5F;
                guiGraphics.drawString(font, current.header, Math.round(textX), Math.round(headerY), withAlpha(ACCENT_RGB, textAlpha), true);
            }
            guiGraphics.pose().popPose();
        }
    }

    @Nullable
    private static PlayerSkin resolveSenderSkin(Minecraft minecraft, UUID senderId) {
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null) {
            return null;
        }
        PlayerInfo info = connection.getPlayerInfo(senderId);
        return info != null ? info.getSkin() : null;
    }

    private static String fitString(Font font, String raw, int maxWidth) {
        if (raw == null || raw.isEmpty() || maxWidth <= 8) {
            return "";
        }
        if (font.width(raw) <= maxWidth) {
            return raw;
        }
        int ellipsisW = font.width("…");
        return font.plainSubstrByWidth(raw, Math.max(4, maxWidth - ellipsisW)).trim() + "…";
    }

    private static float easeOutCubic(float x) {
        float inv = 1.0F - x;
        return 1.0F - inv * inv * inv;
    }

    private static float easeInOutCubic(float x) {
        return x < 0.5F ? 4.0F * x * x * x : 1.0F - (float) Math.pow(-2.0F * x + 2.0F, 3.0) * 0.5F;
    }

    private static int withAlpha(int rgb, int alpha) {
        int clamped = Mth.clamp(alpha, 0, 255);
        return (clamped << 24) | (rgb & 0xFFFFFF);
    }

    private record ActiveMention(
            UUID senderId,
            Component header,
            String preview,
            int headerWidth,
            int previewWidth,
            long startMs
    ) {
    }
}
