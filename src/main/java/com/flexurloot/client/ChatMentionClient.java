package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.ChatMentionService;
import com.flexurloot.network.MentionAlertPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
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
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.35F, 0.65F));
        }
        if (FlexUrLootClientConfig.isChatMentionActionbar()) {
            Component notice = Component.translatable("chat.flexurloot.mention.alert", payload.senderName())
                    .withStyle(style -> style.withColor(ChatMentionService.MENTION_COLOR_RGB));
            minecraft.gui.setOverlayMessage(notice, false);
        }
    }
}
