package com.cosmiclogic.rangesight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric 1.21.1 glue: keys, ticks, the HUD and the world render hook (after translucent blocks, like Forge). */
public class RangeSightFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        RangeClient.init(FabricLoader.getInstance().getConfigDir());
        RangeClient.keys().forEach(KeyBindingHelper::registerKeyBinding);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> RangeClient.onClientTick());
        HudRenderCallback.EVENT.register((graphics, delta) -> RangeClient.onHud(graphics));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> {
            // 1.21 hands over the camera rotation as a matrix, not a PoseStack (same as Forge 1.21.1).
            PoseStack pose = new PoseStack();
            pose.mulPose(ctx.positionMatrix());
            RangeClient.onRender(pose, ctx.camera().getPosition());
        });
    }
}
