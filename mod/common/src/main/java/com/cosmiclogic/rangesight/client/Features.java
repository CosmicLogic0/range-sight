package com.cosmiclogic.rangesight.client;

import net.minecraft.client.Minecraft;

import java.util.List;

/**
 * The parts of the client that every Minecraft version shares (1.2.0 settings): keeping the nearest outlines,
 * the HUD numbers, particle outlines and the switch sound. Version differences live in {@link Particles},
 * {@link Sounds} and {@link HudDraw}.
 */
final class Features {

    private static volatile RangeStats stats = RangeStats.EMPTY;
    /** Outlines found by the last scan, before the limit (automatic test). */
    static int lastTotal;
    private static int particleWait;

    private Features() {
    }

    /** Keeps the nearest outlines (per range and in total) and works out the HUD numbers from all of them. */
    static List<RangeShape> afterScan(List<RangeShape> all, RangeConfig c, double px, double py, double pz) {
        List<RangeShape> wanted = c.picks().filter(all, c, dimension(), px, py, pz);
        stats = RangeStats.of(wanted, px, py, pz);
        lastTotal = wanted.size();
        return RangeStats.limit(wanted, c);
    }

    private static String dimension() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? "" : MobSpot.name(mc.level.dimension());
    }

    /** The key for one block's range (1.9.0): looks along this line for a block and picks it. */
    static BlockPicks.Result pick(Minecraft mc, RangeConfig c, boolean hide, net.minecraft.world.phys.Vec3 eye, net.minecraft.world.phys.Vec3 look) {
        List<RangeShape> all;
        c.findEverything = true;
        try {
            all = RangeScanner.scan(mc, c);
        } finally {
            c.findEverything = false;
        }
        BlockPicks.Result r = c.picks().press(all, dimension(), eye.x, eye.y, eye.z, look.x, look.y, look.z, c.pickDistance, hide);
        c.save();
        return r;
    }

    /** What to say after a pick. */
    static String pickText(BlockPicks.Result r) {
        return HudDraw.translate(r.message(HudDraw::translate));
    }

    /** Tells the config which world or server this is, once per visit, so it can bring back the ranges that were on there. */
    static void world(Minecraft mc, RangeConfig c) {
        if (c.world() == null) {
            c.enterWorld(worldKey(mc));
        }
    }

    /** "world/<save folder>", "server/<address>" or "lan/<address>" (a LAN world's port changes every time). */
    private static String worldKey(Minecraft mc) {
        if (mc.getSingleplayerServer() != null) {
            java.nio.file.Path folder = mc.getSingleplayerServer()
                    .getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
            return "world/" + folder.getFileName();
        }
        net.minecraft.client.multiplayer.ServerData server = mc.getCurrentServer();
        if (server == null || server.ip == null) {
            return "server/other"; // Realms
        }
        String address = server.ip.trim().toLowerCase(java.util.Locale.ROOT);
        return server.isLan() ? "lan/" + address.replaceAll(":\\d+$", "") : "server/" + address;
    }

    static RangeStats stats() {
        return stats;
    }

    static void clearStats() {
        stats = RangeStats.EMPTY;
    }

    /** True when outlines are drawn as lines (look = lines or both). */
    static boolean lines(RangeConfig c) {
        return !"particles".equals(c.style);
    }

    /** Every tick: when the look uses particles, draws a new set whenever the last one fades. */
    static void tickParticles(final Minecraft mc, final RangeConfig c, List<RangeShape> shapes, double playerY) {
        if ("lines".equals(c.style) || shapes.isEmpty()) {
            particleWait = 0;
            return;
        }
        if (particleWait > 0) {
            particleWait--;
            return;
        }
        particleWait = c.particleLifetime - 1;
        ParticlePoints.make(shapes, c, playerY, (x, y, z, argb) ->
                Particles.spawn(mc, c.particleType, x, y, z, argb, c.particleSize, c.particleLifetime));
    }

    /** A range was switched on or off by a key. */
    static void switched(Minecraft mc, RangeConfig c, boolean on) {
        if (c.sounds) {
            Sounds.click(mc, on, c.soundVolume);
        }
    }
}
