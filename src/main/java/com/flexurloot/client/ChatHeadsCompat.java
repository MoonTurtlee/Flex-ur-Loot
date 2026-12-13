package com.flexurloot.client;

import com.flexurloot.flex.FlexUrLootFormatter;
import com.flexurloot.network.FlexPokemonPayload;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Optional soft-compatibility bridge with the Chat Heads mod (dzwdz/chat_heads).
 * Server-initiated flex messages (inventory ALT+Click, TrayBar Send, /flex, Pokémon share)
 * are broadcast as disguised chat messages without a player signature/UUID, which causes
 * Chat Heads' smartHeuristics mode to skip drawing the sender's head. This bridge supplies
 * the resolved sender PlayerInfo to Chat Heads right before ChatComponent#addMessage runs.
 */
public final class ChatHeadsCompat {
    private static final boolean AVAILABLE;
    private static final @Nullable Field LAST_SENDER_DATA_FIELD;
    private static final @Nullable Field SERVER_DISABLED_FIELD;
    private static final @Nullable Object EMPTY_HEAD_DATA;
    private static final @Nullable Method HEAD_DATA_OF_METHOD;

    static {
        Field lastSender = null;
        Field serverDisabled = null;
        Object empty = null;
        Method ofMethod = null;
        boolean loaded = false;

        if (ModList.get().isLoaded("chat_heads")) {
            try {
                Class<?> chatHeadsClass = Class.forName("dzwdz.chat_heads.ChatHeads");
                Class<?> headDataClass = Class.forName("dzwdz.chat_heads.HeadData");
                lastSender = chatHeadsClass.getField("lastSenderData");
                serverDisabled = chatHeadsClass.getField("serverDisabledChatHeads");
                empty = headDataClass.getField("EMPTY").get(null);
                ofMethod = headDataClass.getMethod("of", PlayerInfo.class);
                loaded = true;
            } catch (Throwable ignored) {
                loaded = false;
            }
        }

        AVAILABLE = loaded;
        LAST_SENDER_DATA_FIELD = lastSender;
        SERVER_DISABLED_FIELD = serverDisabled;
        EMPTY_HEAD_DATA = empty;
        HEAD_DATA_OF_METHOD = ofMethod;
    }

    private ChatHeadsCompat() {
    }

    public static void tryAttachSenderHead(Component message, @Nullable ChatType.Bound boundChatType) {
        if (!AVAILABLE || boundChatType == null || message == null) {
            return;
        }
        try {
            if (SERVER_DISABLED_FIELD.getBoolean(null)) {
                return;
            }
            if (LAST_SENDER_DATA_FIELD.get(null) != EMPTY_HEAD_DATA) {
                return;
            }
        } catch (Throwable ignored) {
            return;
        }

        FlexMessageProbe probe = probeFlexMessage(message);
        if (!probe.isFlexMessage) {
            return;
        }

        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return;
        }

        PlayerInfo owner = resolveSenderPlayerInfo(connection, boundChatType.name().getString(), probe.insertionSender);
        if (owner == null) {
            return;
        }

        try {
            Object headData = HEAD_DATA_OF_METHOD.invoke(null, owner);
            if (headData != null) {
                LAST_SENDER_DATA_FIELD.set(null, headData);
            }
        } catch (Throwable ignored) {
        }
    }

    private static FlexMessageProbe probeFlexMessage(Component message) {
        boolean[] found = {false};
        String[] insertion = {null};
        message.visit((Style style, String content) -> {
            if (content.indexOf(FlexUrLootFormatter.ICON_CHAR) >= 0 && FlexUrLootFormatter.isIconStyle(style)) {
                found[0] = true;
                if (insertion[0] == null && style.getInsertion() != null && !style.getInsertion().isBlank()) {
                    insertion[0] = style.getInsertion();
                }
                return Optional.of(Boolean.TRUE);
            }
            if (FlexPokemonPayload.getLinkId(style) != null) {
                found[0] = true;
                return Optional.of(Boolean.TRUE);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return new FlexMessageProbe(found[0], insertion[0]);
    }

    @Nullable
    private static PlayerInfo resolveSenderPlayerInfo(
            ClientPacketListener connection,
            @Nullable String boundSenderName,
            @Nullable String insertionSender
    ) {
        Collection<PlayerInfo> onlinePlayers = connection.getOnlinePlayers();
        if (onlinePlayers.isEmpty()) {
            return null;
        }

        PlayerInfo exact = matchExact(onlinePlayers, boundSenderName);
        if (exact != null) {
            return exact;
        }
        if (insertionSender != null && !insertionSender.equals(boundSenderName)) {
            exact = matchExact(onlinePlayers, insertionSender);
            if (exact != null) {
                return exact;
            }
        }
        return matchEmbeddedUsername(onlinePlayers, boundSenderName);
    }

    @Nullable
    private static PlayerInfo matchExact(Collection<PlayerInfo> players, @Nullable String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        String trimmed = candidate.trim();
        for (PlayerInfo info : players) {
            String profileName = info.getProfile().getName();
            if (profileName != null && profileName.equalsIgnoreCase(trimmed)) {
                return info;
            }
            Component tabName = info.getTabListDisplayName();
            if (tabName != null && tabName.getString().trim().equalsIgnoreCase(trimmed)) {
                return info;
            }
        }
        return null;
    }

    @Nullable
    private static PlayerInfo matchEmbeddedUsername(Collection<PlayerInfo> players, @Nullable String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return null;
        }
        for (PlayerInfo info : players) {
            String profileName = info.getProfile().getName();
            if (profileName != null && !profileName.isEmpty() && containsWordIgnoreCase(displayName, profileName)) {
                return info;
            }
        }
        return null;
    }

    private static boolean containsWordIgnoreCase(String haystack, String needle) {
        int nLen = needle.length();
        int hLen = haystack.length();
        for (int i = 0; i <= hLen - nLen; i++) {
            if (haystack.regionMatches(true, i, needle, 0, nLen)) {
                boolean leftOk = i == 0 || !isWordChar(haystack.charAt(i - 1));
                boolean rightOk = i + nLen == hLen || !isWordChar(haystack.charAt(i + nLen));
                if (leftOk && rightOk) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private record FlexMessageProbe(boolean isFlexMessage, @Nullable String insertionSender) {
    }
}
