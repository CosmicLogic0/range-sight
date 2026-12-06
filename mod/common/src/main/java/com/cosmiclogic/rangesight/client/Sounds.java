package com.cosmiclogic.rangesight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** The click when a range is switched (only when sounds are on in the settings). 1.16.5 to 1.19.2 have their own copy. */
final class Sounds {

    /** Clicks played (automatic test). */
    static int played;

    private Sounds() {
    }

    static void click(Minecraft mc, boolean on, int volume) {
        if (volume <= 0) {
            return;
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), on ? 1.2f : 0.8f, volume / 100f * 0.25f));
        played++;
    }
}
