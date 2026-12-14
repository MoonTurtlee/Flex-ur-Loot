package com.flexurloot.flex;

import com.flexurloot.FlexUrLoot;
import com.flexurloot.network.FlexStoragePayload;
import com.mojang.serialization.DynamicOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import org.jetbrains.annotations.Nullable;

public final class FlexUrLootFormatter {
    public static final char ICON_CHAR = '\uE000';
    public static final String ICON_PLACEHOLDER = String.valueOf(ICON_CHAR);

    /**
     * Minecraft 1.21.1's {@link ItemStack#CODEC} strictly enforces count in [1, 99].
     * Overstacked container slots (e.g. Sophisticated Storage/Backpacks stack upgrades) must be
     * clamped before embedding inside {@link HoverEvent.Action#SHOW_ITEM} or packet encoding throws
     * EncoderException and disconnects every receiving player.
     */
    public static final int MAX_CODEC_STACK_COUNT = 99;
    private static final int MAX_CONTAINER_DEPTH = 3;

    private FlexUrLootFormatter() {
    }

    public static MutableComponent formatItemStack(ItemStack stack) {
        return formatItemStack(stack, FlexEffect.NONE, null, null);
    }

    public static MutableComponent formatItemStack(ItemStack stack, FlexEffect requestedEffect) {
        return formatItemStack(stack, requestedEffect, null, null);
    }

    public static MutableComponent formatItemStack(ItemStack stack, FlexEffect requestedEffect, @Nullable String senderName) {
        return formatItemStack(stack, requestedEffect, senderName, null);
    }

    public static MutableComponent formatItemStack(
            ItemStack stack,
            FlexEffect requestedEffect,
            @Nullable String senderName,
            @Nullable HolderLookup.Provider registries
    ) {
        return formatItemStack(stack, requestedEffect, senderName, registries, null);
    }

    public static MutableComponent formatItemStack(
            ItemStack stack,
            FlexEffect requestedEffect,
            @Nullable String senderName,
            @Nullable HolderLookup.Provider registries,
            @Nullable UUID storageId
    ) {
        FlexEffect resolved = (requestedEffect == null ? FlexEffect.NONE : requestedEffect).resolveFor(stack);
        ItemStack safeHover = sanitizeForChatHover(stack, registries);
        if (storageId != null) {
            FlexStoragePayload.attachStorageId(safeHover, storageId);
        }
        return Component.literal(ICON_PLACEHOLDER).withStyle(style -> {
            Style styled = style
                    .withFont(resolved.fontId())
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(safeHover)));
            if (senderName != null && !senderName.isBlank()) {
                styled = styled.withInsertion(senderName);
            }
            return styled;
        });
    }

    public static MutableComponent formatItemStackWithName(ItemStack stack, FlexEffect requestedEffect, @Nullable String senderName) {
        return formatItemStackWithName(stack, requestedEffect, senderName, null, null);
    }

    public static MutableComponent formatItemStackWithName(
            ItemStack stack,
            FlexEffect requestedEffect,
            @Nullable String senderName,
            @Nullable HolderLookup.Provider registries
    ) {
        return formatItemStackWithName(stack, requestedEffect, senderName, registries, null);
    }

    public static MutableComponent formatItemStackWithName(
            ItemStack stack,
            FlexEffect requestedEffect,
            @Nullable String senderName,
            @Nullable HolderLookup.Provider registries,
            @Nullable UUID storageId
    ) {
        FlexEffect resolved = (requestedEffect == null ? FlexEffect.NONE : requestedEffect).resolveFor(stack);
        ItemStack safeHover = sanitizeForChatHover(stack, registries);
        if (storageId != null) {
            FlexStoragePayload.attachStorageId(safeHover, storageId);
        }
        HoverEvent hoverEvent = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(safeHover));

        MutableComponent icon = Component.literal(ICON_PLACEHOLDER).withStyle(style -> {
            Style styled = style
                    .withFont(resolved.fontId())
                    .withHoverEvent(hoverEvent);
            if (senderName != null && !senderName.isBlank()) {
                styled = styled.withInsertion(senderName);
            }
            return styled;
        });

        MutableComponent name = stack.getHoverName().copy()
                .withStyle(stack.getRarity().getStyleModifier());
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            name.withStyle(ChatFormatting.ITALIC);
        }
        if (stack.getCount() > 1) {
            name.append(Component.literal(" x" + stack.getCount()).withStyle(ChatFormatting.GRAY));
        }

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
        return formatItemReference(stack, null);
    }

    public static MutableComponent formatItemReference(ItemStack stack, @Nullable HolderLookup.Provider registries) {
        ItemStack safeHover = sanitizeForChatHover(stack, registries);
        HoverEvent hoverEvent = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(safeHover));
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
        return formatItemReferenceWithName(stack, null);
    }

    public static MutableComponent formatItemReferenceWithName(ItemStack stack, @Nullable HolderLookup.Provider registries) {
        ItemStack safeHover = sanitizeForChatHover(stack, registries);
        HoverEvent hoverEvent = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(safeHover));

        MutableComponent icon = Component.literal(ICON_PLACEHOLDER).withStyle(style -> style
                .withFont(FlexEffect.NONE.fontId())
                .withHoverEvent(hoverEvent)
        );

        MutableComponent name = stack.getHoverName().copy()
                .withStyle(stack.getRarity().getStyleModifier());
        if (stack.getCount() > 1) {
            name.append(Component.literal(" x" + stack.getCount()).withStyle(ChatFormatting.GRAY));
        }
        name.withStyle(style -> style.withHoverEvent(hoverEvent));

        return Component.empty().append(icon).append(Component.literal(" ")).append(name);
    }

    public static MutableComponent formatItemStacks(List<ItemStack> stacks, FlexEffect requestedEffect) {
        return formatItemStacks(stacks, requestedEffect, null, null);
    }

    public static MutableComponent formatItemStacks(List<ItemStack> stacks, FlexEffect requestedEffect, @Nullable String senderName) {
        return formatItemStacks(stacks, requestedEffect, senderName, null);
    }

    public static MutableComponent formatItemStacks(
            List<ItemStack> stacks,
            FlexEffect requestedEffect,
            @Nullable String senderName,
            @Nullable HolderLookup.Provider registries
    ) {
        if (stacks.size() == 1) {
            ItemStack single = stacks.getFirst();
            return single.isEmpty() ? Component.empty() : formatItemStackWithName(single, requestedEffect, senderName, registries);
        }

        MutableComponent combined = Component.empty();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                combined.append(formatItemStack(stack, requestedEffect, senderName, registries));
            }
        }
        return combined;
    }

    /**
     * Returns a copy of {@code stack} guaranteed to be encodable by {@link ItemStack#CODEC}
     * inside chat {@link HoverEvent.Action#SHOW_ITEM} packets:
     * <ul>
     *   <li>Clamps stack counts (and nested container/bundle stack counts) to {@code [1, 99]}.</li>
     *   <li>Strips non-persistent or unencodable modded {@link DataComponentType}s if needed.</li>
     * </ul>
     */
    public static ItemStack sanitizeForChatHover(ItemStack stack, @Nullable HolderLookup.Provider registries) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack sanitized = sanitizeRecursive(stack, 0);
        if (registries == null) {
            return sanitized;
        }

        DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        if (ItemStack.CODEC.encodeStart(ops, sanitized).isSuccess()) {
            return sanitized;
        }

        // Remove only the specific patched component(s) that fail persistent Codec encoding.
        ItemStack pruned = sanitized.copy();
        DataComponentPatch patch = pruned.getComponentsPatch();
        List<DataComponentType<?>> toRemove = new ArrayList<>();
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : patch.entrySet()) {
            DataComponentType<?> type = entry.getKey();
            if (type.codec() == null) {
                toRemove.add(type);
                continue;
            }
            if (entry.getValue().isPresent()) {
                ItemStack probe = new ItemStack(pruned.getItemHolder(), 1);
                copySingleComponent(probe, type, entry.getValue().get());
                if (ItemStack.CODEC.encodeStart(ops, probe).isError()) {
                    toRemove.add(type);
                }
            }
        }
        for (DataComponentType<?> bad : toRemove) {
            pruned.remove(bad);
        }
        if (ItemStack.CODEC.encodeStart(ops, pruned).isSuccess()) {
            return pruned;
        }

        // Last-resort bare item fallback (guaranteed encodable).
        int clampedCount = Math.max(1, Math.min(stack.getCount(), MAX_CODEC_STACK_COUNT));
        ItemStack bare = new ItemStack(stack.getItemHolder(), clampedCount);
        Component customName = stack.get(DataComponents.CUSTOM_NAME);
        if (customName != null) {
            bare.set(DataComponents.CUSTOM_NAME, customName);
            if (ItemStack.CODEC.encodeStart(ops, bare).isError()) {
                bare.remove(DataComponents.CUSTOM_NAME);
            }
        }
        FlexUrLoot.LOGGER.warn("Stripped unencodable components from flexed item {} to prevent chat disconnect.", stack.getItem());
        return bare;
    }

    /**
     * Verifies that a chat {@link Component} can be encoded cleanly by {@link ComponentSerialization#CODEC}
     * before broadcasting it over {@code disguised_chat} or {@code player_chat}.
     */
    public static boolean canEncodeChatComponent(Component component, @Nullable HolderLookup.Provider registries) {
        if (component == null || registries == null) {
            return true;
        }
        DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        var result = ComponentSerialization.CODEC.encodeStart(ops, component);
        if (result.isError()) {
            FlexUrLoot.LOGGER.warn("Blocked unencodable chat component to prevent disconnect: {}",
                    result.error().map(Object::toString).orElse("unknown"));
            return false;
        }
        return true;
    }

    private static ItemStack sanitizeRecursive(ItemStack source, int depth) {
        ItemStack copy = source.copy();
        int clampedCount = Math.max(1, Math.min(copy.getCount(), MAX_CODEC_STACK_COUNT));
        if (copy.getCount() != clampedCount) {
            copy.setCount(clampedCount);
        }

        // Strip transient components with no persistent Codec (cannot be encoded by DataComponentPatch.CODEC).
        DataComponentPatch patch = copy.getComponentsPatch();
        if (!patch.isEmpty()) {
            List<DataComponentType<?>> transientTypes = null;
            for (Map.Entry<DataComponentType<?>, Optional<?>> entry : patch.entrySet()) {
                if (entry.getKey().codec() == null) {
                    if (transientTypes == null) {
                        transientTypes = new ArrayList<>(2);
                    }
                    transientTypes.add(entry.getKey());
                }
            }
            if (transientTypes != null) {
                for (DataComponentType<?> type : transientTypes) {
                    copy.remove(type);
                }
            }
        }

        if (depth >= MAX_CONTAINER_DEPTH) {
            copy.remove(DataComponents.CONTAINER);
            copy.remove(DataComponents.BUNDLE_CONTENTS);
            return copy;
        }

        ItemContainerContents container = copy.get(DataComponents.CONTAINER);
        if (container != null) {
            List<ItemStack> items = new ArrayList<>();
            boolean modified = false;
            for (ItemStack inner : container.stream().toList()) {
                if (inner.isEmpty()) {
                    items.add(ItemStack.EMPTY);
                } else {
                    ItemStack cleanInner = sanitizeRecursive(inner, depth + 1);
                    if (cleanInner.getCount() != inner.getCount() || !ItemStack.isSameItemSameComponents(cleanInner, inner)) {
                        modified = true;
                    }
                    items.add(cleanInner);
                }
            }
            if (modified) {
                copy.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
            }
        }

        BundleContents bundle = copy.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) {
            List<ItemStack> items = new ArrayList<>();
            boolean modified = false;
            for (ItemStack inner : bundle.items()) {
                if (!inner.isEmpty()) {
                    ItemStack cleanInner = sanitizeRecursive(inner, depth + 1);
                    if (cleanInner.getCount() != inner.getCount() || !ItemStack.isSameItemSameComponents(cleanInner, inner)) {
                        modified = true;
                    }
                    items.add(cleanInner);
                }
            }
            if (modified) {
                copy.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
            }
        }

        return copy;
    }

    @SuppressWarnings("unchecked")
    private static <T> void copySingleComponent(ItemStack target, DataComponentType<T> type, Object value) {
        target.set(type, (T) value);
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
