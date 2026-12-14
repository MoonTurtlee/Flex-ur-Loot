package com.flexurloot.client;

import com.flexurloot.network.FlexStoragePayload;
import com.flexurloot.network.RequestStoragePayload;
import com.mojang.datafixers.util.Either;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side LRU cache and hover tooltip integration for shared storage items in chat.
 * Lazily fetches a container's snapshot from the server on first hover and embeds the
 * visual inventory grid directly inside Minecraft's native item hover tooltip.
 */
public final class ChatStoragePreviews {
    private static final int MAX_CLIENT_SNAPSHOTS = 64;
    private static final int MAX_REQUESTED_IDS = 128;

    private static final Map<UUID, FlexStoragePayload> CACHE = new LinkedHashMap<>(MAX_CLIENT_SNAPSHOTS, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, FlexStoragePayload> eldest) {
            return size() > MAX_CLIENT_SNAPSHOTS;
        }
    };

    private static final Map<UUID, Boolean> REQUESTED = new LinkedHashMap<>(MAX_REQUESTED_IDS, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Boolean> eldest) {
            return size() > MAX_REQUESTED_IDS;
        }
    };

    private ChatStoragePreviews() {
    }

    public static void clear() {
        CACHE.clear();
        REQUESTED.clear();
    }

    public static void receive(FlexStoragePayload snapshot) {
        if (snapshot == null) {
            return;
        }
        CACHE.put(snapshot.id(), snapshot);
    }

    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        UUID id = FlexStoragePayload.getStorageId(event.getItemStack());
        if (id == null) {
            return;
        }

        FlexStoragePayload snapshot = getOrRequest(id);
        if (snapshot == null || snapshot.items().isEmpty()) {
            return;
        }

        List<Either<FormattedText, TooltipComponent>> elements = event.getTooltipElements();
        stripRedundantContainerLines(elements);
        elements.add(Either.right(new StorageTooltipComponent(snapshot, event.getScreenHeight())));
    }

    private static @Nullable FlexStoragePayload getOrRequest(UUID id) {
        FlexStoragePayload cached = CACHE.get(id);
        if (cached != null) {
            return cached;
        }

        if (REQUESTED.putIfAbsent(id, Boolean.TRUE) == null) {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            if (connection != null && connection.hasChannel(RequestStoragePayload.TYPE)) {
                PacketDistributor.sendToServer(new RequestStoragePayload(id));
            }
        }
        return null;
    }

    private static void stripRedundantContainerLines(List<Either<FormattedText, TooltipComponent>> elements) {
        Iterator<Either<FormattedText, TooltipComponent>> it = elements.iterator();
        int index = 0;
        while (it.hasNext()) {
            Either<FormattedText, TooltipComponent> element = it.next();
            int currentIdx = index++;
            if (currentIdx == 0) {
                continue;
            }
            // Remove existing visual container tooltips (e.g. vanilla Bundle or Sophisticated placeholder)
            // so we never render two grids at once.
            if (element.right().isPresent()) {
                it.remove();
                continue;
            }
            FormattedText text = element.left().orElse(null);
            if (isRedundantStorageLine(text)) {
                it.remove();
            }
        }
    }

    private static boolean isRedundantStorageLine(@Nullable FormattedText text) {
        if (!(text instanceof Component component)) {
            return false;
        }
        if (component.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            if ("container.shulkerBox.itemCount".equals(key)
                    || "container.shulkerBox.more".equals(key)
                    || "item.sophisticatedcore.storage.tooltip.press_for_contents".equals(key)
                    || "item.sophisticatedcore.storage.tooltip.empty".equals(key)) {
                return true;
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (isRedundantStorageLine(sibling)) {
                return true;
            }
        }
        return false;
    }
}
