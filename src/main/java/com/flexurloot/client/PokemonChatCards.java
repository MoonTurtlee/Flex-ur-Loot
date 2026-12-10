package com.flexurloot.client;

import com.flexurloot.network.FlexPokemonPayload;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import org.jetbrains.annotations.Nullable;

public final class PokemonChatCards {
    // Chat keeps 100 messages. A 256-character chat message can fit at most 23 Pokémon references.
    private static final int MAX_SNAPSHOTS = 2500;
    private static final Map<UUID, FlexPokemonPayload> SNAPSHOTS = new LinkedHashMap<>();
    private static @Nullable PokemonCardLayout expanded;

    private PokemonChatCards() {
    }

    public static void receive(FlexPokemonPayload snapshot) {
        SNAPSHOTS.put(snapshot.id(), snapshot);
        if (SNAPSHOTS.size() > MAX_SNAPSHOTS) {
            SNAPSHOTS.remove(SNAPSHOTS.keySet().iterator().next());
        }
    }

    public static void clear() {
        SNAPSHOTS.clear();
        expanded = null;
    }

    public static boolean handleClick(double mouseX, double mouseY) {
        if (SNAPSHOTS.isEmpty()) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ChatComponent chat = minecraft.gui.getChat();
        ChatAccess cardAccess = (ChatAccess) chat;
        if (cardAccess.flexurloot$isOverPokemonCard(mouseX, mouseY)) {
            expanded = null;
            cardAccess.flexurloot$refreshPokemonCard();
            return true;
        }
        FlexPokemonPayload snapshot = getSnapshot(chat.getClickedComponentStyleAt(mouseX, mouseY));
        if (snapshot == null) {
            return false;
        }
        expanded = isExpanded(snapshot.id()) ? null : new PokemonCardLayout(snapshot);
        cardAccess.flexurloot$refreshPokemonCard();
        return true;
    }

    public static boolean needsReflow(int lineHeight) {
        return expanded != null && expanded.updateLineHeight(lineHeight);
    }

    public static boolean hasExpandedCard() {
        return expanded != null;
    }

    public static @Nullable Style withClickHint(@Nullable Style style) {
        if (SNAPSHOTS.isEmpty()) {
            return style;
        }
        FlexPokemonPayload snapshot = getSnapshot(style);
        if (snapshot == null) {
            return style;
        }
        boolean isExpanded = isExpanded(snapshot.id());
        Component linkTooltip = style.getHoverEvent().getValue(HoverEvent.Action.SHOW_TEXT);
        Component hint = Component.translatable(isExpanded ? "chat.flexurloot.pokemon.collapse" : "chat.flexurloot.pokemon.expand")
                .setStyle(linkTooltip.getStyle());
        return style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hint));
    }

    public static List<FormattedCharSequence> appendCardRows(List<FormattedCharSequence> lines, Font font, int width, int lineHeight) {
        if (expanded == null) {
            return lines;
        }

        for (FormattedCharSequence line : lines) {
            if (line.accept((index, style, codePoint) -> !isExpanded(FlexPokemonPayload.getLinkId(style)))) {
                continue;
            }

            expanded.reflow(font, width, lineHeight);
            int rows = (expanded.height() + lineHeight - 1) / lineHeight;
            List<FormattedCharSequence> withCard = new ArrayList<>(lines.size() + rows);
            withCard.addAll(lines);
            for (int row = 0; row < rows; row++) {
                withCard.add(new CardRow(expanded, row));
            }
            return withCard;
        }

        return lines;
    }

    private static boolean isExpanded(@Nullable UUID id) {
        return expanded != null && expanded.snapshot().id().equals(id);
    }

    private static @Nullable FlexPokemonPayload getSnapshot(@Nullable Style style) {
        UUID id = FlexPokemonPayload.getLinkId(style);
        if (id != null && isExpanded(id)) {
            return expanded.snapshot();
        }
        return id == null ? null : SNAPSHOTS.get(id);
    }

    public interface ChatAccess {
        boolean flexurloot$isOverPokemonCard(double mouseX, double mouseY);

        void flexurloot$refreshPokemonCard();
    }

    /** A real chat row keeps pagination, scrolling and message deletion in Minecraft's layout. */
    public record CardRow(PokemonCardLayout layout, int index) implements FormattedCharSequence {
        @Override
        public boolean accept(FormattedCharSink sink) {
            return true;
        }
    }
}
