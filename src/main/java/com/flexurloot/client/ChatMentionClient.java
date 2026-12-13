package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.network.MentionAlertPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public final class ChatMentionClient {
    private ChatMentionClient() {
    }

    public static void handleAlert(MentionAlertPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        if (FlexUrLootClientConfig.isChatMentionSound()) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.25F, 0.45F));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.55F, 0.35F));
        }
        if (FlexUrLootClientConfig.isChatShowMentionBanner()) {
            MentionAlertOverlay.trigger(payload);
        }
    }
}
