package com.flexurloot.mixin;

import com.flexurloot.client.ChatItemRenderer;
import com.flexurloot.flex.FlexUrLootFormatter;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.gui.Font$StringRenderOutput")
public abstract class FontStringRenderOutputMixin {
    @Shadow @Final private boolean dropShadow;
    @Shadow @Final private Matrix4f pose;
    @Shadow float x;
    @Shadow float y;

    @Inject(
            method = "accept",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/font/GlyphInfo;getAdvance(Z)F"
            )
    )
    private void flexurloot$captureChatIconSlot(int positionInCurrentSequence, Style style, int codePoint, CallbackInfoReturnable<Boolean> cir) {
        if (this.dropShadow || !ChatItemRenderer.isCapturingLine()) {
            return;
        }
        ChatItemRenderer.markRenderPassActive();
        if (codePoint == FlexUrLootFormatter.ICON_CHAR) {
            ChatItemRenderer.captureIconSlot(style, this.x, this.y, this.pose);
        }
    }
}
