package com.cosmiclogic.rangesight.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric 1.19.2 / 1.20.1 glue: keys, ticks, the HUD and the world render hook (after translucent blocks, like Forge). */
public class RangeSightFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        RangeClient.init(FabricLoader.getInstance().getConfigDir());
        RangeClient.keys().forEach(KeyBindingHelper::registerKeyBinding);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> RangeClient.onClientTick());
        HudRenderCallback.EVENT.register((graphics, delta) -> RangeClient.onHud(graphics));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> RangeClient.onRender(ctx.matrixStack(), ctx.camera().getPosition()));
    }
}
