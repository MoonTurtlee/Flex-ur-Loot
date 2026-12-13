package com.flexurloot.flex;

import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.network.MentionAlertPayload;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class ChatMentionService {
    public static final int MENTION_COLOR_RGB = 0xFFD166;
    public static final Pattern MENTION_TOKEN = Pattern.compile(
            "(?<![a-zA-Z0-9_])@([a-zA-Z0-9_]{1,16})(?=$|\\s|[.,!?;:)\\]}\"'¡¿])"
    );

    private static final Map<UUID, Long> LAST_MENTION_TIME_MS = new ConcurrentHashMap<>();

    private ChatMentionService() {
    }

    @Nullable
    public static ServerPlayer resolveOnlinePlayer(MinecraftServer server, String rawName) {
        if (server == null || rawName == null || rawName.isEmpty()) {
            return null;
        }
        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate.getGameProfile().getName().equalsIgnoreCase(rawName)) {
                return candidate;
            }
        }
        return null;
    }

    public static MutableComponent formatMention(ServerPlayer target) {
        String canonicalName = target.getGameProfile().getName();
        String mentionText = "@" + canonicalName;
        Component hover = Component.translatableWithFallback(
                "chat.flexurloot.mention.hover",
                "Click to mention %s",
                target.getDisplayName()
        );
        return Component.literal(mentionText).withStyle(style -> style
                .withColor(MENTION_COLOR_RGB)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, mentionText + " "))
                .withInsertion(mentionText)
        );
    }

    public static void notifyMentionedPlayers(ServerPlayer sender, Collection<ServerPlayer> targets, String messagePreview) {
        if (targets == null || targets.isEmpty()) {
            return;
        }
        if (!consumeMentionCooldown(sender)) {
            return;
        }

        UUID senderId = sender.getUUID();
        Component senderDisplay = sender.getDisplayName();
        String sanitizedPreview = sanitizePreview(messagePreview);
        for (ServerPlayer target : targets) {
            if (target.connection.hasChannel(MentionAlertPayload.TYPE)) {
                PacketDistributor.sendToPlayer(target, new MentionAlertPayload(senderId, senderDisplay, sanitizedPreview));
            } else {
                target.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.65F, 1.35F);
            }
        }
    }

    private static String sanitizePreview(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String cleaned = raw.replace(String.valueOf(FlexUrLootFormatter.ICON_CHAR), "")
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.length() > MentionAlertPayload.MAX_PREVIEW_LENGTH) {
            return cleaned.substring(0, MentionAlertPayload.MAX_PREVIEW_LENGTH - 1) + "…";
        }
        return cleaned;
    }

    private static boolean consumeMentionCooldown(ServerPlayer sender) {
        int cooldownSeconds = FlexUrLootServerConfig.getMentionCooldownSeconds();
        if (cooldownSeconds <= 0) {
            return true;
        }

        long nowMs = System.currentTimeMillis();
        long cooldownMs = cooldownSeconds * 1000L;
        UUID uuid = sender.getUUID();
        Long lastMs = LAST_MENTION_TIME_MS.get(uuid);
        if (lastMs != null && (nowMs - lastMs) < cooldownMs) {
            return false;
        }

        LAST_MENTION_TIME_MS.put(uuid, nowMs);
        return true;
    }

    public static void clearCooldown(UUID playerId) {
        LAST_MENTION_TIME_MS.remove(playerId);
    }
}
