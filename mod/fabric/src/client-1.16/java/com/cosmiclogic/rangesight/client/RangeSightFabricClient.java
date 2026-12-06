package com.cosmiclogic.rangesight.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric 1.16.5 / 1.18.2 glue: keys, ticks, the HUD and the world render hook (end of the frame, like Forge's last event). */
public class RangeSightFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        RangeClient.init(FabricLoader.getInstance().getConfigDir());
        RangeClient.keys().forEach(KeyBindingHelper::registerKeyBinding);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> RangeClient.onClientTick());
        HudRenderCallback.EVENT.register((pose, delta) -> RangeClient.onHud(pose));
        WorldRenderEvents.LAST.register(ctx -> RangeClient.onRender(ctx.matrixStack(), ctx.camera().getPosition()));
    }
}
