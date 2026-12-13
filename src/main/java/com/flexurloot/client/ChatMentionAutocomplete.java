package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.flex.ChatMentionService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Lightweight visual '@' player mention autocomplete popup inside ChatScreen.
 * Displays online players with their skin faces, matching prefix hits first.
 */
public final class ChatMentionAutocomplete {
    private static final int MAX_RESULTS = 7;
    private static final int ROW_HEIGHT = 15;
    private static final int FOOTER_HEIGHT = 11;
    private static final int POPUP_PADDING = 3;
    private static final int MIN_POPUP_WIDTH = 175;
    private static final int MAX_POPUP_WIDTH = 250;

    private static final int BG_COLOR = 0xE810131A;
    private static final int ROW_SELECTED_BG = 0xCC24354D;
    private static final int ROW_HOVER_BG = 0xAA1C2638;
    private static final int MENTION_BAR_COLOR = 0xFFFFD166;
    private static final int SELF_BAR_COLOR = 0xFF5A657C;

    private static final List<PlayerSuggestion> CURRENT_SUGGESTIONS = new ArrayList<>(MAX_RESULTS);

    private static String lastText = "";
    private static int lastCursor = -1;
    private static int lastOnlineCount = -1;
    private static int activeAtStart = -1;
    private static int activeTokenEnd = -1;
    private static int selectedIndex = 0;
    private static boolean userNavigated = false;
    private static int dismissedAtStart = -1;

    private static int popupX;
    private static int popupY;
    private static int popupWidth;
    private static int popupHeight;

    private ChatMentionAutocomplete() {
    }

    public static void reset() {
        CURRENT_SUGGESTIONS.clear();
        lastText = "";
        lastCursor = -1;
        lastOnlineCount = -1;
        activeAtStart = -1;
        activeTokenEnd = -1;
        selectedIndex = 0;
        userNavigated = false;
        dismissedAtStart = -1;
    }

    public static boolean isActive() {
        return activeAtStart >= 0 && !CURRENT_SUGGESTIONS.isEmpty();
    }

    public static void render(ChatScreen chatScreen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (!FlexUrLootServerConfig.isChatMentionsEnabled()) {
            reset();
            return;
        }
        EditBox input = findChatInput(chatScreen);
        if (input == null) {
            reset();
            return;
        }

        refreshState(input);
        if (!isActive()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        int count = CURRENT_SUGGESTIONS.size();

        popupWidth = Math.min(MAX_POPUP_WIDTH, Math.max(MIN_POPUP_WIDTH, chatScreen.width - 12));
        popupHeight = POPUP_PADDING * 2 + count * ROW_HEIGHT + FOOTER_HEIGHT;
        popupY = Math.max(4, chatScreen.height - 17 - popupHeight);

        String prefixBeforeAt = input.getValue().substring(0, Math.min(activeAtStart, input.getValue().length()));
        int desiredX = 4 + font.width(prefixBeforeAt);
        popupX = Math.max(4, Math.min(desiredX, chatScreen.width - popupWidth - 4));

        int accentBorder = FlexUrLootClientConfig.withAlpha(FlexUrLootClientConfig.getAccentRgb(), 0xFF);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 350.0F);

        guiGraphics.fill(popupX, popupY, popupX + popupWidth, popupY + popupHeight, BG_COLOR);
        FlexSelectionTray.drawBorder(guiGraphics, popupX, popupY, popupWidth, popupHeight, accentBorder);

        String onlineTag = Component.translatable("gui.flexurloot.autocomplete.online").getString();
        String selfTag = Component.translatable("gui.flexurloot.autocomplete.you").getString();

        int rowStartY = popupY + POPUP_PADDING;
        for (int i = 0; i < count; i++) {
            PlayerSuggestion suggestion = CURRENT_SUGGESTIONS.get(i);
            int ry = rowStartY + i * ROW_HEIGHT;
            boolean hovered = isInside(mouseX, mouseY, popupX + 1, ry, popupWidth - 2, ROW_HEIGHT);
            boolean selected = (i == selectedIndex);

            if (selected) {
                guiGraphics.fill(popupX + 1, ry, popupX + popupWidth - 1, ry + ROW_HEIGHT, ROW_SELECTED_BG);
            } else if (hovered) {
                guiGraphics.fill(popupX + 1, ry, popupX + popupWidth - 1, ry + ROW_HEIGHT, ROW_HOVER_BG);
            }

            guiGraphics.fill(popupX + 1, ry + 1, popupX + 3, ry + ROW_HEIGHT - 1,
                    suggestion.isSelf ? SELF_BAR_COLOR : MENTION_BAR_COLOR);

            PlayerFaceRenderer.draw(guiGraphics, suggestion.skin, popupX + 6, ry + 2, 10);

            String rightTag = suggestion.isSelf ? selfTag : onlineTag;
            int badgeWidth = font.width(rightTag);
            int badgeColor = suggestion.isSelf ? 0x7E889B : 0x6EE7B7;
            guiGraphics.drawString(font, rightTag, popupX + popupWidth - badgeWidth - 5, ry + 4, badgeColor, false);

            int nameX = popupX + 20;
            int maxNameWidth = Math.max(40, popupWidth - 28 - badgeWidth);
            String fittedName = font.plainSubstrByWidth("@" + suggestion.name, maxNameWidth);
            int nameColor = suggestion.isSelf ? 0xC8D0DE : ChatMentionService.MENTION_COLOR_RGB;
            guiGraphics.drawString(font, fittedName, nameX, ry + 4, nameColor, true);
        }

        int footerY = rowStartY + count * ROW_HEIGHT + 2;
        Component hint = Component.translatable("gui.flexurloot.autocomplete.hint");
        String fittedHint = font.plainSubstrByWidth(hint.getString(), popupWidth - 10);
        guiGraphics.drawString(font, fittedHint, popupX + 5, footerY, 0x8F98AD, false);

        guiGraphics.pose().popPose();
    }

    public static boolean handleKeyPressed(ChatScreen chatScreen, int keyCode) {
        if (!FlexUrLootServerConfig.isChatMentionsEnabled()) {
            return false;
        }
        EditBox input = findChatInput(chatScreen);
        if (input == null) {
            return false;
        }
        refreshState(input);
        if (!isActive()) {
            return false;
        }

        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            selectedIndex = (selectedIndex + 1) % CURRENT_SUGGESTIONS.size();
            userNavigated = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP) {
            selectedIndex = (selectedIndex - 1 + CURRENT_SUGGESTIONS.size()) % CURRENT_SUGGESTIONS.size();
            userNavigated = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            applySelection(input, selectedIndex);
            return true;
        }
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && userNavigated) {
            applySelection(input, selectedIndex);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            dismissedAtStart = activeAtStart;
            CURRENT_SUGGESTIONS.clear();
            activeAtStart = -1;
            return true;
        }
        return false;
    }

    public static boolean handleMouseClick(ChatScreen chatScreen, double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !isActive()) {
            return false;
        }
        EditBox input = findChatInput(chatScreen);
        if (input == null) {
            return false;
        }
        if (!isInside(mouseX, mouseY, popupX, popupY, popupWidth, popupHeight)) {
            return false;
        }

        int rowStartY = popupY + POPUP_PADDING;
        int relY = (int) mouseY - rowStartY;
        if (relY >= 0) {
            int idx = relY / ROW_HEIGHT;
            if (idx >= 0 && idx < CURRENT_SUGGESTIONS.size()) {
                applySelection(input, idx);
                return true;
            }
        }
        return true;
    }

    private static void applySelection(EditBox input, int index) {
        if (index < 0 || index >= CURRENT_SUGGESTIONS.size()) {
            return;
        }
        PlayerSuggestion chosen = CURRENT_SUGGESTIONS.get(index);
        String text = input.getValue();
        int start = Math.max(0, Math.min(activeAtStart, text.length()));
        int end = Math.max(start, Math.min(activeTokenEnd, text.length()));

        String insertion = "@" + chosen.name;
        boolean needsTrailingSpace = end >= text.length() || text.charAt(end) != ' ';
        String replacement = needsTrailingSpace ? insertion + " " : insertion;

        String updated = text.substring(0, start) + replacement + text.substring(end);
        if (updated.length() > 256) {
            updated = updated.substring(0, 256);
        }
        input.setValue(updated);
        input.setCursorPosition(Math.min(start + replacement.length(), updated.length()));

        FlexSelectionTray.playClick(1.25F);
        reset();
    }

    private static void refreshState(EditBox input) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener connection = minecraft.getConnection();
        Collection<PlayerInfo> onlinePlayers = connection != null ? connection.getListedOnlinePlayers() : List.of();
        int onlineCount = onlinePlayers.size();

        String text = input.getValue();
        int cursor = input.getCursorPosition();
        if (text.equals(lastText) && cursor == lastCursor && onlineCount == lastOnlineCount) {
            return;
        }
        lastText = text;
        lastCursor = cursor;
        lastOnlineCount = onlineCount;

        if (text.startsWith("/")) {
            CURRENT_SUGGESTIONS.clear();
            activeAtStart = -1;
            dismissedAtStart = -1;
            return;
        }

        int atPos = findActiveAtStart(text, cursor);
        if (atPos < 0) {
            CURRENT_SUGGESTIONS.clear();
            activeAtStart = -1;
            dismissedAtStart = -1;
            return;
        }

        if (atPos == dismissedAtStart) {
            CURRENT_SUGGESTIONS.clear();
            activeAtStart = -1;
            return;
        }

        String rawQuery = text.substring(atPos + 1, cursor).toLowerCase(Locale.ROOT);
        int tokenEnd = cursor;
        while (tokenEnd < text.length() && !isTokenTerminator(text.charAt(tokenEnd))) {
            tokenEnd++;
        }

        activeAtStart = atPos;
        activeTokenEnd = tokenEnd;
        selectedIndex = 0;
        userNavigated = false;
        rebuildSuggestions(minecraft, onlinePlayers, rawQuery);
    }

    private static void rebuildSuggestions(Minecraft minecraft, Collection<PlayerInfo> onlinePlayers, String queryLower) {
        CURRENT_SUGGESTIONS.clear();
        if (onlinePlayers.isEmpty()) {
            return;
        }

        UUID localId = minecraft.player != null ? minecraft.player.getUUID() : null;
        List<PlayerSuggestion> prefixMatches = new ArrayList<>();
        List<PlayerSuggestion> containsMatches = new ArrayList<>();

        for (PlayerInfo info : onlinePlayers) {
            String name = info.getProfile().getName();
            if (name == null || name.isBlank()) {
                continue;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            boolean isSelf = localId != null && localId.equals(info.getProfile().getId());

            if (queryLower.isEmpty() || lower.startsWith(queryLower)) {
                prefixMatches.add(new PlayerSuggestion(name, lower, info.getSkin(), isSelf));
            } else if (lower.contains(queryLower)) {
                containsMatches.add(new PlayerSuggestion(name, lower, info.getSkin(), isSelf));
            }
        }

        Comparator<PlayerSuggestion> order = Comparator
                .comparing(PlayerSuggestion::isSelf)
                .thenComparing(PlayerSuggestion::nameLower);
        prefixMatches.sort(order);
        containsMatches.sort(order);

        for (PlayerSuggestion entry : prefixMatches) {
            if (CURRENT_SUGGESTIONS.size() >= MAX_RESULTS) {
                return;
            }
            CURRENT_SUGGESTIONS.add(entry);
        }
        for (PlayerSuggestion entry : containsMatches) {
            if (CURRENT_SUGGESTIONS.size() >= MAX_RESULTS) {
                return;
            }
            CURRENT_SUGGESTIONS.add(entry);
        }
    }

    private static int findActiveAtStart(String text, int cursor) {
        int pos = Math.min(cursor, text.length()) - 1;
        while (pos >= 0) {
            char c = text.charAt(pos);
            if (c == '@') {
                if (pos == 0 || !isWordChar(text.charAt(pos - 1))) {
                    return pos;
                }
                return -1;
            }
            if (isTokenTerminator(c) || c == '#') {
                return -1;
            }
            pos--;
        }
        return -1;
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static boolean isTokenTerminator(char c) {
        return Character.isWhitespace(c)
                || c == ',' || c == '.' || c == '!' || c == '?' || c == ';' || c == ':'
                || c == ')' || c == ']' || c == '}' || c == '"' || c == '\'' || c == '¡' || c == '¿';
    }

    @Nullable
    private static EditBox findChatInput(ChatScreen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox editBox) {
                return editBox;
            }
        }
        return null;
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private record PlayerSuggestion(String name, String nameLower, PlayerSkin skin, boolean isSelf) {
    }
}
