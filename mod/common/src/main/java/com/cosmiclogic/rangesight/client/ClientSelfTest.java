package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeMath;
import com.cosmiclogic.rangesight.RangeSight;
import com.cosmiclogic.rangesight.RangeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Automatic test (only when config/rangesight-selftest.txt exists, which CI creates). In a single player world:
 * <ol>
 *   <li>checks that every default key is the numpad key it should be and that numpad 1 switches the beacon range;</li>
 *   <li>builds a full 4-level beacon pyramid (and, on 1.21+, a trial spawner and a vault) above the player and checks
 *       that Range Sight finds the beacon's 50-block range and the 14 and 4 block trial ranges; next to it a villager
 *       claims a composter, which must turn the 48 blocks around it into a village;</li>
 *   <li>moves the player to the Nether (other dimension edge case), builds another beacon there and checks it is found
 *       and that no spawn chunks are shown outside the Overworld. Right after the switch, the old world's outlines must
 *       be gone (the same thing happens when a world is closed and another one opened).</li>
 * </ol>
 * Logs PASS or FAIL. While it runs, an invisible screen keeps the test runner from closing the game.
 */
final class ClientSelfTest {

    private static final int DONE = 99;
    private static int stage;
    private static int ticks;
    private static Screen hold;
    private static boolean checkedStale;
    private static int arrivedTicks;
    private static int loadingTicks;
    private static boolean beaconBefore;
    private static SettingsCheck settings;

    private ClientSelfTest() {
    }

    static void tick(Minecraft mc, RangeConfig config) {
        if (!config.selfTest || stage >= DONE || mc.player == null || mc.level == null) {
            return;
        }
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        if (hold == null) {
            hold = TestHooks.holdScreen();
        }
        if (Screens.current(mc) == null && stage != 5 && !SettingsRows.previewing()) {
            Screens.open(mc, hold); // also after the dimension change, which replaces it with a loading screen
        }
        ticks++;
        if (stage == 0) {
            if (ticks == 10) {
                String wrong = KeyNames.check(mc, RangeClient.keys());
                if (wrong != null) {
                    fail(mc, "default keys: " + wrong);
                    return;
                }
                beaconBefore = config.isEnabled(RangeType.BEACON);
                KeyNames.pressDefault(RangeType.BEACON.defaultKey);
            }
            if (ticks == 20) {
                if (config.isEnabled(RangeType.BEACON) == beaconBefore) {
                    fail(mc, "default keys: numpad 1 did not switch the beacon range");
                    return;
                }
                RangeSight.LOG.info("Range Sight client self-test: default keys OK ({} keys)", RangeClient.keys().size());
            }
            if (ticks < 40) {
                return; // let the world settle for 2 seconds
            }
            config.setAll(true); // the test may start from a broken (reset) config with every range off
            BlockPos beacon = mc.player.blockPosition().offset(3, 7, 3);
            BlockPos trial = mc.player.blockPosition().offset(-9, 7, -6);
            BlockPos village = mc.player.blockPosition().offset(-8, 10, 8);
            TestHooks.runCommand(server, "gamerule doMobSpawning false"); // no zombies near the villager
            ResourceKey<Level> dim = mc.level.dimension();
            server.execute(() -> {
                ServerLevel level = server.getLevel(dim);
                if (level == null) {
                    return;
                }
                buildBeacon(level, beacon);
                buildVillage(level, village);
                if (TrialScan.SUPPORTED) {
                    TrialScan.placeForTest(level, trial);
                }
            });
            TestHooks.runCommand(server, "execute at @a run summon minecraft:villager " + (village.getX() + 0.5) + " "
                    + (village.getY() + 1) + " " + (village.getZ() + 0.5));
            RangeSight.LOG.info("Range Sight client self-test: built a beacon pyramid at {}{}", beacon,
                    TrialScan.SUPPORTED ? " and a trial spawner + vault at " + trial : "");
            next(1);
        } else if (stage == 1 && ticks >= 30) {
            List<RangeShape> shapes = RangeClient.rescanNow();
            boolean beacon = has(shapes, RangeType.BEACON, 101);
            boolean trial = !TrialScan.SUPPORTED
                    || hasSphere(shapes, RangeMath.TRIAL_SPAWNER_DEFAULT_RANGE) && hasSphere(shapes, RangeMath.VAULT_DEFAULT_RANGE);
            if ((!beacon || !trial) && ticks < 240) {
                return; // a beacon only counts its pyramid every 4 seconds: look again next tick
            }
            RangeShape village = null;
            for (RangeShape s : shapes) {
                if (s.type == RangeType.VILLAGE && s.kind == RangeShape.Kind.AREA && s.area.size() >= 27 && s.segments.length > 0
                        && s.area.contains(mc.player.getX() - 8, mc.player.getY() + 11, mc.player.getZ() + 8)) {
                    village = s;
                }
            }
            if (beacon && trial && village == null && ticks < 900) {
                return; // the villager needs a moment to claim the composter
            }
            if (beacon && trial && village == null) {
                fail(mc, "village area not found; " + shapes.size() + " outlines");
                return;
            }
            if (!beacon || !trial) {
                fail(mc, (beacon ? "" : "beacon range not found; ") + (trial ? "" : "trial spawner/vault range not found; ")
                        + shapes.size() + " outlines");
                return;
            }
            for (int r : new int[]{RangeMath.MOB_SPAWN_MIN, RangeMath.MOB_DESPAWN_RANDOM, RangeMath.MOB_DESPAWN_INSTANT}) {
                boolean shown = false;
                for (RangeShape s : shapes) {
                    shown |= s.type == RangeType.MOB_SPAWN && s.d == r;
                }
                if (!shown) {
                    fail(mc, "the " + r + "-block mob spawning distance is not shown");
                    return;
                }
            }
            RangeSight.LOG.info("Range Sight client self-test: village area OK ({} sections, {} lines)", village.area.size(), village.segments.length / 6);
            RangeSight.LOG.info("Range Sight client self-test: Overworld OK ({} outlines{}), going to the Nether",
                    shapes.size(), TrialScan.SUPPORTED ? ", trial spawner 14 + vault 4 found" : "");
            TestHooks.runCommand(server, "execute in minecraft:the_nether run tp @a 0.5 128 0.5");
            next(2);
        } else if (stage == 2) {
            if (mc.level.dimension() != Level.NETHER) {
                if (ticks > 1200) {
                    fail(mc, "could not get to the Nether");
                }
                return;
            }
            if (!checkedStale) {
                checkedStale = true;
                for (RangeShape s : RangeClient.current()) {
                    if (s.type == RangeType.BEACON) {
                        fail(mc, "the Overworld beacon's outline was still drawn in the Nether");
                        return;
                    }
                }
            }
            if (!arrived(mc)) {
                return;
            }
            BlockPos beacon = mc.player.blockPosition().offset(3, 7, 3);
            server.execute(() -> {
                ServerLevel level = server.getLevel(Level.NETHER);
                if (level != null) {
                    buildBeacon(level, beacon);
                }
            });
            next(3);
        } else if (stage == 3 && ticks >= 30) {
            List<RangeShape> shapes = RangeClient.rescanNow();
            boolean beacon = has(shapes, RangeType.BEACON, 101);
            boolean noSpawnChunks = true;
            for (RangeShape s : shapes) {
                if (s.type == RangeType.SPAWN_CHUNKS || s.type == RangeType.VILLAGE || s.type == RangeType.MOB_SPAWN || s.type == RangeType.CUSTOM) {
                    noSpawnChunks = false;
                }
            }
            if (!beacon && noSpawnChunks && ticks < 240) {
                return; // look again next tick
            }
            if (!beacon || !noSpawnChunks) {
                fail(mc, "Nether: " + (beacon ? "" : "beacon range not found; ")
                        + (noSpawnChunks ? "" : "spawn chunks, the village or a picked spot shown outside the Overworld; ") + shapes.size() + " outlines");
                return;
            }
            RangeSight.LOG.info("Range Sight client self-test: Nether OK ({} outlines, no spawn chunks), going back", shapes.size());
            // Back to the Overworld before the test runner closes the game, like a normal session would end.
            TestHooks.runCommand(server, "execute in minecraft:overworld run tp @a ~ ~1 ~");
            next(4);
        } else if (stage == 4) {
            if (mc.level.dimension() != Level.OVERWORLD) {
                if (ticks > 1200) {
                    fail(mc, "could not get back to the Overworld");
                }
                return;
            }
            if (!arrived(mc)) {
                return;
            }
            // More outlines next to the player for the settings test (it checks the outline limit).
            BlockPos at = mc.player.blockPosition();
            server.execute(() -> {
                ServerLevel level = server.getLevel(Level.OVERWORLD);
                if (level != null) {
                    for (int i = 0; i < 3; i++) {
                        level.setBlock(at.offset(-6 + 6 * i, 9, 8), Blocks.SPAWNER.defaultBlockState(), 3);
                    }
                }
            });
            settings = new SettingsCheck();
            next(6);
        } else if (stage == 6) {
            if (ticks < 30) {
                return; // let the spawners arrive on the client
            }
            settings.tick(new Probe(mc, config));
            if (!settings.done()) {
                return;
            }
            if (!settings.passed()) {
                return; // already reported by the probe
            }
            RangeSight.LOG.info("Range Sight client self-test: settings OK ({} checks)", settings.checks());
            // Last: open the settings screen and let it draw for a moment (catches screen crashes on every version).
            Screens.open(mc, new SettingsScreen(null));
            next(5);
        } else if (stage == 5 && ticks >= 20) {
            if (!(Screens.current(mc) instanceof SettingsScreen)) {
                fail(mc, "the settings screen did not stay open");
                return;
            }
            Screens.open(mc, hold);
            RangeSight.LOG.info("Range Sight client self-test PASS: found the beacon's 50-block range in the Overworld"
                    + " and the Nether{}, a village area, the mob spawning distances, old outlines were cleared on the dimension change, every setting works"
                    + " (bad values fall back, reset works), and the settings screen works",
                    TrialScan.SUPPORTED ? ", plus trial spawner and vault ranges" : "");
            finish(mc);
        }
    }

    /**
     * True once the new dimension's loading screen is gone and the player has been there for 3 seconds. A loading
     * screen that never closes by itself (seen on 1.16.5 when the test runner keeps its own screen open) is closed
     * after 10 seconds.
     */
    private static boolean arrived(Minecraft mc) {
        Screen now = Screens.current(mc);
        if (now != null && now != hold) {
            if (++loadingTicks > 200) {
                RangeSight.LOG.warn("Range Sight client self-test: closing a loading screen that stayed open ({})",
                        now.getClass().getSimpleName());
                Screens.open(mc, hold);
            }
            return false;
        }
        loadingTicks = 0;
        return ++arrivedTicks >= 60;
    }

    private static void buildBeacon(ServerLevel level, BlockPos beacon) {
        for (int l = 1; l <= 4; l++) {
            for (int dx = -l; dx <= l; dx++) {
                for (int dz = -l; dz <= l; dz++) {
                    level.setBlock(beacon.offset(dx, -l, dz), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            }
        }
        level.setBlock(beacon, Blocks.BEACON.defaultBlockState(), 3);
    }

    /** A small pen with a composter, for one villager. */
    private static void buildVillage(ServerLevel level, BlockPos at) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(at.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int dy = 1; dy <= 3; dy++) {
                    boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    level.setBlock(at.offset(dx, dy, dz), (wall ? Blocks.GLASS : Blocks.AIR).defaultBlockState(), 3);
                }
            }
        }
        level.setBlock(at.offset(1, 1, 1), Blocks.COMPOSTER.defaultBlockState(), 3);
    }

    private static boolean has(List<RangeShape> shapes, RangeType type, long width) {
        for (RangeShape s : shapes) {
            if (s.type == type && Math.round(s.c - s.a) == width) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasSphere(List<RangeShape> shapes, double radius) {
        for (RangeShape s : shapes) {
            if (s.type == RangeType.TRIAL && s.kind == RangeShape.Kind.SPHERE && Math.abs(s.d - radius) < 0.01) {
                return true;
            }
        }
        return false;
    }

    private static void next(int s) {
        stage = s;
        ticks = 0;
        arrivedTicks = 0;
        loadingTicks = 0;
    }

    private static void fail(Minecraft mc, String why) {
        RangeSight.LOG.error("Range Sight client self-test FAIL: {}", why);
        finish(mc);
    }

    private static void finish(Minecraft mc) {
        stage = DONE;
        Screens.open(mc, null); // let the test runner close the game (also after a failure in a loading screen)
    }

    /** What the settings test can see and do in this game. */
    private static final class Probe implements SettingsCheck.Probe {
        private final Minecraft mc;
        private final RangeConfig config;

        Probe(Minecraft mc, RangeConfig config) {
            this.mc = mc;
            this.config = config;
        }

        @Override
        public RangeConfig config() {
            return config;
        }

        @Override
        public java.nio.file.Path testDir() {
            return config.dir().resolve("rangesight-settingstest");
        }

        @Override
        public List<RangeShape> rescan() {
            return RangeClient.rescanNow();
        }

        @Override
        public RangeStats stats() {
            return RangeClient.stats();
        }

        @Override
        public int foundTotal() {
            return Features.lastTotal;
        }

        @Override
        public int scans() {
            return RangeClient.scans;
        }

        @Override
        public int lineFrames() {
            return RangeRenderer.frames;
        }

        @Override
        public int lastLineAlpha() {
            return RangeRenderer.lastAlpha;
        }

        @Override
        public int ringSegments() {
            return RangeRenderer.ringSegments;
        }

        @Override
        public int particles() {
            return Particles.spawned;
        }

        @Override
        public int sounds() {
            return Sounds.played;
        }

        @Override
        public int messages() {
            return RangeClient.messages;
        }

        @Override
        public int hints() {
            return RangeClient.hints;
        }

        @Override
        public int hudFrames() {
            return HudDraw.frames;
        }

        @Override
        public List<HudLayout.Op> hudOps() {
            return HudLayout.build(config, RangeClient.stats(), RangeClient.types(), HudDraw::translate, mc.font::width,
                    mc.font.lineHeight, guiWidth(), guiHeight());
        }

        @Override
        public int guiWidth() {
            return mc.getWindow().getGuiScaledWidth();
        }

        @Override
        public int guiHeight() {
            return mc.getWindow().getGuiScaledHeight();
        }

        @Override
        public void pressKey(RangeType type) {
            RangeClient.switchType(mc, type);
        }

        @Override
        public void pressNextSet() {
            RangeClient.nextSet(mc);
        }

        @Override
        public void pick(double x, double y, double z, boolean hide) {
            net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition(1f);
            RangeClient.pick(mc, hide, eye, new net.minecraft.world.phys.Vec3(x - eye.x, y - eye.y, z - eye.z));
        }

        @Override
        public void pressSlice(boolean sneaking) {
            RangeClient.slice(mc, sneaking);
        }

        @Override
        public void pressSlime(boolean sneaking) {
            RangeClient.slime(mc, sneaking);
        }

        @Override
        public void pressPortals(boolean sneaking) {
            RangeClient.portals(mc, sneaking);
        }

        @Override
        public int[] buildPortal(boolean nether, int x, int y, int z, boolean alongX) {
            IntegratedServer server = mc.getSingleplayerServer();
            BlockPos at = new BlockPos(x, y, z);
            server.execute(() -> {
                ServerLevel level = server.getLevel(nether ? Level.NETHER : Level.OVERWORLD);
                for (int i = -1; i <= 2; i++) {
                    for (int j = -1; j <= 3; j++) {
                        boolean frame = i < 0 || i > 1 || j < 0 || j > 2;
                        level.setBlock(alongX ? at.offset(i, j, 0) : at.offset(0, j, i), frame ? Blocks.OBSIDIAN.defaultBlockState()
                                : Blocks.NETHER_PORTAL.defaultBlockState().setValue(net.minecraft.world.level.block.NetherPortalBlock.AXIS,
                                alongX ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z), 18);
                    }
                }
            });
            return new int[]{x, y, z};
        }

        @Override
        public void breakPortal(int x, int y, int z, boolean alongX) {
            IntegratedServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                for (int i = 0; i < 2; i++) {
                    for (int j = 0; j < 3; j++) {
                        server.overworld().setBlock(alongX ? new BlockPos(x + i, y + j, z) : new BlockPos(x, y + j, z + i), Blocks.AIR.defaultBlockState(), 18);
                    }
                }
            });
        }

        /** Asks the game's own portal search. Its method has other parameters in every version, so it is found by what it takes and gives. */
        @Override
        public int[] gameSaysPortal(boolean inNether, int x, int y, int z) {
            IntegratedServer server = mc.getSingleplayerServer();
            return server.submit(() -> {
                try {
                    ServerLevel level = server.getLevel(inNether ? Level.NETHER : Level.OVERWORLD);
                    Object forcer = level.getPortalForcer();
                    for (java.lang.reflect.Method m : forcer.getClass().getMethods()) {
                        Class<?>[] takes = m.getParameterTypes();
                        if (m.getReturnType() != java.util.Optional.class || takes.length < 2 || takes.length > 3 || takes[0] != BlockPos.class
                                || takes[1] != boolean.class) {
                            continue; // the other one builds a portal and takes a direction
                        }
                        Object found = ((java.util.Optional<?>) (takes.length == 2 ? m.invoke(forcer, new BlockPos(x, y, z), inNether)
                                : m.invoke(forcer, new BlockPos(x, y, z), inNether, level.getWorldBorder()))).orElse(null);
                        if (found != null && !(found instanceof BlockPos)) { // up to 1.20.x: the whole portal
                            for (java.lang.reflect.Field f : found.getClass().getFields()) {
                                if (f.getType() == BlockPos.class) {
                                    found = f.get(found);
                                    break;
                                }
                            }
                        }
                        BlockPos at = (BlockPos) found;
                        return at == null ? new int[0] : new int[]{at.getX(), at.getY(), at.getZ()};
                    }
                    throw new IllegalStateException("no portal search in " + forcer.getClass());
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }).join();
        }

        @Override
        public int[] feet() {
            return new int[]{(int) Math.floor(mc.player.getX()), (int) Math.floor(mc.player.getY()), (int) Math.floor(mc.player.getZ())};
        }

        @Override
        public boolean gameSaysSlime(int x, int z) {
            return net.minecraft.world.level.levelgen.WorldgenRandom.seedSlimeChunk(x, z,
                    mc.getSingleplayerServer().overworld().getSeed(), 987234911L).nextInt(10) == 0;
        }

        @Override
        public void hold(String block) {
            mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, block == null ? net.minecraft.world.item.ItemStack.EMPTY
                    : new net.minecraft.world.item.ItemStack(block.equals("beacon") ? net.minecraft.world.item.Items.BEACON : net.minecraft.world.item.Items.SPAWNER));
        }

        @Override
        public List<RangeShape> preview(boolean down) {
            // up means above every tree: a leaf over the player would be a place for the block
            Features.preview(mc, config, mc.player.getEyePosition(1f).add(0, down ? 0 : 400, 0), new net.minecraft.world.phys.Vec3(0, down ? -1 : 1, 0));
            return Features.drawn(RangeClient.rescanNow(), config);
        }

        @Override
        public void openSettings(String page) {
            Screens.open(mc, new SettingsScreen(null, page));
        }

        @Override
        public String settingsPage() {
            Screen s = Screens.current(mc);
            return s instanceof SettingsScreen ? ((SettingsScreen) s).page() : null;
        }

        @Override
        public boolean pressSettingsButton(String tipKey) {
            Screen s = Screens.current(mc);
            return s instanceof SettingsScreen && ((SettingsScreen) s).pressByTip(tipKey);
        }

        @Override
        public void closeScreen() {
            Screens.open(mc, hold);   // not to no screen at all: the test tool would close the game
        }

        @Override
        public void log(String message) {
            RangeSight.LOG.info("Range Sight client self-test: " + message);
        }

        @Override
        public void fail(String message) {
            ClientSelfTest.fail(mc, "settings: " + message);
        }
    }
}
