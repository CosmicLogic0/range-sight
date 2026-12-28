package com.cosmiclogic.rangesight.client;

import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.loading.FMLPaths;

/** Forge 26.x glue: keys and ticks. Drawing is hooked by {@code mixin.LevelRendererMixin} (Forge 26 has no world render event). */
public final class RangeSightForgeClient {

    private RangeSightForgeClient() {
    }

    public static void init(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext context) {
        RangeClient.init(FMLPaths.CONFIGDIR.get());
        // "Config" button in the mod list opens the Range Sight settings screen.
        context.registerExtensionPoint(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new SettingsScreen(parent)));
        RegisterKeyMappingsEvent.BUS.addListener(event -> RangeClient.keys().forEach(event::register));
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> RangeClient.onClientTick());
        // The HUD (1.2.0): one more layer on top of the in-game HUD.
        net.minecraftforge.client.event.AddGuiOverlayLayersEvent.BUS.addListener(event -> event.getLayeredDraw().add(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(com.cosmiclogic.rangesight.RangeSight.MOD_ID, "hud"),
                (graphics, delta) -> RangeClient.onHud(graphics)));
    }
}
