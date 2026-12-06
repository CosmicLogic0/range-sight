package com.cosmiclogic.rangesight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Fabric 1.21.11 glue: keys, ticks and the HUD. Drawing is hooked by mixin.LevelRendererMixin (same as Forge 1.21.11). */
public class RangeSightFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        RangeClient.init(FabricLoader.getInstance().getConfigDir());
        RangeClient.keys().forEach(KeyBindingHelper::registerKeyBinding);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> RangeClient.onClientTick());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(com.cosmiclogic.rangesight.RangeSight.MOD_ID, "hud"),
                (graphics, delta) -> RangeClient.onHud(graphics));
    }

    /** Called at the end of LevelRenderer.renderLevel: the camera rotation is applied by hand there. */
    public static void afterLevel() {
        Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(cam.xRot()));
        pose.mulPose(Axis.YP.rotationDegrees(cam.yRot() + 180f));
        RangeClient.onRender(pose, cam.position());
    }
}
