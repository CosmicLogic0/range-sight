package com.cosmiclogic.rangesight.client;

import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge 26.1 - 26.3: the HUD, drawn after the rest of the in-game HUD. */
final class HudHook {

    private HudHook() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(RenderGuiEvent.Post.class, event -> RangeClient.onHud(event.getGuiGraphics()));
    }
}
