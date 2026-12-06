package com.cosmiclogic.rangesight;

import net.fabricmc.api.ModInitializer;

/** Fabric main entry point (client and dedicated server). On a server Range Sight just loads and does nothing. */
public class RangeSightFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        RangeSight.init("Fabric");
    }
}
