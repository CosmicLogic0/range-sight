package com.cosmiclogic.rangesight.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/** Fabric 26.x glue: keys, ticks and the HUD. Drawing is hooked by mixin.LevelRendererMixin (same mixin as Forge 26). */
public class RangeSightFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        RangeClient.init(FabricLoader.getInstance().getConfigDir());
        RangeClient.keys().forEach(KeyMappingHelper::registerKeyMapping);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> RangeClient.onClientTick());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(com.cosmiclogic.rangesight.RangeSight.MOD_ID, "hud"),
                (graphics, delta) -> RangeClient.onHud(graphics));
    }
}
