package com.flexurloot.mixin;

import com.flexurloot.client.ChatItemRenderer;
import com.flexurloot.client.PokemonChatCards;
import com.flexurloot.client.PokemonChatCards.CardRow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements PokemonChatCards.ChatAccess {
    @Shadow private List<GuiMessage.Line> trimmedMessages;
    @Shadow private int chatScrollbarPos;
    @Shadow public abstract void scrollChat(int lines);
    @Shadow public abstract double getScale();

    @Shadow private int getLineHeight() { throw new AssertionError(); }
    @Shadow private void refreshTrimmedMessages() { throw new AssertionError(); }
    @Shadow private double screenToChatX(double x) { throw new AssertionError(); }
    @Shadow private double screenToChatY(double y) { throw new AssertionError(); }
    @Shadow private int getMessageLineIndexAt(double x, double y) { throw new AssertionError(); }

    @Unique private CardRow flexurloot$visibleCard;
    @Unique private int flexurloot$visibleCardTop;
    @Unique private int flexurloot$visibleCardBottom;
    @Unique private int flexurloot$cardTop;
    @Unique private int flexurloot$cardAlpha;

    @WrapOperation(
            method = "addMessageToDisplayQueue",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"
            )
    )
    private List<FormattedCharSequence> flexurloot$wrapMessage(
            FormattedText message, int width, Font font, Operation<List<FormattedCharSequence>> original
    ) {
        return PokemonChatCards.appendCardRows(original.call(message, width, font), font, width, getLineHeight());
    }

    @Override
    public void flexurloot$refreshPokemonCard() {
        int scroll = chatScrollbarPos;
        int ordinaryLinesBelow = 0;
        for (int index = 0; index < Math.min(scroll, trimmedMessages.size()); index++) {
            if (!(trimmedMessages.get(index).content() instanceof CardRow)) {
                ordinaryLinesBelow++;
            }
        }

        chatScrollbarPos = 0;
        refreshTrimmedMessages();
        if (scroll == 0) {
            return;
        }
        // Anchor history to a regular chat line when the card adds or removes rows.
        for (int index = 0; index < trimmedMessages.size(); index++) {
            if (!(trimmedMessages.get(index).content() instanceof CardRow) && ordinaryLinesBelow-- == 0) {
                scrollChat(index);
                return;
            }
        }
        scrollChat(trimmedMessages.size());
    }

    @Inject(method = "clearMessages", at = @At("TAIL"))
    private void flexurloot$clearCards(boolean clearHistory, CallbackInfo callback) {
        PokemonChatCards.clear();
    }

    @Override
    public boolean flexurloot$isOverPokemonCard(double mouseX, double mouseY) {
        if (!PokemonChatCards.hasExpandedCard()) {
            return false;
        }
        double x = screenToChatX(mouseX);
        int index = getMessageLineIndexAt(x, screenToChatY(mouseY));
        return index >= 0 && trimmedMessages.get(index).content() instanceof CardRow card
                && x >= 0 && x < card.layout().width();
    }

    @Inject(method = "getMessageTagAt", at = @At("HEAD"), cancellable = true)
    private void flexurloot$hideCardTagTooltip(double mouseX, double mouseY, CallbackInfoReturnable<GuiMessageTag> callback) {
        if (flexurloot$isOverPokemonCard(mouseX, mouseY)) {
            callback.setReturnValue(null);
        }
    }

    @Inject(method = "getClickedComponentStyleAt", at = @At("RETURN"), cancellable = true)
    private void flexurloot$showCardLinkHint(double mouseX, double mouseY, CallbackInfoReturnable<Style> callback) {
        Style style = callback.getReturnValue();
        Style hinted = PokemonChatCards.withClickHint(style);
        if (hinted != style) {
            callback.setReturnValue(hinted);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void flexurloot$renderPokemonCard(GuiGraphics graphics, int tick, int mouseX, int mouseY, boolean focused, CallbackInfo callback) {
        CardRow card = flexurloot$visibleCard;
        flexurloot$visibleCard = null;
        if (card != null) {
            card.layout().render(
                    graphics, Minecraft.getInstance().font, (float) getScale(),
                    flexurloot$cardTop, flexurloot$visibleCardTop, flexurloot$visibleCardBottom, flexurloot$cardAlpha
            );
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void flexurloot$checkLineSpacing(GuiGraphics graphics, int tick, int mouseX, int mouseY, boolean focused, CallbackInfo callback) {
        if (PokemonChatCards.needsReflow(getLineHeight())) {
            flexurloot$refreshPokemonCard();
        }
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)I"
            )
    )
    private int flexurloot$renderInlineItemIcons(
            GuiGraphics guiGraphics,
            Font font,
            FormattedCharSequence text,
            int x,
            int y,
            int color,
            Operation<Integer> original
    ) {
        if (text instanceof CardRow card) {
            flexurloot$includeCardRow(card, y, color >>> 24);
            return x;
        }
        ChatItemRenderer.beginLineCapture(guiGraphics.pose().last().pose());
        int result;
        try {
            result = original.call(guiGraphics, font, text, x, y, color);
        } finally {
            ChatItemRenderer.endLineCapture();
        }
        ChatItemRenderer.renderLineIcons(guiGraphics, font, text, x, y, color, result);
        return result;
    }

    @Unique
    private void flexurloot$includeCardRow(CardRow row, int textY, int alpha) {
        int lineHeight = getLineHeight();
        double spacing = Minecraft.getInstance().options.chatLineSpacing().get();
        // Undo Minecraft's text baseline offset to recover the edges of this reserved chat row.
        int baselineOffset = (int) Math.round(-8 * (spacing + 1) + 4 * spacing);
        int rowBottom = textY - baselineOffset;
        int rowTop = rowBottom - lineHeight;
        if (flexurloot$visibleCard == null) {
            flexurloot$visibleCard = row;
            flexurloot$cardTop = rowTop - row.index() * lineHeight;
            flexurloot$visibleCardBottom = rowBottom;
            flexurloot$cardAlpha = alpha;
        }
        flexurloot$visibleCardTop = rowTop;
    }
}
