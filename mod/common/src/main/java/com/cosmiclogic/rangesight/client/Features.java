package com.cosmiclogic.rangesight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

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
        return c.picked(c.picks().press(all, dimension(), eye.x, eye.y, eye.z, look.x, look.y, look.z, c.pickDistance, hide));
    }

    /**
     * Every tick (1.10.0): a beacon, conduit, sculk or spawner block in either hand shows its range where the player
     * would place it. True if the world has to be scanned again right away.
     */
    static boolean preview(final Minecraft mc, RangeConfig c, net.minecraft.world.phys.Vec3 eye, net.minecraft.world.phys.Vec3 look) {
        PlacePreview.World world = new PlacePreview.World() {
            @Override
            public String block(int x, int y, int z) {
                return mc.level.getBlockState(new BlockPos(x, y, z)).getBlock().getDescriptionId();
            }

            @Override
            public int built(String block, int x, int y, int z) {
                BlockPos at = new BlockPos(x, y, z);
                return block.equals("beacon") ? RangeScanner.beaconLevels(mc.level, at)
                        : block.equals("conduit") ? RangeScanner.conduitFrames(mc.level, at) : 0;
            }

            @Override
            public double top() {
                return RangeScanner.top(mc.level);
            }

            @Override
            public String dimension() {
                return Features.dimension();
            }
        };
        c.slice().player(mc.player.getY());
        c.slimes().tick(mc.getSingleplayerServer() == null ? null : (Long) mc.getSingleplayerServer().overworld().getSeed(),
                mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD, mc.player.getX(), mc.player.getY(), mc.player.getZ(),
<<<<<<< HEAD
                com.cosmiclogic.rangesight.RangeMath.compare(RangeScanner.MC_VERSION, new int[]{1, 18, 0}) >= 0 ? -64 : 0);
        c.portals().tick(c, PORTALS, portalDimension(mc), mc.player.getX(), mc.player.getY(), mc.player.getZ(), false);
=======
                com.cosmiclogic.rangesight.RangeMath.compare(RangeClient.mcVersion(), new int[]{1, 18, 0}) >= 0 ? -64 : 0);
>>>>>>> update/1.12.0
        boolean rescan = c.preview().dropBuilt(world);
        if (c.previewEnabled) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack held = mc.player.getItemInHand(hand);
                String block = held.getItem() instanceof BlockItem ? ((BlockItem) held.getItem()).getBlock().getDescriptionId() : null;
                if (PlacePreview.type(block) == null) {
                    continue;
                }
                BlockHitResult hit = mc.level.clip(new ClipContext(eye, eye.add(look.normalize().scale(c.previewDistance)),
                        ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
                if (hit.getType() == HitResult.Type.MISS) {
                    break;
                }
                // The game's own rule: next to the block, or in its place if it's grass or snow.
                BlockPos at = new BlockPlaceContext(mc.player, hand, held, hit).getClickedPos();
                return c.preview().look(c, block, at.getX(), at.getY(), at.getZ(), world) | rescan;
            }
        }
        return c.preview().lookAway() | rescan;
    }

    /** What was found, plus the blocks that aren't placed yet; big round ranges cut at one height if the slice is on, slime chunks and portals. */
    static List<RangeShape> drawn(List<RangeShape> found, RangeConfig c) {
        return c == null ? found : c.portals().with(c.slimes().with(c.slice().cut(c.preview().isEmpty() ? found : c.preview().with(found, dimension()), c), c), c);
    }

    /** The nether portal blocks around the player (1.13.0). */
    static final Portals.World PORTALS = new Portals.World() {
        @Override
        public boolean loaded(int x, int z) {
            return Minecraft.getInstance().level.getChunkSource().getChunk(x >> 4, z >> 4, false) != null;
        }

        @Override
        public boolean portal(int x, int y, int z) {
            return Minecraft.getInstance().level.getBlockState(new BlockPos(x, y, z)).getBlock() == net.minecraft.world.level.block.Blocks.NETHER_PORTAL;
        }
    };

    private static int portalDimension(Minecraft mc) {
        return mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? Portals.OVERWORLD
                : mc.level.dimension() == net.minecraft.world.level.Level.NETHER ? Portals.NETHER : Portals.OTHER;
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
