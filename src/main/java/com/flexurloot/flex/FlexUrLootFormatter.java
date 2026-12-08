package com.flexurloot.flex;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class FlexUrLootFormatter {
    public static final char ICON_CHAR = '\uE000';
    public static final String ICON_PLACEHOLDER = String.valueOf(ICON_CHAR);

    private FlexUrLootFormatter() {
    }

    public static MutableComponent formatItemStack(ItemStack stack) {
        return formatItemStack(stack, FlexEffect.NONE);
    }

    public static MutableComponent formatItemStack(ItemStack stack, FlexEffect requestedEffect) {
        return formatItemStack(stack, requestedEffect, null);
    }

    public static MutableComponent formatItemStack(ItemStack stack, FlexEffect requestedEffect, @Nullable String senderName) {
        ItemStack copy = stack.copy();
        FlexEffect resolved = (requestedEffect == null ? FlexEffect.NONE : requestedEffect).resolveFor(copy);
        return Component.literal(ICON_PLACEHOLDER).withStyle(style -> {
            Style styled = style
                    .withFont(resolved.fontId())
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(copy)));
            if (senderName != null && !senderName.isBlank()) {
                styled = styled.withInsertion(senderName);
            }
            return styled;
        });
    }

    public static MutableComponent formatItemStackWithName(ItemStack stack, FlexEffect requestedEffect, @Nullable String senderName) {
        ItemStack copy = stack.copy();
        MutableComponent icon = formatItemStack(copy, requestedEffect, senderName);

        MutableComponent name = copy.getHoverName().copy()
                .withStyle(copy.getRarity().getStyleModifier());
        if (copy.has(DataComponents.CUSTOM_NAME)) {
            name.withStyle(ChatFormatting.ITALIC);
        }
        if (copy.getCount() > 1) {
            name.append(Component.literal(" x" + copy.getCount()).withStyle(ChatFormatting.GRAY));
        }

        HoverEvent hoverEvent = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(copy));
        name.withStyle(style -> {
            Style styled = style.withHoverEvent(hoverEvent);
            if (senderName != null && !senderName.isBlank()) {
                styled = styled.withInsertion(senderName);
            }
            return styled;
        });

        return Component.empty().append(icon).append(Component.literal(" ")).append(name);
    }

    /**
     * Formats an unowned catalog item reference icon only (no name, strictly FlexEffect.NONE).
     */
    public static MutableComponent formatItemReference(ItemStack stack) {
        ItemStack copy = stack.copy();
        HoverEvent hoverEvent = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(copy));
        return Component.literal(ICON_PLACEHOLDER).withStyle(style -> style
                .withFont(FlexEffect.NONE.fontId())
                .withHoverEvent(hoverEvent)
        );
    }

    /**
     * Formats an unowned catalog item reference cleanly: inline icon + item name + hover tooltip,
     * strictly with FlexEffect.NONE and no prestige/showcase trigger.
     */
    public static MutableComponent formatItemReferenceWithName(ItemStack stack) {
        ItemStack copy = stack.copy();
        HoverEvent hoverEvent = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(copy));

        MutableComponent icon = Component.literal(ICON_PLACEHOLDER).withStyle(style -> style
                .withFont(FlexEffect.NONE.fontId())
                .withHoverEvent(hoverEvent)
        );

        MutableComponent name = copy.getHoverName().copy()
                .withStyle(copy.getRarity().getStyleModifier());
        if (copy.getCount() > 1) {
            name.append(Component.literal(" x" + copy.getCount()).withStyle(ChatFormatting.GRAY));
        }
        name.withStyle(style -> style.withHoverEvent(hoverEvent));

        return Component.empty().append(icon).append(Component.literal(" ")).append(name);
    }

    public static MutableComponent formatItemStacks(List<ItemStack> stacks, FlexEffect requestedEffect) {
        return formatItemStacks(stacks, requestedEffect, null);
    }

    public static MutableComponent formatItemStacks(List<ItemStack> stacks, FlexEffect requestedEffect, @Nullable String senderName) {
        if (stacks.size() == 1) {
            ItemStack single = stacks.getFirst();
            return single.isEmpty() ? Component.empty() : formatItemStackWithName(single, requestedEffect, senderName);
        }

        MutableComponent combined = Component.empty();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                combined.append(formatItemStack(stack, requestedEffect, senderName));
            }
        }
        return combined;
    }

    @Nullable
    public static FlexEffect getIconEffect(Style style) {
        if (style == null) {
            return null;
        }
        HoverEvent hoverEvent = style.getHoverEvent();
        if (hoverEvent == null || hoverEvent.getAction() != HoverEvent.Action.SHOW_ITEM) {
            return null;
        }
        return FlexEffect.fromFont(style.getFont());
    }

    public static boolean isIconStyle(Style style) {
        return getIconEffect(style) != null;
    }
}
