package com.flexurloot.client;

import static com.flexurloot.client.CobblemonSummaryArt.INFO_ICON;
import static com.flexurloot.client.CobblemonSummaryArt.MOVES_ICON;
import static com.flexurloot.client.CobblemonSummaryArt.PORTRAIT;
import static com.flexurloot.client.CobblemonSummaryArt.PORTRAIT_FRAME;
import static com.flexurloot.client.CobblemonSummaryArt.SHINY_ICON;
import static com.flexurloot.client.CobblemonSummaryArt.STATS_ICON;

import com.flexurloot.network.FlexPokemonPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public final class PokemonCardLayout {
    private static final int TEXT_HEIGHT = 10;
    private static final int CELL_PADDING = 3;
    private static final int CELL_INSET_Y = 1;
    private static final int CELL_GAP = 1;
    private static final int COLUMN_GAP = 6;
    private static final int DETAIL_INLINE_WIDTH = 104;
    private static final int MOVE_INLINE_WIDTH = 72;
    private static final int LABEL_BACKGROUND = 0x282828;
    private static final int VALUE_BACKGROUND = 0x4B4B4B;
    private static final int TEXT_COLOR = 0xF2F2F2;
    private static final int MUTED_COLOR = 0xD0D0D0;
    private static final int IV_COLOR = 0x81DDCA;
    private static final int EV_COLOR = 0xD6B7FF;
    private static final int[] STAT_COLORS = {MUTED_COLOR, TEXT_COLOR, IV_COLOR, EV_COLOR};
    private static final String KEY = "chat.flexurloot.pokemon.";

    private final FlexPokemonPayload snapshot;
    private final Set<CobblemonSummaryArt> availableArt = CobblemonSummaryArt.available();
    private final List<PlacedText> text = new ArrayList<>();
    private final List<PlacedArt> art = new ArrayList<>();
    private final List<CellBackground> backgrounds = new ArrayList<>();
    private @Nullable CobblemonPortrait portrait;
    private int width;
    private int height;
    private int lineHeight;
    private int portraitX;
    private int portraitY;
    private int portraitSize;
    private int statDivider;
    private int moveX;
    private int moveDivider;
    private int headerHeight;

    public PokemonCardLayout(FlexPokemonPayload snapshot) {
        this.snapshot = snapshot;
    }

    public FlexPokemonPayload snapshot() {
        return snapshot;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    boolean updateLineHeight(int newLineHeight) {
        boolean changed = lineHeight != 0 && lineHeight != newLineHeight;
        lineHeight = newLineHeight;
        return changed;
    }

    void reflow(Font font, int availableWidth, int lineHeight) {
        width = Mth.clamp(availableWidth, 20, 310);
        this.lineHeight = lineHeight;
        text.clear();
        art.clear();
        backgrounds.clear();
        int padding = width < 90 ? 3 : 7;
        int contentWidth = width - 2 * padding;
        int titleColor = snapshot.appearance().shiny() ? 0xFFE49A : TEXT_COLOR;
        int titleOffset = width >= 96 ? addIcon(INFO_ICON, padding, 2, 12) : 0;
        int shinyOffset = snapshot.appearance().shiny() && width >= 96 ? addIcon(SHINY_ICON, width - padding - 12, 2, 12) : 0;
        headerHeight = 5 + addWrapped(font, snapshot.name(), padding + titleOffset, 4, contentWidth - titleOffset - shinyOffset, titleColor);

        boolean framed = availableArt.contains(PORTRAIT_FRAME);
        portraitSize = Math.min(52, framed ? contentWidth * 66 / 77 : contentWidth);
        int frameWidth = framed ? Mth.ceil(portraitSize * 77 / 66.0F) : portraitSize;
        int frameHeight = framed ? Mth.ceil(portraitSize * 78 / 66.0F) : portraitSize;
        boolean sidePortrait = contentWidth - frameWidth - COLUMN_GAP >= DETAIL_INLINE_WIDTH + 16;
        int frameX = sidePortrait ? padding : (width - frameWidth) / 2;
        int frameY = headerHeight + 4;
        portraitX = frameX + (framed ? Math.round(portraitSize * 6 / 66.0F) : 0);
        portraitY = frameY + (framed ? Math.round(portraitSize * 7 / 66.0F) : 0);
        addArt(PORTRAIT, portraitX, portraitY, portraitSize, portraitSize);
        addArt(PORTRAIT_FRAME, frameX, frameY, frameWidth, frameHeight);

        int detailsX = sidePortrait ? frameX + frameWidth + COLUMN_GAP : padding;
        int detailsY = sidePortrait ? frameY : frameY + frameHeight + 4;
        int detailsWidth = width - padding - detailsX;
        List<CardField> details = snapshot.details().stream().map(CardField::detail).toList();
        int detailsEnd = addGrid(font, details, detailsX, detailsY, detailsWidth, detailsWidth >= 2 * DETAIL_INLINE_WIDTH + COLUMN_GAP, false);

        statDivider = Math.max(detailsEnd, frameY + frameHeight) + 4;
        boolean sideMoves = width >= 250;
        int statsWidth = sideMoves ? Math.max(152, contentWidth * 3 / 5) : contentWidth;
        int statsEnd = addStats(font, padding, statDivider + 4, statsWidth);
        moveX = sideMoves ? padding + statsWidth + 10 : padding;
        moveDivider = sideMoves ? statDivider : statsEnd + 3;
        int movesY = moveDivider + 4;
        int movesWidth = width - moveX - padding;
        int movesOffset = movesWidth >= 65 ? addIcon(MOVES_ICON, moveX, movesY, 9) : 0;
        movesY += addWrapped(font, Component.translatable(KEY + "moves"), moveX + movesOffset, movesY, movesWidth - movesOffset, MUTED_COLOR);
        List<CardField> moves = snapshot.moves().isEmpty()
                ? List.of(new CardField(Component.translatable(KEY + "none"), null))
                : snapshot.moves().stream().map(CardField::move).toList();
        int movesEnd = addGrid(font, moves, moveX, movesY + 2, movesWidth, movesWidth >= 166, true);
        height = Math.max(statsEnd, movesEnd) + padding;
    }

    private int addGrid(Font font, List<CardField> fields, int x, int y, int availableWidth, boolean twoColumns, boolean alignValueRight) {
        int cellWidth = twoColumns ? (availableWidth - COLUMN_GAP) / 2 : availableWidth;
        int columns = twoColumns ? 2 : 1;
        int valueColumnWidth = alignValueRight
                ? fields.stream().map(CardField::value).filter(Objects::nonNull).mapToInt(font::width).max().orElse(0)
                : 0;
        for (int i = 0; i < fields.size(); i += columns) {
            Cell first = measureCell(font, fields.get(i), cellWidth, alignValueRight, valueColumnWidth);
            Cell second = twoColumns && i + 1 < fields.size()
                    ? measureCell(font, fields.get(i + 1), cellWidth, alignValueRight, valueColumnWidth) : null;
            int rowHeight = second == null ? first.height() : Math.max(first.height(), second.height());
            placeCell(font, first, x, y, rowHeight, alignValueRight);
            if (second != null) {
                placeCell(font, second, x + cellWidth + COLUMN_GAP, y, rowHeight, alignValueRight);
            }
            y += rowHeight + CELL_GAP;
        }
        return y;
    }

    private Cell measureCell(Font font, CardField field, int width, boolean alignValueRight, int valueColumnWidth) {
        Component value = field.value();
        boolean stacked = value != null && width < (alignValueRight ? MOVE_INLINE_WIDTH : DETAIL_INLINE_WIDTH);
        int labelWidth = width;
        if (value != null && !stacked) {
            labelWidth = alignValueRight
                    ? width - Math.min(valueColumnWidth + 2 * CELL_PADDING, width / 2)
                    : Math.min(font.width(field.label()) + 2 * CELL_PADDING, width * 3 / 5);
        }
        int valueWidth = stacked ? width : width - labelWidth;
        TextBlock label = measureText(font, field.label(), labelWidth - 2 * CELL_PADDING);
        TextBlock measuredValue = value == null ? null : measureText(font, value, valueWidth - 2 * CELL_PADDING);
        return new Cell(label, measuredValue, labelWidth, valueWidth, stacked);
    }

    private void placeCell(Font font, Cell cell, int x, int y, int rowHeight, boolean alignValueRight) {
        int labelHeight = cell.stacked() ? cell.label().height() + 2 * CELL_INSET_Y : rowHeight;
        backgrounds.add(new CellBackground(x, y, cell.labelWidth(), labelHeight, LABEL_BACKGROUND));
        placeText(font, cell.label(), x + CELL_PADDING, y + CELL_INSET_Y, cell.labelWidth() - 2 * CELL_PADDING,
                alignValueRight ? TEXT_COLOR : MUTED_COLOR, false);
        if (cell.value() == null) {
            return;
        }
        int valueX = cell.stacked() ? x : x + cell.labelWidth();
        int valueY = cell.stacked() ? y + labelHeight : y;
        int valueHeight = cell.stacked() ? rowHeight - labelHeight : rowHeight;
        backgrounds.add(new CellBackground(valueX, valueY, cell.valueWidth(), valueHeight, VALUE_BACKGROUND));
        placeText(font, cell.value(), valueX + CELL_PADDING, valueY + CELL_INSET_Y, cell.valueWidth() - 2 * CELL_PADDING,
                alignValueRight ? MUTED_COLOR : TEXT_COLOR, alignValueRight && !cell.stacked());
    }

    private int addIcon(CobblemonSummaryArt texture, int x, int y, int size) {
        if (!availableArt.contains(texture)) {
            return 0;
        }
        addArt(texture, x, y, size, size);
        return size + 3;
    }

    private void addArt(CobblemonSummaryArt texture, int x, int y, int width, int height) {
        if (availableArt.contains(texture)) {
            art.add(new PlacedArt(texture, x, y, width, height));
        }
    }

    private int addStats(Font font, int x, int y, int availableWidth) {
        List<Component> headings = List.of(Component.translatable(KEY + "base"), Component.translatable(KEY + "value"),
                Component.literal("IV"), Component.literal("EV"));
        List<List<Component>> values = snapshot.stats().stream().map(PokemonCardLayout::statValues).toList();
        int[] columns = new int[headings.size()];
        int statsWidth = 0;
        for (int column = 0; column < columns.length; column++) {
            int columnWidth = font.width(headings.get(column));
            for (List<Component> row : values) {
                columnWidth = Math.max(columnWidth, font.width(row.get(column)));
            }
            columns[column] = columnWidth;
            statsWidth += columnWidth + COLUMN_GAP;
        }
        int nameWidth = availableWidth - statsWidth;
        if (nameWidth < 43) {
            for (FlexPokemonPayload.Stat stat : snapshot.stats()) {
                y += addWrapped(font, stat.name(), x, y, availableWidth, TEXT_COLOR);
                y += addWrapped(font, Component.translatable(KEY + "stat_values", stat.base(), stat.value(), stat.iv(), stat.ev()),
                        x, y, availableWidth, MUTED_COLOR);
                y += 2;
            }
            return y;
        }

        int iconOffset = addIcon(STATS_ICON, x, y, 9);
        placeStatValues(font, headings, columns, x + nameWidth, y);
        y += addWrapped(font, Component.translatable(KEY + "stat"), x + iconOffset, y, nameWidth - iconOffset, MUTED_COLOR) + 2;
        for (int row = 0; row < values.size(); row++) {
            placeStatValues(font, values.get(row), columns, x + nameWidth, y);
            y += addWrapped(font, snapshot.stats().get(row).name(), x, y, nameWidth, TEXT_COLOR);
        }
        return y;
    }

    private static List<Component> statValues(FlexPokemonPayload.Stat stat) {
        return List.of(Component.literal(Integer.toString(stat.base())), Component.literal(Integer.toString(stat.value())),
                Component.literal(Integer.toString(stat.iv())), Component.literal(Integer.toString(stat.ev())));
    }

    private void placeStatValues(Font font, List<Component> values, int[] columns, int x, int y) {
        for (int column = 0; column < columns.length; column++) {
            x += COLUMN_GAP + columns[column];
            FormattedCharSequence line = values.get(column).getVisualOrderText();
            text.add(new PlacedText(line, x - font.width(line), y, STAT_COLORS[column]));
        }
    }

    private int addWrapped(Font font, Component content, int x, int y, int availableWidth, int color) {
        TextBlock block = measureText(font, content, availableWidth);
        placeText(font, block, x, y, availableWidth, color, false);
        return block.height();
    }

    private static TextBlock measureText(Font font, Component content, int width) {
        List<FormattedCharSequence> lines = font.split(content, Math.max(1, width));
        return new TextBlock(lines, font.lineHeight + Math.max(0, lines.size() - 1) * TEXT_HEIGHT);
    }

    private void placeText(Font font, TextBlock block, int x, int y, int width, int color, boolean alignRight) {
        for (FormattedCharSequence line : block.lines()) {
            int lineX = alignRight ? x + width - font.width(line) : x;
            text.add(new PlacedText(line, lineX, y, color));
            y += TEXT_HEIGHT;
        }
    }

    public void render(GuiGraphics graphics, Font font, float scale, int top, int visibleTop, int visibleBottom, int alpha) {
        int bottom = Math.min(top + height, visibleBottom);
        if (bottom <= visibleTop) {
            return;
        }
        graphics.enableScissor(
                Mth.floor(4 * scale), Mth.floor(visibleTop * scale),
                Mth.ceil((4 + width) * scale), Mth.ceil(bottom * scale)
        );
        graphics.pose().pushPose();
        try {
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.pose().translate(4, top, 60);
            graphics.fill(0, 0, width, height, withAlpha(0x373737, alpha));
            graphics.fill(1, 1, width - 1, headerHeight, withAlpha(0x5E5E5E, alpha));
            graphics.renderOutline(0, 0, width, height, withAlpha(0x838383, alpha));
            graphics.fill(2, statDivider, width - 2, statDivider + 1, withAlpha(0x747474, alpha));
            if (moveDivider == statDivider) {
                graphics.fill(moveX - 5, statDivider + 1, moveX - 4, height - 3, withAlpha(0x747474, alpha));
            } else {
                graphics.fill(2, moveDivider, width - 2, moveDivider + 1, withAlpha(0x747474, alpha));
            }
            graphics.fill(portraitX, portraitY, portraitX + portraitSize, portraitY + portraitSize, withAlpha(0x262626, alpha));
            for (CellBackground background : backgrounds) {
                graphics.fill(background.x(), background.y(), background.x() + background.width(),
                        background.y() + background.height(), withAlpha(background.color(), alpha));
            }
            drawSummaryArt(graphics, alpha);
            for (PlacedText label : text) {
                graphics.drawString(font, label.line(), label.x(), label.y(), withAlpha(label.color(), alpha), false);
            }
            if (top + portraitY < bottom && top + portraitY + portraitSize > visibleTop) {
                drawPortrait(graphics, font, alpha, scale, top, visibleTop, bottom);
            }
        } finally {
            graphics.flush();
            graphics.pose().popPose();
            graphics.disableScissor();
        }
    }

    private void drawSummaryArt(GuiGraphics graphics, int alpha) {
        if (art.isEmpty()) {
            return;
        }
        graphics.flush();
        float[] previousColor = RenderSystem.getShaderColor().clone();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor(1, 1, 1, alpha / 255.0F);
        try {
            for (PlacedArt part : art) {
                part.texture().draw(graphics, part.x(), part.y(), part.width(), part.height());
            }
        } finally {
            graphics.setColor(previousColor[0], previousColor[1], previousColor[2], previousColor[3]);
            RenderSystem.disableBlend();
        }
    }

    private void drawPortrait(GuiGraphics graphics, Font font, int alpha, float scale, int top, int visibleTop, int bottom) {
        graphics.enableScissor(
                Mth.floor((4 + portraitX) * scale), Mth.floor(Math.max(visibleTop, top + portraitY) * scale),
                Mth.ceil((4 + portraitX + portraitSize) * scale), Mth.ceil(Math.min(bottom, top + portraitY + portraitSize) * scale)
        );
        try {
            if (portrait == null) {
                portrait = new CobblemonPortrait(snapshot.appearance());
            }
            if (!portrait.render(graphics, portraitX, portraitY, portraitSize, alpha)) {
                graphics.drawString(font, "?", portraitX + (portraitSize - font.width("?")) / 2,
                        portraitY + (portraitSize - font.lineHeight) / 2, withAlpha(MUTED_COLOR, alpha), false);
            }
        } finally {
            graphics.flush();
            graphics.disableScissor();
        }
    }

    private static int withAlpha(int rgb, int alpha) {
        return rgb | (alpha << 24);
    }

    private record PlacedText(FormattedCharSequence line, int x, int y, int color) {
    }

    private record PlacedArt(CobblemonSummaryArt texture, int x, int y, int width, int height) {
    }

    private record CellBackground(int x, int y, int width, int height, int color) {
    }

    private record TextBlock(List<FormattedCharSequence> lines, int height) {
    }

    private record Cell(TextBlock label, @Nullable TextBlock value, int labelWidth, int valueWidth, boolean stacked) {
        int height() {
            int labelHeight = label.height() + 2 * CELL_INSET_Y;
            if (value == null) {
                return labelHeight;
            }
            int valueHeight = value.height() + 2 * CELL_INSET_Y;
            return stacked ? labelHeight + valueHeight : Math.max(labelHeight, valueHeight);
        }
    }

    private record CardField(Component label, @Nullable Component value) {
        static CardField detail(Component component) {
            // Read the two components already sent by the server, preserving the 1.3.0 payload format.
            List<Component> siblings = component.getSiblings();
            if (siblings.size() == 2 && siblings.getFirst().getString().equals("  ")) {
                return new CardField(component.plainCopy(), siblings.getLast());
            }
            return new CardField(component, null);
        }

        static CardField move(Component component) {
            List<Component> siblings = component.getSiblings();
            if (!siblings.isEmpty() && siblings.getLast().getContents() instanceof TranslatableContents pp
                    && (KEY + "pp").equals(pp.getKey())) {
                var name = component.plainCopy().setStyle(component.getStyle());
                siblings.subList(0, siblings.size() - 1).forEach(name::append);
                return new CardField(name, siblings.getLast().plainCopy());
            }
            return new CardField(component, null);
        }
    }
}
