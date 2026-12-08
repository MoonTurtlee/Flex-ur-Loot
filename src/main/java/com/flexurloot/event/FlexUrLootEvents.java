package com.flexurloot.event;

import com.flexurloot.command.ModCommands;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.FlexUrLootFormatter;
import com.flexurloot.flex.FlexUrLootService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class FlexUrLootEvents {
    /**
     * Matches:
     *  - Group 1: #inv:<slot> (specific player inventory slot, real prestige)
     *  - Group 2: #<namespace:path|path> (catalog reference, no prestige)
     *  - Bare #: standalone # not preceded by a word char (allows !#, ¿#, (#, etc.) and followed by end/space/punctuation
     */
    private static final Pattern CHAT_TOKEN = Pattern.compile(
            "(?<![a-zA-Z0-9_])#inv:(\\d{1,2})(?=$|\\s|[.,!?;:)\\]}\"'¡¿])"
                    + "|(?<![a-zA-Z0-9_])#([a-z0-9_.-]+(?::[a-z0-9_./-]+)?)(?=$|\\s|[.,!?;:)\\]}\"'¡¿])"
                    + "|(?<![a-zA-Z0-9_])#(?=$|\\s|[.,!?;:)\\]}\"'¡¿])",
            Pattern.CASE_INSENSITIVE
    );

    private FlexUrLootEvents() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onServerChat(ServerChatEvent event) {
        if (!FlexUrLootServerConfig.isChatPlaceholderEnabled()) {
            return;
        }

        String rawText = event.getRawText();
        if (rawText.indexOf('#') < 0) {
            return;
        }

        Matcher matcher = CHAT_TOKEN.matcher(rawText);
        if (!matcher.find()) {
            return;
        }

        ServerPlayer player = event.getPlayer();
        int maxReplacements = FlexUrLootServerConfig.getMaxPlaceholdersPerMessage();
        boolean allowEffects = FlexUrLootServerConfig.isFlexEffectsAllowed();
        FlexEffect automaticEffect = allowEffects ? FlexEffect.AUTO : FlexEffect.NONE;
        String senderName = player.getDisplayName().getString();

        // Pass 1: resolve all valid tokens so we know whether this message has 1 item (show name) or multiple (icons only)
        List<ResolvedToken> resolvedTokens = new ArrayList<>(4);
        int ownedCount = 0;
        int referenceCount = 0;

        matcher.reset();
        while (matcher.find() && (maxReplacements <= 0 || resolvedTokens.size() < maxReplacements)) {
            String invSlotGroup = matcher.group(1);
            String catalogIdGroup = matcher.group(2);

            ItemStack stack = ItemStack.EMPTY;
            boolean isOwned = false;

            if (invSlotGroup != null) {
                int slotIdx = parseIntSafe(invSlotGroup, -1);
                if (slotIdx >= 0 && slotIdx < player.getInventory().getContainerSize()) {
                    ItemStack invStack = player.getInventory().getItem(slotIdx);
                    if (!invStack.isEmpty()) {
                        stack = invStack.copy();
                        isOwned = true;
                    }
                }
            } else if (catalogIdGroup != null) {
                stack = resolveCatalogReference(catalogIdGroup);
            } else {
                ItemStack held = FlexUrLootService.getHeldItem(player);
                if (!held.isEmpty()) {
                    stack = held.copy();
                    isOwned = true;
                }
            }

            if (stack.isEmpty()) {
                continue;
            }

            resolvedTokens.add(new ResolvedToken(matcher.start(), matcher.end(), stack, isOwned));
            if (isOwned) {
                ownedCount++;
            } else {
                referenceCount++;
            }
        }

        if (resolvedTokens.isEmpty()) {
            return;
        }
        if (!FlexUrLootService.consumeCooldown(player)) {
            return;
        }

        // Rule: 1 item in message -> show icon + name; 2+ items -> icons ONLY (no names)
        boolean includeName = resolvedTokens.size() == 1;
        MutableComponent formattedMessage = Component.empty();
        int lastEnd = 0;

        for (ResolvedToken token : resolvedTokens) {
            if (token.start > lastEnd) {
                formattedMessage.append(Component.literal(rawText.substring(lastEnd, token.start)));
            }
            if (token.owned) {
                formattedMessage.append(includeName
                        ? FlexUrLootFormatter.formatItemStackWithName(token.stack, automaticEffect, senderName)
                        : FlexUrLootFormatter.formatItemStack(token.stack, automaticEffect, senderName));
            } else {
                formattedMessage.append(includeName
                        ? FlexUrLootFormatter.formatItemReferenceWithName(token.stack)
                        : FlexUrLootFormatter.formatItemReference(token.stack));
            }
            lastEnd = token.end;
        }

        if (lastEnd < rawText.length()) {
            formattedMessage.append(Component.literal(rawText.substring(lastEnd)));
        }

        event.setMessage(formattedMessage);

        // Only trigger HUD/full-screen showcase when flexing 1 owned item (never for catalog references)
        if (ownedCount == 1 && referenceCount == 0) {
            ResolvedToken solo = resolvedTokens.getFirst();
            FlexUrLootService.broadcastShowcaseIfEligible(player, solo.stack, automaticEffect.resolveFor(solo.stack));
        }
    }

    private static ItemStack resolveCatalogReference(String rawId) {
        String normalized = rawId.toLowerCase(Locale.ROOT);
        ResourceLocation rl = normalized.indexOf(':') >= 0
                ? ResourceLocation.tryParse(normalized)
                : ResourceLocation.tryBuild("minecraft", normalized);
        if (rl == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        if (item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, 1);
    }

    private static int parseIntSafe(String raw, int fallback) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        FlexUrLootService.clearCooldown(event.getEntity().getUUID());
    }

    private record ResolvedToken(int start, int end, ItemStack stack, boolean owned) {
    }
}
