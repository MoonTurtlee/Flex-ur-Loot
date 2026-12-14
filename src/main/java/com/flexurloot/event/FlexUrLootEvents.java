package com.flexurloot.event;

import com.flexurloot.compat.CobblemonCompat;
import com.flexurloot.compat.CobblemonPokemonSnapshot;
import com.flexurloot.command.ModCommands;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.flex.ChatMentionService;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.FlexPokemonSharing;
import com.flexurloot.flex.FlexStorageSharing;
import com.flexurloot.flex.FlexUrLootFormatter;
import com.flexurloot.flex.FlexUrLootService;
import com.flexurloot.network.FlexPokemonPayload;
import com.flexurloot.network.FlexStoragePayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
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
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

public final class FlexUrLootEvents {
    /**
     * Matches:
     *  - Group 1: #inv:<slot> (specific player inventory slot, real prestige)
     *  - Group 2: #pokemon:<1-6> (Cobblemon party slot)
     *  - Groups 3 and 4: #pokemon:pc:<box>:<slot> (Cobblemon PC position)
     *  - Group 5: #<namespace:path|path> (catalog reference, no prestige)
     *  - Bare #: standalone # not preceded by a word char (allows !#, ¿#, (#, etc.) and followed by end/space/punctuation
     */
    private static final Pattern CHAT_TOKEN = Pattern.compile(
            "(?<![a-zA-Z0-9_])#inv:(\\d{1,2})(?=$|\\s|[.,!?;:)\\]}\"'¡¿])"
                    + "|(?<![a-zA-Z0-9_])#pokemon:([1-6])(?=$|\\s|[.,!?;:)\\]}\"'¡¿])"
                    + "|(?<![a-zA-Z0-9_])#pokemon:pc:(\\d{1,9}):(\\d{1,2})(?=$|\\s|[.,!?;:)\\]}\"'¡¿])"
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
        boolean placeholdersEnabled = FlexUrLootServerConfig.isChatPlaceholderEnabled();
        boolean mentionsEnabled = FlexUrLootServerConfig.isChatMentionsEnabled();
        if (!placeholdersEnabled && !mentionsEnabled) {
            return;
        }

        String rawText = event.getRawText();
        boolean hasHash = placeholdersEnabled && rawText.indexOf('#') >= 0;
        boolean hasAt = mentionsEnabled && rawText.indexOf('@') >= 0;
        if (!hasHash && !hasAt) {
            return;
        }

        ServerPlayer player = event.getPlayer();
        int maxReplacements = FlexUrLootServerConfig.getMaxPlaceholdersPerMessage();
        boolean allowEffects = FlexUrLootServerConfig.isFlexEffectsAllowed();
        boolean sharePokemon = CobblemonCompat.isAvailable();
        FlexEffect automaticEffect = allowEffects ? FlexEffect.AUTO : FlexEffect.NONE;
        String senderName = player.getDisplayName().getString();

        // 1. Resolve all valid # item / Pokémon tokens before deciding how to format names.
        List<ResolvedToken> resolvedTokens = new ArrayList<>(4);
        int ownedCount = 0;
        int referenceCount = 0;
        ItemStack lastOwnedStack = ItemStack.EMPTY;

        if (hasHash) {
            Matcher matcher = CHAT_TOKEN.matcher(rawText);
            while (matcher.find() && (maxReplacements <= 0 || resolvedTokens.size() < maxReplacements)) {
                String invSlotGroup = matcher.group(1);
                String partySlotGroup = matcher.group(2);
                String pcBoxGroup = matcher.group(3);
                String catalogIdGroup = matcher.group(5);

                if (pcBoxGroup != null) {
                    if (sharePokemon) {
                        int box = Integer.parseInt(pcBoxGroup);
                        int slot = Integer.parseInt(matcher.group(4));
                        FlexPokemonPayload pokemon = CobblemonPokemonSnapshot.fromPc(player, box, slot);
                        if (pokemon != null) {
                            resolvedTokens.add(new ResolvedToken(matcher.start(), matcher.end(), ItemStack.EMPTY, false, pokemon, null));
                        }
                    }
                    continue;
                }

                if (partySlotGroup != null) {
                    if (sharePokemon) {
                        FlexPokemonPayload pokemon = CobblemonPokemonSnapshot.fromParty(player, Integer.parseInt(partySlotGroup));
                        if (pokemon != null) {
                            resolvedTokens.add(new ResolvedToken(matcher.start(), matcher.end(), ItemStack.EMPTY, false, pokemon, null));
                        }
                        continue;
                    }
                    catalogIdGroup = "pokemon:" + partySlotGroup;
                }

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

                resolvedTokens.add(new ResolvedToken(matcher.start(), matcher.end(), stack, isOwned, null, null));
                if (isOwned) {
                    ownedCount++;
                    lastOwnedStack = stack;
                } else {
                    referenceCount++;
                }
            }

            if (!resolvedTokens.isEmpty() && !FlexUrLootService.consumeCooldown(player)) {
                resolvedTokens.clear();
                ownedCount = 0;
                referenceCount = 0;
                lastOwnedStack = ItemStack.EMPTY;
            }
        }

        // 2. Resolve @player mentions without overlapping any # placeholder tokens.
        Map<UUID, ServerPlayer> mentionedTargets = new LinkedHashMap<>();
        if (hasAt) {
            int maxMentions = FlexUrLootServerConfig.getMaxMentionsPerMessage();
            int mentionCount = 0;
            Matcher mentionMatcher = ChatMentionService.MENTION_TOKEN.matcher(rawText);
            while (mentionMatcher.find() && (maxMentions <= 0 || mentionCount < maxMentions)) {
                int start = mentionMatcher.start();
                int end = mentionMatcher.end();
                if (overlapsAny(resolvedTokens, start, end)) {
                    continue;
                }
                ServerPlayer target = ChatMentionService.resolveOnlinePlayer(player.server, mentionMatcher.group(1));
                if (target == null) {
                    continue;
                }
                resolvedTokens.add(new ResolvedToken(start, end, ItemStack.EMPTY, false, null, target));
                mentionedTargets.putIfAbsent(target.getUUID(), target);
                mentionCount++;
            }
        }

        if (resolvedTokens.isEmpty()) {
            return;
        }

        if (resolvedTokens.size() > 1) {
            resolvedTokens.sort(Comparator.comparingInt(ResolvedToken::start));
        }

        // Rule: 1 item in message -> show icon + name; 2+ items -> icons ONLY (no names)
        boolean includeName = ownedCount + referenceCount == 1;
        MutableComponent formattedMessage = Component.empty();
        int lastEnd = 0;

        for (ResolvedToken token : resolvedTokens) {
            if (token.start > lastEnd) {
                formattedMessage.append(Component.literal(rawText.substring(lastEnd, token.start)));
            }
            if (token.mention != null) {
                formattedMessage.append(ChatMentionService.formatMention(token.mention));
            } else if (token.pokemon != null) {
                FlexPokemonSharing.sendSnapshot(player, token.pokemon);
                formattedMessage.append(token.pokemon.chatLink());
            } else if (token.owned) {
                formattedMessage.append(includeName
                        ? FlexUrLootFormatter.formatItemStackWithName(token.stack, automaticEffect, senderName, player.registryAccess())
                        : FlexUrLootFormatter.formatItemStack(token.stack, automaticEffect, senderName, player.registryAccess()));
                FlexStoragePayload storage = FlexStorageSharing.captureAndStore(player, token.stack);
                if (storage != null) {
                    formattedMessage.append(storage.chatBadge());
                }
            } else {
                formattedMessage.append(includeName
                        ? FlexUrLootFormatter.formatItemReferenceWithName(token.stack, player.registryAccess())
                        : FlexUrLootFormatter.formatItemReference(token.stack, player.registryAccess()));
            }
            lastEnd = token.end;
        }

        if (lastEnd < rawText.length()) {
            formattedMessage.append(Component.literal(rawText.substring(lastEnd)));
        }

        if (!FlexUrLootFormatter.canEncodeChatComponent(formattedMessage, player.registryAccess())) {
            return;
        }

        event.setMessage(formattedMessage);

        if (!mentionedTargets.isEmpty()) {
            ChatMentionService.notifyMentionedPlayers(player, mentionedTargets.values(), formattedMessage.getString());
        }

        // Only trigger top-center HUD alert when flexing 1 owned item (never for catalog references)
        if (ownedCount == 1 && referenceCount == 0) {
            FlexUrLootService.broadcastShowcaseIfEligible(player, lastOwnedStack, automaticEffect.resolveFor(lastOwnedStack));
        }
    }

    private static boolean overlapsAny(List<ResolvedToken> tokens, int start, int end) {
        for (ResolvedToken existing : tokens) {
            if (start < existing.end && end > existing.start) {
                return true;
            }
        }
        return false;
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
        UUID playerId = event.getEntity().getUUID();
        FlexUrLootService.clearCooldown(playerId);
        ChatMentionService.clearCooldown(playerId);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        FlexStorageSharing.clear();
    }

    private record ResolvedToken(
            int start,
            int end,
            ItemStack stack,
            boolean owned,
            @Nullable FlexPokemonPayload pokemon,
            @Nullable ServerPlayer mention
    ) {
    }
}
