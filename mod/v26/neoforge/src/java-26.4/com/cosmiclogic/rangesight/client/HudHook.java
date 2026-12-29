package com.cosmiclogic.rangesight.client;

import net.neoforged.neoforge.client.event.RenderHudEvent;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge 26.4+: the HUD event has a new name. */
final class HudHook {

    private HudHook() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(RenderHudEvent.Post.class, event -> RangeClient.onHud(event.getGuiGraphics()));
    }
}
