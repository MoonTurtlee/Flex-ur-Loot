package com.flexurloot.client;

import com.flexurloot.FlexUrLoot;
import com.flexurloot.config.FlexUrLootClientConfig;
import com.flexurloot.flex.FlexEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** One clock for the art, the original UI score and the Minecraft sound accents. */
final class ShowcaseEntrance {
    // The five recordings have their first downbeat at 46% of the entrance.
    static final float IMPACT = 0.46F;

    private final float seconds;
    private final SoundInstance score;
    private final SoundInstance impact;
    private final SoundInstance resolve;
    private SoundInstance portal;
    private int nextCue;

    private ShowcaseEntrance(FlexEffect effect, float seconds, SoundInstance impact, SoundInstance resolve) {
        this.seconds = seconds;
        this.impact = impact;
        this.resolve = resolve;
        // Local UI resources only. Keep pitch fixed so the score stays in sync.
        score = new SimpleSoundInstance(FlexUrLoot.id("showcase." + effect.id()), SoundSource.MASTER,
                0.48F, 1.0F, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true);
    }

    static ShowcaseEntrance start(FlexEffect effect, float pitchOffset) {
        ShowcaseEntrance entrance = switch (effect) {
            case EMERALD -> new ShowcaseEntrance(effect, 0.42F,
                    accent(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F + pitchOffset, 0.27F),
                    accent(SoundEvents.AMETHYST_BLOCK_CHIME, 1.45F + pitchOffset, 0.32F));
            case GOLDEN -> new ShowcaseEntrance(effect, 0.68F,
                    accent(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.20F + pitchOffset, 0.38F),
                    accent(SoundEvents.BEACON_POWER_SELECT, 1.35F + pitchOffset, 0.34F));
            case FLAME -> new ShowcaseEntrance(effect, 0.88F,
                    accent(SoundEvents.BLAZE_SHOOT, 1.05F + pitchOffset, 0.40F),
                    accent(SoundEvents.FIRECHARGE_USE, 0.90F + pitchOffset, 0.32F));
            case ELECTRIC -> new ShowcaseEntrance(effect, 1.08F,
                    accent(SoundEvents.TRIDENT_THUNDER.value(), 1.35F + pitchOffset, 0.34F),
                    accent(SoundEvents.AMETHYST_BLOCK_CHIME, 1.60F + pitchOffset, 0.43F));
            case COSMIC -> new ShowcaseEntrance(effect, 1.46F,
                    accent(SoundEvents.BEACON_ACTIVATE, 1.20F + pitchOffset, 0.45F),
                    accent(SoundEvents.AMETHYST_BLOCK_CHIME, 1.35F + pitchOffset, 0.53F));
            default -> throw new IllegalArgumentException("No showcase for " + effect);
        };
        if (FlexUrLootClientConfig.isPlaySoundFeedback()) {
            Minecraft.getInstance().getSoundManager().play(entrance.score);
            if (effect == FlexEffect.COSMIC) {
                entrance.portal = accent(SoundEvents.END_PORTAL_SPAWN, 1.15F + pitchOffset, 0.26F);
                Minecraft.getInstance().getSoundManager().play(entrance.portal);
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
                Minecraft.getInstance().getSoundManager().play(nextCue == 0 ? impact : resolve);
            }
            nextCue++;
        }
        return phase;
    }

    void stop() {
        var sounds = Minecraft.getInstance().getSoundManager();
        sounds.stop(score);
        sounds.stop(impact);
        sounds.stop(resolve);
        if (portal != null) {
            sounds.stop(portal);
        }
    }
}
