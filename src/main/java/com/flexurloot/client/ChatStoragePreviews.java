package com.flexurloot.client;

import com.flexurloot.network.FlexStoragePayload;
import com.flexurloot.network.RequestStoragePayload;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Style;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class ChatStoragePreviews {
    private static final int MAX_CLIENT_SNAPSHOTS = 64;
    private static final Map<UUID, FlexStoragePayload> CACHE = new LinkedHashMap<>(MAX_CLIENT_SNAPSHOTS, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, FlexStoragePayload> eldest) {
            return size() > MAX_CLIENT_SNAPSHOTS;
        }
    };

    private static @Nullable UUID pendingOpenId;

    private ChatStoragePreviews() {
    }

    public static void clear() {
        CACHE.clear();
        pendingOpenId = null;
    }

    public static void receive(FlexStoragePayload snapshot) {
        if (snapshot == null) {
            return;
        }
        CACHE.put(snapshot.id(), snapshot);
        if (snapshot.id().equals(pendingOpenId)) {
            pendingOpenId = null;
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.setScreen(new SharedStorageScreen(snapshot, minecraft.screen));
        }
    }

    public static boolean handleClick(double mouseX, double mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        Style style = minecraft.gui.getChat().getClickedComponentStyleAt(mouseX, mouseY);
        UUID id = FlexStoragePayload.getLinkId(style);
        if (id == null) {
            return false;
        }

        FlexStoragePayload cached = CACHE.get(id);
        if (cached != null) {
            FlexSelectionTray.playClick(1.15F);
            minecraft.setScreen(new SharedStorageScreen(cached, minecraft.screen));
            return true;
        }

        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null || !connection.hasChannel(RequestStoragePayload.TYPE)) {
            return false;
        }

        pendingOpenId = id;
        FlexSelectionTray.playClick(1.15F);
        PacketDistributor.sendToServer(new RequestStoragePayload(id));
        return true;
    }
}
