package com.flexurloot.client;

import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.FlexEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

/** One clock for the entrance art and its synchronized vanilla Minecraft sound cues. */
final class ShowcaseEntrance {
    static final float IMPACT = 0.46F;

    private final float seconds;
    private final @Nullable SoundInstance opener;
    private final SoundInstance impact;
    private final @Nullable SoundInstance resolve;
    private int nextCue;

    private ShowcaseEntrance(
            float seconds,
            @Nullable SoundInstance opener,
            SoundInstance impact,
            @Nullable SoundInstance resolve
    ) {
        this.seconds = seconds;
        this.opener = opener;
        this.impact = impact;
        this.resolve = resolve;
    }

    static ShowcaseEntrance start(FlexEffect effect, float pitchOffset) {
        ShowcaseEntrance entrance = switch (effect) {
            case EMERALD -> new ShowcaseEntrance(0.42F,
                    null,
                    accent(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F + pitchOffset, 0.35F),
                    accent(SoundEvents.AMETHYST_BLOCK_CHIME, 1.45F + pitchOffset, 0.42F));
            case GOLDEN -> new ShowcaseEntrance(0.68F,
                    null,
                    accent(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.20F + pitchOffset, 0.48F),
                    accent(SoundEvents.BEACON_POWER_SELECT, 1.35F + pitchOffset, 0.46F));
            case FLAME -> new ShowcaseEntrance(0.88F,
                    accent(SoundEvents.FIRECHARGE_USE, 0.90F + pitchOffset, 0.45F),
                    accent(SoundEvents.BLAZE_SHOOT, 1.05F + pitchOffset, 0.55F),
                    null);
            case ELECTRIC -> new ShowcaseEntrance(1.08F,
                    accent(SoundEvents.AMETHYST_BLOCK_CHIME, 1.60F + pitchOffset, 0.48F),
                    accent(SoundEvents.TRIDENT_THUNDER.value(), 1.35F + pitchOffset, 0.45F),
                    accent(SoundEvents.AMETHYST_BLOCK_CHIME, 1.75F + pitchOffset, 0.60F));
            case COSMIC -> new ShowcaseEntrance(1.46F,
                    accent(SoundEvents.END_PORTAL_SPAWN, 1.15F + pitchOffset, 0.40F),
                    accent(SoundEvents.BEACON_ACTIVATE, 1.20F + pitchOffset, 0.65F),
                    accent(SoundEvents.AMETHYST_BLOCK_CHIME, 1.35F + pitchOffset, 0.85F));
            default -> throw new IllegalArgumentException("No showcase for " + effect);
        };
        if (FlexUrLootClientConfig.isPlaySoundFeedback()) {
            if (entrance.opener != null) {
                Minecraft.getInstance().getSoundManager().play(entrance.opener);
            }
        } else {
            entrance.nextCue = 2;
        }
        return entrance;
    }

    private static SoundInstance accent(SoundEvent event, float pitch, float volume) {
        return SimpleSoundInstance.forUI(event, pitch, volume);
    }

    float advance(float elapsed) {
        float phase = elapsed / seconds;
        // Skip missed cues after a stalled frame or a hidden HUD instead of playing a burst.
        while (nextCue < 2) {
            float beat = nextCue == 0 ? IMPACT : 0.94F;
            if (phase < beat) {
                break;
            }
            if (phase - beat < 0.24F && FlexUrLootClientConfig.isPlaySoundFeedback()) {
                SoundInstance cue = nextCue == 0 ? impact : resolve;
                if (cue != null) {
                    Minecraft.getInstance().getSoundManager().play(cue);
                }
            }
            nextCue++;
        }
        return phase;
    }

    void stop() {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (opener != null) {
            sounds.stop(opener);
        }
        sounds.stop(impact);
        if (resolve != null) {
            sounds.stop(resolve);
        }
    }
}
