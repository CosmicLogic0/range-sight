package com.cosmiclogic.rangesight.client;

import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.common.MinecraftForge;

/** Forge 1.20.1: draws the Range Sight HUD after the rest of the in-game HUD. */
final class HudHook {

    private HudHook() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> RangeClient.onHud(e.getGuiGraphics()));
    }
}
