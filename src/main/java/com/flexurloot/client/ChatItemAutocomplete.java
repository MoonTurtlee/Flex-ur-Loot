package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.config.FlexUrLootServerConfig;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Lightweight visual '#' autocomplete popup inside ChatScreen.
 * Shows matching items from the player's own inventory first (preserving real enchants/prestige),
 * followed by matching items from the full Minecraft + modded item registry (clean unowned references).
 */
public final class ChatItemAutocomplete {
    private static final int MAX_RESULTS = 7;
    private static final int MAX_INVENTORY_RESULTS = 4;
    private static final int ROW_HEIGHT = 15;
    private static final int FOOTER_HEIGHT = 11;
    private static final int POPUP_PADDING = 3;
    private static final int MIN_POPUP_WIDTH = 220;
    private static final int MAX_POPUP_WIDTH = 310;

    private static final int BG_COLOR = 0xE810131A;
    private static final int ROW_SELECTED_BG = 0xCC24354D;
    private static final int ROW_HOVER_BG = 0xAA1C2638;
    private static final int INV_BAR_COLOR = 0xFF2EE59D;
    private static final int CAT_BAR_COLOR = 0xFF5A657C;

    private static final List<Suggestion> CURRENT_SUGGESTIONS = new ArrayList<>(MAX_RESULTS);
    private static CatalogEntry[] catalogIndex = new CatalogEntry[0];
    private static String indexedLanguage = "";

    private static String lastText = "";
    private static int lastCursor = -1;
    private static int activeHashStart = -1;
    private static int activeTokenEnd = -1;
    private static int selectedIndex = 0;
    private static boolean userNavigated = false;
    private static int dismissedHashStart = -1;

    private static int popupX;
    private static int popupY;
    private static int popupWidth;
    private static int popupHeight;

    private ChatItemAutocomplete() {
    }

    public static void reset() {
        CURRENT_SUGGESTIONS.clear();
        lastText = "";
        lastCursor = -1;
        activeHashStart = -1;
        activeTokenEnd = -1;
        selectedIndex = 0;
        userNavigated = false;
        dismissedHashStart = -1;
    }

    public static void clearIndex() {
        catalogIndex = new CatalogEntry[0];
        indexedLanguage = "";
        reset();
    }

    public static boolean isActive() {
        return activeHashStart >= 0 && !CURRENT_SUGGESTIONS.isEmpty();
    }

    public static void render(ChatScreen chatScreen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (!FlexUrLootServerConfig.isChatPlaceholderEnabled()) {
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

        String prefixBeforeHash = input.getValue().substring(0, Math.min(activeHashStart, input.getValue().length()));
        int desiredX = 4 + font.width(prefixBeforeHash);
        popupX = Math.max(4, Math.min(desiredX, chatScreen.width - popupWidth - 4));

        int accentBorder = FlexUrLootClientConfig.withAlpha(FlexUrLootClientConfig.getAccentRgb(), 0xFF);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 350.0F);

        guiGraphics.fill(popupX, popupY, popupX + popupWidth, popupY + popupHeight, BG_COLOR);
        FlexSelectionTray.drawBorder(guiGraphics, popupX, popupY, popupWidth, popupHeight, accentBorder);

        int rowStartY = popupY + POPUP_PADDING;
        for (int i = 0; i < count; i++) {
            Suggestion suggestion = CURRENT_SUGGESTIONS.get(i);
            int ry = rowStartY + i * ROW_HEIGHT;
            boolean hovered = isInside(mouseX, mouseY, popupX + 1, ry, popupWidth - 2, ROW_HEIGHT);
            boolean selected = (i == selectedIndex);

            if (selected) {
                guiGraphics.fill(popupX + 1, ry, popupX + popupWidth - 1, ry + ROW_HEIGHT, ROW_SELECTED_BG);
            } else if (hovered) {
                guiGraphics.fill(popupX + 1, ry, popupX + popupWidth - 1, ry + ROW_HEIGHT, ROW_HOVER_BG);
            }

            // Left category accent bar (emerald = your inventory, slate = catalog reference)
            guiGraphics.fill(popupX + 1, ry + 1, popupX + 3, ry + ROW_HEIGHT - 1, suggestion.fromInventory ? INV_BAR_COLOR : CAT_BAR_COLOR);

            // Real scaled item icon (uniform 0.75F keeps 3D block lighting crisp)
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(popupX + 6.0F, ry + 1.5F, 50.0F);
            guiGraphics.pose().scale(0.75F, 0.75F, 0.75F);
            guiGraphics.renderFakeItem(suggestion.stack, 0, 0);
            guiGraphics.pose().popPose();

            // Right-aligned tag (held/inventory badge or catalog ID)
            int badgeWidth = font.width(suggestion.rightTag);
            int maxBadgeWidth = popupWidth / 2 - 12;
            String badgeText = badgeWidth > maxBadgeWidth
                    ? font.plainSubstrByWidth(suggestion.rightTag, maxBadgeWidth)
                    : suggestion.rightTag;
            int actualBadgeW = font.width(badgeText);
            int badgeColor = suggestion.fromInventory ? 0x6EE7B7 : 0x7E889B;
            guiGraphics.drawString(font, badgeText, popupX + popupWidth - actualBadgeW - 5, ry + 4, badgeColor, false);

            // Left item display name (preserves rarity color)
            int nameX = popupX + 22;
            int maxNameWidth = Math.max(40, popupWidth - 30 - actualBadgeW);
            String fittedName = font.plainSubstrByWidth(suggestion.displayName, maxNameWidth);
            Component styledName = Component.literal(fittedName).withStyle(suggestion.stack.getRarity().getStyleModifier());
            guiGraphics.drawString(font, styledName, nameX, ry + 4, 0xFFFFFF, true);
        }

        // Compact footer hint
        int footerY = rowStartY + count * ROW_HEIGHT + 2;
        Component hint = Component.translatable("gui.flexurloot.autocomplete.hint");
        String fittedHint = font.plainSubstrByWidth(hint.getString(), popupWidth - 10);
        guiGraphics.drawString(font, fittedHint, popupX + 5, footerY, 0x8F98AD, false);

        guiGraphics.pose().popPose();
    }

    public static boolean handleKeyPressed(ChatScreen chatScreen, int keyCode) {
        if (!FlexUrLootServerConfig.isChatPlaceholderEnabled()) {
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
            dismissedHashStart = activeHashStart;
            CURRENT_SUGGESTIONS.clear();
            activeHashStart = -1;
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
        Suggestion chosen = CURRENT_SUGGESTIONS.get(index);
        String text = input.getValue();
        int start = Math.max(0, Math.min(activeHashStart, text.length()));
        int end = Math.max(start, Math.min(activeTokenEnd, text.length()));

        String insertion = chosen.insertToken;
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
        String text = input.getValue();
        int cursor = input.getCursorPosition();
        if (text.equals(lastText) && cursor == lastCursor) {
            return;
        }
        lastText = text;
        lastCursor = cursor;

        // Never open inside slash commands (/give, /flex, etc.)
        if (text.startsWith("/")) {
            CURRENT_SUGGESTIONS.clear();
            activeHashStart = -1;
            dismissedHashStart = -1;
            return;
        }

        int hashPos = findActiveHashStart(text, cursor);
        if (hashPos < 0) {
            CURRENT_SUGGESTIONS.clear();
            activeHashStart = -1;
            dismissedHashStart = -1;
            return;
        }

        if (hashPos == dismissedHashStart) {
            CURRENT_SUGGESTIONS.clear();
            activeHashStart = -1;
            return;
        }

        String rawQuery = text.substring(hashPos + 1, cursor);

        // Find end of token if cursor is in the middle of a word (stop before whitespace or trailing punctuation)
        int tokenEnd = cursor;
        while (tokenEnd < text.length() && !isTokenTerminator(text.charAt(tokenEnd))) {
            tokenEnd++;
        }

        activeHashStart = hashPos;
        activeTokenEnd = tokenEnd;
        selectedIndex = 0;
        userNavigated = false;
        rebuildSuggestions(normalize(rawQuery));
    }

    private static int findActiveHashStart(String text, int cursor) {
        int pos = Math.min(cursor, text.length()) - 1;
        while (pos >= 0) {
            char c = text.charAt(pos);
            if (c == '#') {
                // Allow start-of-string, whitespace, or punctuation like !#, ¿#, (# before '#'
                if (pos == 0 || !isWordChar(text.charAt(pos - 1))) {
                    return pos;
                }
                return -1;
            }
            if (isTokenTerminator(c) || c == '@') {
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
                || c == ',' || c == '!' || c == '?' || c == ';' || c == ')' || c == ']' || c == '}'
                || c == '"' || c == '\'' || c == '¡' || c == '¿';
    }

    private static void rebuildSuggestions(String normalizedQuery) {
        CURRENT_SUGGESTIONS.clear();
        Minecraft minecraft = Minecraft.getInstance();
        ensureCatalogIndex(minecraft);

        // 1. Player's own inventory matches first (held item + hotbar/main/armor/offhand)
        if (minecraft.player != null) {
            Inventory inv = minecraft.player.getInventory();
            int heldSlot = inv.selected;
            ItemStack held = inv.getItem(heldSlot);
            boolean hasHeld = !held.isEmpty();
            if (!hasHeld && !inv.offhand.isEmpty() && !inv.offhand.getFirst().isEmpty()) {
                held = inv.offhand.getFirst();
                hasHeld = true;
                heldSlot = Inventory.SLOT_OFFHAND;
            }

            if (hasHeld && matchesStack(held, normalizedQuery)) {
                String heldTag = Component.translatable("gui.flexurloot.autocomplete.held").getString();
                CURRENT_SUGGESTIONS.add(new Suggestion(held, held.getHoverName().getString(), "#", heldTag, true));
            }

            int invAdded = CURRENT_SUGGESTIONS.size();
            String invTag = Component.translatable("gui.flexurloot.autocomplete.inv").getString();
            int size = inv.getContainerSize();
            for (int slot = 0; slot < size && invAdded < MAX_INVENTORY_RESULTS; slot++) {
                if (slot == heldSlot) {
                    continue;
                }
                ItemStack stack = inv.getItem(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                if (matchesStack(stack, normalizedQuery)) {
                    CURRENT_SUGGESTIONS.add(new Suggestion(stack, stack.getHoverName().getString(), "#inv:" + slot, invTag, true));
                    invAdded++;
                }
            }
        }

        // 2. Full catalog matches (vanilla + modded items) — only show when user typed >=1 char or inventory has space
        int remaining = MAX_RESULTS - CURRENT_SUGGESTIONS.size();
        if (remaining <= 0) {
            return;
        }

        if (normalizedQuery.isEmpty()) {
            // When user just typed '#', keep popup focused on their inventory (plus a few iconic catalog items if inventory is nearly empty)
            return;
        }

        // Two-pass ranking: prefix matches first, then substring matches
        List<CatalogEntry> prefixMatches = new ArrayList<>(remaining);
        List<CatalogEntry> containsMatches = new ArrayList<>(remaining);

        for (CatalogEntry entry : catalogIndex) {
            if (entry.normalizedName.startsWith(normalizedQuery) || entry.pathLower.startsWith(normalizedQuery)) {
                prefixMatches.add(entry);
                if (prefixMatches.size() >= remaining) {
                    break;
                }
            } else if (containsMatches.size() < remaining
                    && (entry.normalizedName.contains(normalizedQuery) || entry.fullIdLower.contains(normalizedQuery))) {
                containsMatches.add(entry);
            }
        }

        for (CatalogEntry entry : prefixMatches) {
            if (CURRENT_SUGGESTIONS.size() >= MAX_RESULTS) {
                break;
            }
            CURRENT_SUGGESTIONS.add(new Suggestion(entry.stack, entry.displayName, "#" + entry.shortToken, entry.shortToken, false));
        }
        for (CatalogEntry entry : containsMatches) {
            if (CURRENT_SUGGESTIONS.size() >= MAX_RESULTS) {
                break;
            }
            CURRENT_SUGGESTIONS.add(new Suggestion(entry.stack, entry.displayName, "#" + entry.shortToken, entry.shortToken, false));
        }
    }

    private static boolean matchesStack(ItemStack stack, String normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        String name = normalize(stack.getHoverName().getString());
        if (name.contains(normalizedQuery)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null && id.toString().toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    private static void ensureCatalogIndex(Minecraft minecraft) {
        String lang = minecraft.getLanguageManager().getSelected();
        if (catalogIndex.length > 0 && lang.equals(indexedLanguage)) {
            return;
        }

        List<CatalogEntry> built = new ArrayList<>(1500);
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            String displayName = stack.getHoverName().getString();
            String fullId = id.toString().toLowerCase(Locale.ROOT);
            String path = id.getPath().toLowerCase(Locale.ROOT);
            String shortToken = "minecraft".equals(id.getNamespace()) ? path : fullId;
            built.add(new CatalogEntry(stack, displayName, normalize(displayName), path, fullId, shortToken));
        }
        catalogIndex = built.toArray(new CatalogEntry[0]);
        indexedLanguage = lang;
    }

    private static String normalize(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        // Fast-path ASCII strings (skip Normalizer allocation!)
        boolean allAscii = true;
        for (int i = 0; i < lower.length(); i++) {
            if (lower.charAt(i) >= 128) {
                allAscii = false;
                break;
            }
        }
        if (allAscii) {
            return lower;
        }
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) {
                sb.append(c);
            }
        }
        return sb.toString();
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

    private record CatalogEntry(
            ItemStack stack,
            String displayName,
            String normalizedName,
            String pathLower,
            String fullIdLower,
            String shortToken
    ) {
    }

    private record Suggestion(
            ItemStack stack,
            String displayName,
            String insertToken,
            String rightTag,
            boolean fromInventory
    ) {
    }
}
