package com.cosmiclogic.rangesight.paper;

import com.cosmiclogic.logiclib.paper.LogicVersion;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.lang.reflect.Method;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;

/**
 * Console-only check used by the automatic tests: "range selftest".
 * Builds a beacon pyramid, a conduit frame, a spawner and sculk blocks high in the sky,
 * scans them like /range does, compares with the expected vanilla ranges, then removes them.
 */
final class SelfTest {

    private SelfTest() {
    }

    /**
     * Waits until every chunk the test touches is loaded (asking Paper to load them in the background
     * when it can), so the test never makes the server wait on chunk generation. Gives up after 2 minutes.
     */
    static void start(Plugin plugin, RangeDrawer drawer, World world, Logger log) {
        Location spawn = world.getSpawnLocation();
        int scx = spawn.getBlockX() >> 4;
        int scz = spawn.getBlockZ() >> 4;
        // Keep the test's chunks loaded with a plugin ticket (1.14+). Since 1.21.9 there are no spawn chunks, so
        // without a ticket Paper unloads them again right away and the test would wait for nothing.
        for (int cx = scx - 2; cx <= scx + 2; cx++) {
            for (int cz = scz - 2; cz <= scz + 2; cz++) {
                holdChunk(world, cx, cz, plugin, true);
            }
        }
        new BukkitRunnable() {
            int seconds;

            @Override
            public void run() {
                boolean ready = true;
                for (int cx = scx - 2; cx <= scx + 2 && ready; cx++) {
                    for (int cz = scz - 2; cz <= scz + 2 && ready; cz++) {
                        ready = world.isChunkLoaded(cx, cz);
                    }
                }
                if (ready || seconds >= 120) {
                    cancel();
                    if (!ready) {
                        log.warning("Self-test: chunks near spawn still not loaded after 2 minutes, running anyway");
                    }
                    SelfTest.run(drawer, world, log);
                    for (int cx = scx - 2; cx <= scx + 2; cx++) {
                        for (int cz = scz - 2; cz <= scz + 2; cz++) {
                            holdChunk(world, cx, cz, plugin, false);
                        }
                    }
                } else if (seconds++ % 10 == 0) {
                    log.info("Self-test: waiting for chunks near spawn to load...");
                }
            }
        }.runTaskTimer(plugin, 1L, 20L);
    }

    /**
     * Adds (or removes) a plugin chunk ticket, which keeps the chunk loaded. The chunk is first loaded in the
     * background (Paper's getChunkAtAsync) and the ticket is added once it is ready, because adding a ticket to a
     * chunk that isn't generated yet makes some versions (1.20.1) generate it on the main thread and freeze the
     * server for 30+ seconds. Falls back to a plain load where neither exists (1.13).
     */
    private static void holdChunk(World world, int cx, int cz, Plugin plugin, boolean hold) {
        if (!hold) {
            ticket(world, cx, cz, plugin, false);
            return;
        }
        try {
            Method async = world.getClass().getMethod("getChunkAtAsync", int.class, int.class);
            Object future = async.invoke(world, cx, cz);
            ((java.util.concurrent.CompletableFuture<?>) future).thenAccept(chunk ->
                    Bukkit.getScheduler().runTask(plugin, () -> ticket(world, cx, cz, plugin, true)));
        } catch (Throwable noAsync) {
            if (!ticket(world, cx, cz, plugin, true)) {
                world.loadChunk(cx, cz);
            }
        }
    }

    private static boolean ticket(World world, int cx, int cz, Plugin plugin, boolean add) {
        try {
            Method ticket = world.getClass().getMethod(add ? "addPluginChunkTicket" : "removePluginChunkTicket",
                    int.class, int.class, Plugin.class);
            ticket.invoke(world, cx, cz, plugin);
            return true;
        } catch (Throwable old) {
            return false;
        }
    }

    static boolean run(RangeDrawer drawer, World world, Logger log) {
        Location spawn = world.getSpawnLocation();
        // Right next to spawn, where chunks are already generated and loaded
        // (far away chunks would have to be generated, which is slow on test machines).
        int x = spawn.getBlockX();
        int z = spawn.getBlockZ();
        int y = 200;

        List<Block> placed = new ArrayList<>();
        List<String> expected = new ArrayList<>();

        // Beacon on a full 4-level iron pyramid -> 50 blocks.
        Material iron = material("IRON_BLOCK");
        for (int level = 1; level <= 4; level++) {
            for (int dx = -level; dx <= level; dx++) {
                for (int dz = -level; dz <= level; dz++) {
                    set(world, x + dx, y - level, z + dz, iron, placed);
                }
            }
        }
        set(world, x, y, z, material("BEACON"), placed);
        expected.add("beacon square 50");

        // Spawner -> 16 (activation) + 4 (spawn area).
        Material spawner = material("SPAWNER", "MOB_SPAWNER");
        set(world, x + 12, y, z, spawner, placed);
        expected.add("spawner sphere 16");
        expected.add("spawner box 4");

        // Conduit with all 42 frame blocks -> 96 (1.13+).
        Material conduit = material("CONDUIT");
        if (conduit != null) {
            Material prismarine = material("PRISMARINE");
            int cx = x - 12;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (RangeMath.isConduitFramePosition(dx, dy, dz)) {
                            set(world, cx + dx, y + dy, z + dz, prismarine, placed);
                        }
                    }
                }
            }
            set(world, cx, y, z, conduit, placed);
            expected.add("conduit sphere 96");
        }

        // Sculk (1.19+ for shriekers, 1.20+ for calibrated sensors).
        Material sensor = material("SCULK_SENSOR");
        if (sensor != null) {
            set(world, x, y, z + 12, sensor, placed);
            expected.add("sculk sphere 8");
        }
        Material calibrated = material("CALIBRATED_SCULK_SENSOR");
        if (calibrated != null) {
            set(world, x, y, z - 12, calibrated, placed);
            expected.add("sculk sphere 16");
        }
        Material shrieker = material("SCULK_SHRIEKER");
        if (shrieker != null) {
            set(world, x + 8, y, z + 8, shrieker, placed);
            expected.add("sculk sphere 8");
            expected.add("sculk sphere 40");
        }

        // Trial spawner (default 14) and vault (4), 1.21+.
        Material trial = material("TRIAL_SPAWNER");
        if (trial != null) {
            set(world, x - 8, y, z - 8, trial, placed);
            expected.add("trial sphere " + RangeDrawer.TRIAL_SPAWNER_DEFAULT_RANGE);
        }
        Material vault = material("VAULT");
        if (vault != null) {
            set(world, x - 8, y, z + 8, vault, placed);
            expected.add("trial sphere " + RangeDrawer.VAULT_ACTIVATION_RANGE);
        }

        // 1.5.0: a villager that claimed a workstation makes a village of 3x3x3 sections (1.14+).
        org.bukkit.entity.Entity villager = null;
        if (LogicVersion.current().isAtLeast(1, 14, 0)) {
            Location work = new Location(world, x + 4, y + 10, z + 4);
            villager = world.spawnEntity(work, org.bukkit.entity.EntityType.VILLAGER);
            try {
                Class<?> key = Class.forName("org.bukkit.entity.memory.MemoryKey");
                org.bukkit.entity.LivingEntity.class.getMethod("setMemory", key, Object.class)
                        .invoke(villager, key.getField("JOB_SITE").get(null), work);
            } catch (ReflectiveOperationException e) {
                log.warning("Self-test: could not give the villager a workstation: " + e);
            }
            expected.add("village area 27");
        }

        List<String> found = new ArrayList<>();
        for (RangeDrawer.Source source : drawer.findSources(world, new Location(world, x, y, z), false, null, 0)) {
            // Only count what the test built (real dungeons and mineshafts nearby have spawners too).
            if (source.cy >= y - 60) {
                found.add(source.toString());
            }
        }

        // 1.3.0: the nearest one of each range. Sculk has up to 3 blocks here, the shrieker's two circles count as one.
        List<RangeDrawer.Source> one = drawer.findSources(world, new Location(world, x, y, z), false, null, 1);
        int[] blocks = new int[RangeType.values().length];
        boolean box = false;
        for (RangeDrawer.Source source : one) {
            if (source.kind == RangeDrawer.Kind.BOX) {
                box = true;
            } else if (!source.dark) {
                blocks[source.type.ordinal()]++;
            }
        }
        boolean nearestOk = box && blocks[RangeType.BEACON.ordinal()] == 1 && blocks[RangeType.SPAWNER.ordinal()] == 1;
        for (int n : blocks) {
            nearestOk &= n <= 1;
        }

        // 1.9.0: only the real beacon, picked by looking down at it from above; then hidden.
        RangeDrawer.Source looked = Picks.lookedAt(drawer.findSources(world, new Location(world, x, y, z), false, null, -1),
                x + 0.5, y + 6, z + 0.5, 0, -1, 0);
        Picks picks = new Picks();
        boolean pickOk = looked != null && looked.type == RangeType.BEACON && Picks.range(looked) == 50
                && picks.toggle(Picks.key(looked, world.getName()), false)
                && Picks.key(looked, world.getName()).startsWith("beacon " + x + " " + y + " " + z + " ")
                && drawer.findSources(world, new Location(world, x, y, z), false, null, 0, picks).size() == 1;
        if (pickOk) {
            picks.toggle(Picks.key(looked, world.getName()), true);
            picks.forgetBroken(world);
            pickOk = !picks.isEmpty();
            for (RangeDrawer.Source source : drawer.findSources(world, new Location(world, x, y, z), false, null, 0, picks)) {
                pickOk &= source.type != RangeType.BEACON || source.cx != x + 0.5 || source.cz != z + 0.5;
            }
        }

        // 1.10.0: a beacon in the hand, looking down at a glass floor next to the real one, then at the sky.
        set(world, x + 7, y, z - 6, material("GLASS"), placed);
        org.bukkit.util.Vector eye = new org.bukkit.util.Vector(x + 7.5, y + 5.6, z - 5.5);
        Preview.Spot spot = Preview.look(world, "beacon", eye, new org.bukkit.util.Vector(0, -1, 0), "auto");
        List<Preview.Spot> plans = new ArrayList<>();
        String line = spot == null ? "" : Preview.text(spot, drawer.findSources(world, new Location(world, x, y, z), false, java.util.EnumSet.of(RangeType.BEACON), 0));
        boolean previewOk = spot != null && spot.x == x + 7 && spot.y == y + 1 && spot.z == z - 6 && spot.range == 50 && !spot.built
                && line.equals("Beacon here: 50 blocks once its pyramid is built, overlaps 1")
                && Preview.look(world, "beacon", eye, new org.bukkit.util.Vector(0, 1, 0), "auto") == null
                && Preview.look(world, "beacon", eye, new org.bukkit.util.Vector(0, -1, 0), "1").range == 20;
        // On the real pyramid: its levels count. A plan goes away once the block is there and works.
        set(world, x, y, z, Material.AIR, new ArrayList<>());
        Preview.Spot top = Preview.look(world, "beacon", new org.bukkit.util.Vector(x + 0.5, y + 5.6, z + 0.5), new org.bukkit.util.Vector(0, -1, 0), "auto");
        previewOk &= top != null && top.y == y && top.range == 50 && top.built && Preview.toggle(plans, top) && spot != null && Preview.toggle(plans, spot);
        Preview.dropBuilt(plans, world);
        previewOk &= plans.size() == 2;
        set(world, x, y, z, material("BEACON"), new ArrayList<>());
        Preview.dropBuilt(plans, world);
        previewOk &= plans.size() == 1 && !Preview.toggle(plans, spot) && plans.isEmpty();

        int[] chunks = RangeDrawer.spawnChunks(world);
        log.info("Self-test on Minecraft " + LogicVersion.current() + ": expected " + expected + ", found " + found
                + ", spawn chunks " + (chunks == null ? "none" : Arrays.toString(chunks)));

        if (villager != null) {
            villager.remove();
        }
        // Clean up (top to bottom so nothing pops off).
        for (int i = placed.size() - 1; i >= 0; i--) {
            placed.get(i).setType(Material.AIR, false);
        }

        picks.forgetBroken(world); // the picked beacon is gone now
        pickOk &= picks.isEmpty();

        List<String> missing = new ArrayList<>(expected);
        for (String f : found) {
            missing.remove(f);
        }
        List<String> extra = new ArrayList<>(found);
        for (String e : expected) {
            extra.remove(e);
        }
        boolean spawnOk = LogicVersion.current().isAtLeast(1, 21, 9) ? chunks == null : chunks != null;
        if (missing.isEmpty() && extra.isEmpty() && spawnOk && nearestOk && pickOk && previewOk) {
            log.info("Range Sight self-test PASS");
            PrefsSelfTest.run(drawer, log);
            return true;
        }
        log.severe("Range Sight self-test FAIL: missing " + missing + ", unexpected " + extra + ", spawn chunks ok " + spawnOk
                + ", before placing ok " + previewOk + " (" + line + ")"
                + ", only one block ok " + pickOk + " (" + looked + "), nearest of each ok " + nearestOk + " " + one);
        return false;
    }

    private static void set(World world, int x, int y, int z, Material type, List<Block> placed) {
        if (type == null) {
            return;
        }
        Block block = world.getBlockAt(x, y, z);
        block.setType(type, false); // no block updates, so nothing reaches into neighbour chunks
        placed.add(block);
    }

    private static Material material(String... names) {
        for (String name : names) {
            try {
                return Material.valueOf(name);
            } catch (IllegalArgumentException ignored) {
                // Not on this version.
            }
        }
        return null;
    }
}
