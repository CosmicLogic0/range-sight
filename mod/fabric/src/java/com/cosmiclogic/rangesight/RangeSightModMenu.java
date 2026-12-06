package com.cosmiclogic.rangesight;

import com.cosmiclogic.rangesight.client.SettingsScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Mods list → Range Sight → Config opens the settings screen, when Mod Menu is installed (it is optional). */
public class RangeSightModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SettingsScreen::new;
    }
}
