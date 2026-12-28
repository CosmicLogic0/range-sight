package com.cosmiclogic.rangesight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** The click when a range is switched (only when sounds are on in the settings). 26.4+ copy: Minecraft takes the registered sound itself here. */
final class Sounds {

    /** Clicks played (automatic test). */
    static int played;

    private Sounds() {
    }

    static void click(Minecraft mc, boolean on, int volume) {
        if (volume <= 0) {
            return;
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, on ? 1.2f : 0.8f, volume / 100f * 0.25f));
        played++;
    }
}
