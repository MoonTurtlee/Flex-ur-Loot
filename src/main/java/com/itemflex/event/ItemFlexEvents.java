package com.itemflex.event;

import com.itemflex.command.ModCommands;
import com.itemflex.config.ItemFlexServerConfig;
import com.itemflex.flex.FlexEffect;
import com.itemflex.flex.ItemFlexFormatter;
import com.itemflex.flex.ItemFlexService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class ItemFlexEvents {
    // Matches [item] and [i] only (effects are always automatic for regular players)
    private static final Pattern CHAT_ITEM_TOKEN = Pattern.compile("\\[(?:item|i)]", Pattern.CASE_INSENSITIVE);

    private ItemFlexEvents() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onServerChat(ServerChatEvent event) {
        if (!ItemFlexServerConfig.isChatPlaceholderEnabled()) {
            return;
        }

        String rawText = event.getRawText();
        if (rawText.indexOf('[') < 0) {
            return;
        }
        Matcher matcher = CHAT_ITEM_TOKEN.matcher(rawText);
        if (!matcher.find()) {
            return;
        }

        ServerPlayer player = event.getPlayer();
        ItemStack held = ItemFlexService.getHeldItem(player);
        if (held.isEmpty()) {
            return;
        }

        if (!ItemFlexService.consumeCooldown(player)) {
            return;
        }

        int maxReplacements = ItemFlexServerConfig.getMaxPlaceholdersPerMessage();
        boolean allowEffects = ItemFlexServerConfig.isFlexEffectsAllowed();
        ItemStack snapshot = held.copy();
        MutableComponent formattedMessage = Component.empty();

        int totalTokens = 0;
        matcher.reset();
        while (matcher.find() && (maxReplacements <= 0 || totalTokens < maxReplacements)) {
            totalTokens++;
        }
        boolean includeName = totalTokens == 1;

        int lastEnd = 0;
        int replacements = 0;
        FlexEffect automaticEffect = allowEffects ? FlexEffect.AUTO : FlexEffect.NONE;
        FlexEffect singleResolvedEffect = automaticEffect.resolveFor(snapshot);
        String senderName = player.getDisplayName().getString();
        matcher.reset();
        while (matcher.find() && (maxReplacements <= 0 || replacements < maxReplacements)) {
            if (matcher.start() > lastEnd) {
                formattedMessage.append(Component.literal(rawText.substring(lastEnd, matcher.start())));
            }
            formattedMessage.append(includeName
                    ? ItemFlexFormatter.formatItemStackWithName(snapshot, automaticEffect, senderName)
                    : ItemFlexFormatter.formatItemStack(snapshot, automaticEffect, senderName));
            lastEnd = matcher.end();
            replacements++;
        }

        if (lastEnd < rawText.length()) {
            formattedMessage.append(Component.literal(rawText.substring(lastEnd)));
        }

        event.setMessage(formattedMessage);

        if (replacements == 1) {
            ItemFlexService.broadcastShowcaseIfEligible(player, snapshot, singleResolvedEffect);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        ItemFlexService.clearCooldown(event.getEntity().getUUID());
    }
}
