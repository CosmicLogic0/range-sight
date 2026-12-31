package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeMath;
import com.cosmiclogic.rangesight.RangeSight;
import com.cosmiclogic.rangesight.RangeType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Range Sight on Minecraft 1.12.2: keys, scanning once a second, drawing every frame, and the CI self-test.
 * 1.12.2 has beacons, spawners, spawn chunks and villages (conduits came in 1.13, raids in 1.14, sculk in 1.17).
 */
public final class RangeClient12 {

    private static final int[] MC_VERSION = {1, 12, 2};

    private static RangeConfig config;
    private static final Map<RangeType, KeyBinding> TYPE_KEYS = new EnumMap<>(RangeType.class);
    private static KeyBinding allKey;
    private static KeyBinding settingsKey;
    private static KeyBinding hudKey;
    private static KeyBinding quickKey;
    private static KeyBinding nextSetKey;
    private static KeyBinding pickKey;
    private static KeyBinding sliceKey;
    private static KeyBinding slimeKey;
    private static KeyBinding portalsKey;
    private static volatile RangeStats stats = RangeStats.EMPTY;
    private static int particleWait;
    /** Automatic test counters. */
    static int scans;
    static int messages;
    static int hints;
    static int lineFrames;
    static int lastAlpha;
    static int ringSegments;
    static int lastTotal;
    private static SettingsCheck settingsCheck;
    /** An invisible, non-pausing screen kept open during the self-test. */
    private static final net.minecraft.client.gui.GuiScreen HOLD = new net.minecraft.client.gui.GuiScreen() {
        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    };
    private static volatile List<RangeShape> shapes = Collections.emptyList();
    private static int ticks = Integer.MAX_VALUE - 1;
    /** The world the outlines belong to; a new world or dimension clears them right away. */
    private static Object shapesLevel;
    private static boolean loggedFirstDraw;
    private static boolean loggedFirstFrame;
    static final int[] VERSION = {1, 12, 2};
    private static int selfTestStage;
    private static int selfTestTicks;

    private RangeClient12() {
    }

    public static void preInit(Path configDir) {
        config = new RangeConfig(configDir);
        config.load();
        // Only ranges 1.12.2 has (no conduits, raids, sculk or trial spawners yet) get a key.
        for (RangeType type : RangeType.availableTypes(VERSION)) {
            TYPE_KEYS.put(type, new KeyBinding(type.keyName(), lwjgl2Key(type.defaultKey), RangeType.KEY_CATEGORY));
        }
        allKey = new KeyBinding(RangeType.KEY_ALL, lwjgl2Key(RangeType.KEY_ALL_DEFAULT), RangeType.KEY_CATEGORY);
        settingsKey = new KeyBinding(RangeType.KEY_SETTINGS, lwjgl2Key(RangeType.KEY_SETTINGS_DEFAULT), RangeType.KEY_CATEGORY);
        hudKey = new KeyBinding(RangeType.KEY_HUD, lwjgl2Key(RangeType.KEY_HUD_DEFAULT), RangeType.KEY_CATEGORY);
        quickKey = new KeyBinding(RangeType.KEY_QUICK, lwjgl2Key(RangeType.KEY_QUICK_DEFAULT), RangeType.KEY_CATEGORY);
        nextSetKey = new KeyBinding(RangeType.KEY_NEXT_SET, lwjgl2Key(RangeType.KEY_NEXT_SET_DEFAULT), RangeType.KEY_CATEGORY);
        pickKey = new KeyBinding(RangeType.KEY_PICK, lwjgl2Key(RangeType.KEY_PICK_DEFAULT), RangeType.KEY_CATEGORY);
        sliceKey = new KeyBinding(RangeType.KEY_SLICE, 0, RangeType.KEY_CATEGORY);
        slimeKey = new KeyBinding(RangeType.KEY_SLIME, 0, RangeType.KEY_CATEGORY);
        portalsKey = new KeyBinding(RangeType.KEY_PORTALS, 0, RangeType.KEY_CATEGORY);
    }

    static RangeStats stats() {
        return stats;
    }

    static List<RangeShape> current() {
        return shapes;
    }

    /** Scan right now (automatic test) and return the drawn outlines. */
    static List<RangeShape> rescanNow() {
        scanNow(Minecraft.getMinecraft());
        return shapes;
    }

    static RangeConfig config() {
        return config;
    }

    /** Settings changed: scan again on the next tick. */
    static void rescanSoon() {
        ticks = Integer.MAX_VALUE - 1;
    }

    public static void init() {
        for (KeyBinding k : TYPE_KEYS.values()) {
            ClientRegistry.registerKeyBinding(k);
        }
        ClientRegistry.registerKeyBinding(allKey);
        ClientRegistry.registerKeyBinding(settingsKey);
        ClientRegistry.registerKeyBinding(hudKey);
        ClientRegistry.registerKeyBinding(quickKey);
        ClientRegistry.registerKeyBinding(nextSetKey);
        ClientRegistry.registerKeyBinding(pickKey);
        ClientRegistry.registerKeyBinding(sliceKey);
        ClientRegistry.registerKeyBinding(slimeKey);
        ClientRegistry.registerKeyBinding(portalsKey);
        MinecraftForge.EVENT_BUS.register(new Events());
        RangeSight.LOG.info("Range Sight client ready");
    }

    /** RangeType keeps GLFW key numbers (numpad 0-6); 1.12.2 uses LWJGL 2 key codes. */
    private static int lwjgl2Key(int glfw) {
        switch (glfw) {
            case 320: return 82;  // numpad 0
            case 321: return 79;  // numpad 1
            case 322: return 80;
            case 323: return 81;
            case 324: return 75;
            case 325: return 76;
            case 326: return 77;  // numpad 6
            case 327: return 71;  // numpad 7
            case 328: return 72;  // numpad 8
            case 329: return 73;  // numpad 9
            case 330: return 83;  // numpad . (decimal)
            case 331: return 181; // numpad /
            case 332: return 55;  // numpad *
            case 333: return 74;  // numpad -
            case 334: return 78;  // numpad +
            case 335: return 156; // numpad Enter
            default: return 0;
        }
    }

    public static final class Events {
        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                tick();
            }
        }

        @SubscribeEvent
        public void onRenderWorldLast(RenderWorldLastEvent event) {
            render(event.getPartialTicks());
        }

        @SubscribeEvent
        public void onOverlay(net.minecraftforge.client.event.RenderGameOverlayEvent.Post event) {
            if (event.getType() == net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL) {
                Fx12.hud(Minecraft.getMinecraft(), config, stats, RangeType.availableTypes(VERSION));
            }
        }
    }

    // ---------------------------------------------------------------- tick
    private static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        Object back = SettingsRows.tickPreview(); // the settings screen's Preview is over
        if (back != null) {
            mc.displayGuiScreen((net.minecraft.client.gui.GuiScreen) back);
        }
        boolean changed = false;
        for (Map.Entry<RangeType, KeyBinding> e : TYPE_KEYS.entrySet()) {
            while (e.getValue().isPressed()) {
                switchType(mc, e.getKey());
                changed = true;
            }
        }
        while (settingsKey.isPressed()) {
            if (mc.currentScreen == null) {
                mc.displayGuiScreen(new SettingsScreen12(null));
            }
        }
        while (allKey.isPressed()) {
            boolean on = !config.anyEnabled();
            config.setAll(on);
            say(mc, RangeSight.MOD_ID + ".all", on);
            if (config.sounds) {
                Fx12.click(mc, on, config.soundVolume);
            }
            changed = true;
        }
        while (quickKey.isPressed()) {
            if (mc.currentScreen == null) {
                mc.displayGuiScreen(new SettingsScreen12(null, SettingsRows.QUICK));
            }
        }
        while (nextSetKey.isPressed()) {
            nextSet(mc);
            changed = true;
        }
        while (pickKey.isPressed()) {
            if (mc.player != null && mc.world != null && config.world() != null) {
                net.minecraft.util.math.Vec3d eye = mc.player.getPositionEyes(1f);
                net.minecraft.util.math.Vec3d look = mc.player.getLookVec();
                pick(mc, mc.player.isSneaking(), eye.x, eye.y, eye.z, look.x, look.y, look.z);
                changed = true;
            }
        }
        while (sliceKey.isPressed()) {
            if (mc.player != null && mc.world != null) {
                slice(mc, mc.player.isSneaking());
            }
        }
        while (slimeKey.isPressed()) {
            if (mc.player != null && mc.world != null) {
                slime(mc, mc.player.isSneaking());
            }
        }
        while (portalsKey.isPressed()) {
            if (mc.player != null && mc.world != null) {
                portals(mc, mc.player.isSneaking());
            }
        }
        while (hudKey.isPressed()) {
            config.hudEnabled = !config.hudEnabled;
            config.save();
            say(mc, RangeType.KEY_HUD, config.hudEnabled);
        }
        if (mc.world == null || mc.player == null) {
            shapes = Collections.emptyList();
            config.leaveWorld();
            stats = RangeStats.EMPTY;
            ticks = Integer.MAX_VALUE - 1;
            return;
        }
        if (config.world() == null) {
            config.enterWorld(worldKey(mc));
        }
        if (mc.world != shapesLevel) {
            shapesLevel = mc.world;
            shapes = Collections.emptyList(); // never draw the old dimension's outlines in the new one
            ticks = Integer.MAX_VALUE - 1;
        }
        showHints(mc);
        selfTest(mc);
        changed |= preview(mc, mc.player.getPositionEyes(1f), mc.player.getLookVec());
        if (changed || ++ticks >= config.updateTicks) {
            ticks = 0;
            scanNow(mc);
            if (!loggedFirstDraw && !shapes.isEmpty()) {
                loggedFirstDraw = true;
                RangeSight.LOG.info("Range Sight drawing " + shapes.size() + " outlines");
            }
        }
        tickParticles(mc);
    }

    /** What the saved sets' key does: the next set, or the quick menu if nothing is saved yet. */
    static void nextSet(Minecraft mc) {
        int set = config.nextSet();
        if (set >= 0) {
            say(mc, RangeSight.MOD_ID + ".quick.set." + (set + 1), true);
            if (config.sounds) {
                Fx12.click(mc, true, config.soundVolume);
            }
        } else if (mc.currentScreen == null) {
            mc.displayGuiScreen(new SettingsScreen12(null, SettingsRows.QUICK));
        }
    }

    /** What the key for one block's range does (1.9.0): only the block the player looks at, or hide it while sneaking. */
    static void pick(Minecraft mc, boolean hide, double ex, double ey, double ez, double lx, double ly, double lz) {
        Boolean planned = hide ? null : config.preview().toggle(); // a block in the hand: plan it here (1.10.0)
        if (planned != null) {
            say(mc, Fx12.translate(config.preview().message(Fx12::translate)), planned);
            if (config.sounds) {
                Fx12.click(mc, planned, config.soundVolume);
            }
            return;
        }
        List<RangeShape> all;
        config.findEverything = true;
        try {
            all = scan(mc);
        } finally {
            config.findEverything = false;
        }
        BlockPicks.Result r = config.picked(config.picks().press(all, String.valueOf(dim0(mc)), ex, ey, ez, lx, ly, lz, config.pickDistance, hide));
        if (r.nothing()) {
            hints++;
            chat(mc, RangeSight.MOD_ID + ".pick.nothing", pickKey.getDisplayName(), false);
            return;
        }
        say(mc, Fx12.translate(r.message(Fx12::translate)), r.on);
        if (config.sounds) {
            Fx12.click(mc, r.on, config.soundVolume);
        }
    }

    /** What the slice key does (1.11.0): cut big round ranges at your height, or keep that height while sneaking. */
    static void slice(Minecraft mc, boolean sneaking) {
        Object[] what = config.slice().press(config, sneaking);
        say(mc, Fx12.translate(what), Slice.on(config));
        if (config.sounds) {
            Fx12.click(mc, Slice.on(config), config.soundVolume);
        }
    }

    /** What the slime chunks' key does (1.12.0): show them, or the best place for a farm while sneaking. */
    static void slime(Minecraft mc, boolean sneaking) {
        Object[] what = config.slimes().press(config, sneaking);
        boolean on = SlimeChunks.pressed(config, sneaking);
        say(mc, Fx12.translate(what), on);
        if (config.sounds) {
            Fx12.click(mc, on, config.soundVolume);
        }
    }

    /** What the portals' key does (1.13.0): show how they link, or plan one here while sneaking. */
    static void portals(Minecraft mc, boolean sneaking) {
        Object[] what = config.portals().press(config, sneaking);
        boolean on = config.portals().pressed(config, sneaking);
        say(mc, Fx12.translate(what), on);
        if (config.sounds) {
            Fx12.click(mc, on, config.soundVolume);
        }
    }

    /** The nether portal blocks around the player (1.13.0). */
    static final Portals.World PORTALS = new Portals.World() {
        @Override
        public boolean loaded(int x, int z) {
            return Minecraft.getMinecraft().world.getChunkProvider().getLoadedChunk(x >> 4, z >> 4) != null;
        }

        @Override
        public boolean portal(int x, int y, int z) {
            return Minecraft.getMinecraft().world.getBlockState(new BlockPos(x, y, z)).getBlock() == Blocks.PORTAL;
        }
    };

    /** What a range's key does: switch it, show the message, play the click (if sounds are on). */
    static void switchType(Minecraft mc, RangeType type) {
        boolean on = !config.isEnabled(type);
        config.setEnabled(type, on);
        say(mc, type.labelKey(), on);
        if (config.sounds) {
            Fx12.click(mc, on, config.soundVolume);
        }
    }

    private static void scanNow(Minecraft mc) {
        scans++;
        if (!config.findsAny() || mc.player == null) {
            shapes = Collections.emptyList();
            stats = RangeStats.EMPTY;
            return;
        }
        List<RangeShape> all = config.picks().filter(scan(mc), config, String.valueOf(dim0(mc)), mc.player.posX, mc.player.posY, mc.player.posZ);
        stats = RangeStats.of(all, mc.player.posX, mc.player.posY, mc.player.posZ);
        lastTotal = all.size();
        shapes = RangeStats.limit(all, config);
    }

    /** Every tick (1.10.0): a beacon or spawner in either hand shows its range where the player would place it. */
    static boolean preview(final Minecraft mc, net.minecraft.util.math.Vec3d eye, net.minecraft.util.math.Vec3d look) {
        PlacePreview.World world = new PlacePreview.World() {
            @Override
            public String block(int x, int y, int z) {
                return name12(mc.world.getBlockState(new BlockPos(x, y, z)).getBlock());
            }

            @Override
            public int built(String block, int x, int y, int z) {
                return block.equals("beacon") ? beaconLevels(mc.world, new BlockPos(x, y, z)) : 0;
            }

            @Override
            public double top() {
                return mc.world.getHeight();
            }

            @Override
            public String dimension() {
                return String.valueOf(dim0(mc));
            }
        };
        config.slice().player(mc.player.posY);
        config.slimes().tick(mc.getIntegratedServer() == null ? null : (Long) mc.getIntegratedServer().getWorld(0).getSeed(),
                dim0(mc) == 0, mc.player.posX, mc.player.posY, mc.player.posZ, 0);
        config.portals().tick(config, PORTALS, dim0(mc) == 0 || dim0(mc) == -1 ? dim0(mc) : Portals.OTHER, mc.player.posX, mc.player.posY, mc.player.posZ, true);
        boolean rescan = config.preview().dropBuilt(world);
        if (config.previewEnabled) {
            for (net.minecraft.util.EnumHand hand : net.minecraft.util.EnumHand.values()) {
                String block = name12(net.minecraft.block.Block.getBlockFromItem(mc.player.getHeldItem(hand).getItem()));
                if (PlacePreview.type(block) == null) {
                    continue;
                }
                net.minecraft.util.math.Vec3d to = eye.add(look.normalize().scale(config.previewDistance));
                net.minecraft.util.math.RayTraceResult hit = mc.world.rayTraceBlocks(eye, to, false, false, false);
                if (hit == null || hit.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK) {
                    break;
                }
                BlockPos at = hit.getBlockPos();
                if (!mc.world.getBlockState(at).getBlock().isReplaceable(mc.world, at)) { // next to it, or in place of grass or snow
                    at = at.offset(hit.sideHit);
                }
                return config.preview().look(config, block, at.getX(), at.getY(), at.getZ(), world) | rescan;
            }
        }
        return config.preview().lookAway() | rescan;
    }

    private static String name12(net.minecraft.block.Block block) {
        return block == Blocks.BEACON ? "beacon" : block == Blocks.MOB_SPAWNER ? "spawner" : "";
    }

    /** What was found, plus the blocks that aren't placed yet; big round ranges cut at one height if the slice is on. */
    private static List<RangeShape> drawn(Minecraft mc) {
        return config.portals().with(config.slimes().with(config.slice().cut(config.preview().isEmpty() || mc.world == null ? shapes
                : config.preview().with(shapes, String.valueOf(dim0(mc))), config), config), config);
    }

    private static void tickParticles(final Minecraft mc) {
        List<RangeShape> shapes = drawn(mc);
        if ("lines".equals(config.style) || shapes.isEmpty()) {
            particleWait = 0;
            return;
        }
        if (particleWait > 0) {
            particleWait--;
            return;
        }
        particleWait = config.particleLifetime - 1;
        ParticlePoints.make(shapes, config, mc.player.posY, (x, y, z, argb) ->
                Fx12.particle(mc, config.particleType, x, y, z, argb, config.particleSize, config.particleLifetime));
    }

    /** Once per install: how to use Range Sight. Once per broken config: where the old file went. */
    private static void showHints(Minecraft mc) {
        if (!config.hintShown && config.tip && mc.player.ticksExisted > 40) {
            config.hintShown = true;
            config.save();
            hints++;
            chat(mc, RangeSight.MOD_ID + ".hint", allKey.getDisplayName(), false);
        }
        if (config.brokenFileNote != null && mc.player.ticksExisted > 40) {
            chat(mc, RangeSight.MOD_ID + ".broken_config", config.brokenFileNote, true);
            config.brokenFileNote = null;
        }
        if (!config.badValues.isEmpty() && mc.player.ticksExisted > 40) {
            chat(mc, RangeSight.MOD_ID + ".bad_values", String.join(", ", config.badValues), true);
            config.badValues.clear();
        }
    }

    private static void chat(Minecraft mc, String key, String arg, boolean warning) {
        TextComponentString value = new TextComponentString(arg);
        value.setStyle(new Style().setColor(warning ? TextFormatting.WHITE : TextFormatting.YELLOW));
        TextComponentTranslation msg = new TextComponentTranslation(key, value);
        msg.setStyle(new Style().setColor(warning ? TextFormatting.GOLD : TextFormatting.GRAY));
        mc.player.sendMessage(msg);
    }

    private static void say(Minecraft mc, String key, boolean on) {
        if (mc.player == null || !config.messages) {
            return;
        }
        messages++;
        TextComponentTranslation msg = new TextComponentTranslation(key);
        msg.setStyle(new Style().setColor(Fx12.nearest(config.messageColor & 0xFFFFFF)));
        TextComponentTranslation state = new TextComponentTranslation(on ? "options.on" : "options.off");
        state.setStyle(new Style().setColor(Fx12.nearest((on ? config.messageOnColor : config.messageOffColor) & 0xFFFFFF)));
        mc.player.sendStatusMessage(msg.appendSibling(new TextComponentString(": ")).appendSibling(state), true);
    }

    // ---------------------------------------------------------------- scan
    private static List<RangeShape> scan(Minecraft mc) {
        List<RangeShape> out = new ArrayList<>();
        WorldClient world = mc.world;
        final double px = mc.player.posX;
        final double py = mc.player.posY;
        final double pz = mc.player.posZ;
        int pcx = MathHelper.floor(px) >> 4;
        int pcz = MathHelper.floor(pz) >> 4;
        int r = config.scanChunks;
        for (int cx = pcx - r; cx <= pcx + r; cx++) {
            for (int cz = pcz - r; cz <= pcz + r; cz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
                if (chunk == null || chunk.isEmpty()) {
                    continue;
                }
                for (TileEntity te : chunk.getTileEntityMap().values()) {
                    addTileEntity(world, te, out);
                }
            }
        }
        if (config.isEnabled(RangeType.SPAWN_CHUNKS) && world.provider.getDimension() == 0) {
            BlockPos spawn = world.getSpawnPoint();
            int[] c = RangeMath.spawnChunks(MC_VERSION, spawn.getX(), spawn.getZ(), 2);
            if (c != null) {
                out.add(RangeShape.column(RangeType.SPAWN_CHUNKS, config.color(RangeType.SPAWN_CHUNKS),
                        c[0] * 16, c[1] * 16, (c[2] + 1) * 16, (c[3] + 1) * 16, 0, world.getHeight()));
            }
        }
        addVillages(mc, out);
        MobSpot.add(config, dim0(mc), px, py, pz, out);
        out.sort(Comparator.comparingDouble(s -> s.distanceSq(px, py, pz)));
        return out;
    }

    /** 1.12.2 villages are a circle around the middle of their doors. Only the server knows them (single player, LAN host). */
    private static void addVillages(Minecraft mc, List<RangeShape> out) {
        IntegratedServer server = mc.getIntegratedServer();
        if (server == null || !config.isEnabled(RangeType.VILLAGE)) {
            return;
        }
        try {
            WorldServer w = server.getWorld(dim0(mc));
            for (net.minecraft.village.Village v : new ArrayList<>(w.getVillageCollection().getVillageList())) {
                BlockPos c = v.getCenter();
                if (v.getVillageRadius() > 0 && mc.player.getDistanceSq(c) < 256 * 256) {
                    out.add(RangeShape.sphere(RangeType.VILLAGE, config.color(RangeType.VILLAGE),
                            c.getX(), c.getY(), c.getZ(), v.getVillageRadius()));
                }
            }
        } catch (RuntimeException ignored) {
            // The server was busy changing villages; try again next scan.
        }
    }

    private static void addTileEntity(WorldClient world, TileEntity te, List<RangeShape> out) {
        BlockPos p = te.getPos();
        double x = p.getX() + 0.5;
        double y = p.getY() + 0.5;
        double z = p.getZ() + 0.5;
        if (te instanceof TileEntityBeacon && config.finds(RangeType.BEACON)) {
            int range = RangeMath.beaconRange(beaconLevels(world, p));
            if (range > 0) {
                out.add(RangeShape.column(RangeType.BEACON, config.color(RangeType.BEACON),
                        p.getX() - range, p.getZ() - range, p.getX() + 1 + range, p.getZ() + 1 + range,
                        p.getY() - range, world.getHeight()));
            }
        } else if (te instanceof TileEntityMobSpawner && config.finds(RangeType.SPAWNER)) {
            int playerRange = RangeMath.SPAWNER_DEFAULT_PLAYER_RANGE;
            int spawnRange = RangeMath.SPAWNER_DEFAULT_SPAWN_RANGE;
            try {
                NBTTagCompound tag = ((TileEntityMobSpawner) te).getSpawnerBaseLogic().writeToNBT(new NBTTagCompound());
                if (tag.hasKey("RequiredPlayerRange")) {
                    playerRange = tag.getShort("RequiredPlayerRange");
                }
                if (tag.hasKey("SpawnRange")) {
                    spawnRange = tag.getShort("SpawnRange");
                }
            } catch (RuntimeException ignored) {
                // keep the defaults
            }
            int color = config.color(RangeType.SPAWNER);
            out.add(RangeShape.sphere(RangeType.SPAWNER, color, x, y, z, playerRange));
            out.add(RangeShape.box(RangeType.SPAWNER, config.spawnBoxColor(), x - spawnRange, p.getY() - 1, z - spawnRange,
                    x + spawnRange, p.getY() + 2, z + spawnRange));
        }
    }

    private static int beaconLevels(WorldClient world, BlockPos beacon) {
        int levels = 0;
        for (int l = 1; l <= 4; l++) {
            int y = beacon.getY() - l;
            if (y < 0) {
                break;
            }
            for (int x = beacon.getX() - l; x <= beacon.getX() + l; x++) {
                for (int z = beacon.getZ() - l; z <= beacon.getZ() + l; z++) {
                    BlockPos at = new BlockPos(x, y, z);
                    IBlockState state = world.getBlockState(at);
                    if (!state.getBlock().isBeaconBase(world, at, beacon)) {
                        return levels;
                    }
                }
            }
            levels = l;
        }
        return levels;
    }

    // ---------------------------------------------------------------- draw
    private static void render(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        List<RangeShape> current = drawn(mc);
        Entity view = mc.getRenderViewEntity();
        if (current.isEmpty() || view == null || mc.player == null || "particles".equals(config.style)) {
            return;
        }
        int alpha = Math.round(255 * config.lineOpacity / 100f);
        lineFrames++;
        lastAlpha = alpha;
        ringSegments = 0;
        double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks;
        double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks;
        double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks;
        double ringY = mc.player.posY + 0.05;

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.glLineWidth(config.lineWidth);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
        for (RangeShape shape : current) {
            emit(buf, shape.segments, cx, cy, cz, shape.color, alpha);
            if (config.playerRing) {
                double[] ring = shape.playerRing(ringY);
                ringSegments += ring.length / 6;
                emit(buf, ring, cx, cy, cz, shape.color, alpha);
            }
        }
        tess.draw();
        GlStateManager.glLineWidth(1.0f);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
        if (!loggedFirstFrame) {
            loggedFirstFrame = true;
            RangeSight.LOG.info("Range Sight rendered its first frame of outlines");
        }
    }

    private static void emit(BufferBuilder buf, double[] seg, double cx, double cy, double cz, int argb, int alpha) {
        int r = argb >> 16 & 255;
        int g = argb >> 8 & 255;
        int b = argb & 255;
        for (int i = 0; i + 5 < seg.length; i += 6) {
            buf.pos(seg[i] - cx, seg[i + 1] - cy, seg[i + 2] - cz).color(r, g, b, alpha).endVertex();
            buf.pos(seg[i + 3] - cx, seg[i + 4] - cy, seg[i + 5] - cz).color(r, g, b, alpha).endVertex();
        }
    }

    // ---------------------------------------------------------------- CI self-test
    /** Only with config/rangesight-selftest.txt (CI): builds a beacon pyramid in single player and checks it is found. */
    private static void selfTest(Minecraft mc) {
        if (!config.selfTest || selfTestStage == 3 || selfTestStage > 4) {
            return;
        }
        if (mc.currentScreen == null && selfTestStage != 2 && !SettingsRows.previewing()) {
            mc.displayGuiScreen(HOLD); // keeps the test runner from closing the game while the test still runs
        }
        if (selfTestStage == 4) {
            if (++selfTestTicks < 30) {
                return; // let the spawners arrive on the client
            }
            settingsCheck.tick(new Probe12(mc));
            if (!settingsCheck.done()) {
                return;
            }
            if (!settingsCheck.passed()) {
                selfTestStage = 3;
                mc.displayGuiScreen(null);
                return;
            }
            mc.displayGuiScreen(new SettingsScreen12(null)); // builds every button: a crash here fails the test
            RangeSight.LOG.info("Range Sight client self-test PASS: found the beacon's 50-block range, every setting works"
                    + " (bad values fall back, reset works, {} checks), settings screen opened", settingsCheck.checks());
            selfTestStage = 2;
            selfTestTicks = 0;
            return;
        }
        if (selfTestStage == 2) {
            // The settings screen was opened at the end of the test: close it again after a second of drawing.
            if (++selfTestTicks >= 20) {
                boolean open = mc.currentScreen instanceof SettingsScreen12;
                mc.displayGuiScreen(null);
                RangeSight.LOG.info("Range Sight client self-test: settings screen {}", open ? "OK" : "was closed early");
                selfTestStage = 5;
            }
            return;
        }
        final IntegratedServer server = mc.getIntegratedServer();
        if (server == null) {
            return;
        }
        if (selfTestStage == 0) {
            if (++selfTestTicks < 40) {
                return;
            }
            config.setAll(true); // the test may start from a broken (reset) config with every range off
            final BlockPos beacon = new BlockPos(MathHelper.floor(mc.player.posX) + 3, MathHelper.floor(mc.player.posY) + 7, MathHelper.floor(mc.player.posZ) + 3);
            final int dim = mc.world.provider.getDimension();
            server.addScheduledTask(() -> {
                WorldServer w = server.getWorld(dim);
                for (int l = 1; l <= 4; l++) {
                    for (int dx = -l; dx <= l; dx++) {
                        for (int dz = -l; dz <= l; dz++) {
                            w.setBlockState(beacon.add(dx, -l, dz), Blocks.IRON_BLOCK.getDefaultState(), 3);
                        }
                    }
                }
                w.setBlockState(beacon, Blocks.BEACON.getDefaultState(), 3);
                BlockPos door = beacon.add(-10, 4, 6);
                w.setBlockState(door.down(), Blocks.STONE.getDefaultState(), 3);
                w.setBlockState(door, Blocks.OAK_DOOR.getDefaultState(), 2);
                net.minecraft.village.Village v = new net.minecraft.village.Village(w);
                v.addVillageDoorInfo(new net.minecraft.village.VillageDoorInfo(door, net.minecraft.util.EnumFacing.EAST, 0));
                w.getVillageCollection().getVillageList().add(v);
            });
            RangeSight.LOG.info("Range Sight client self-test: built a beacon pyramid at {}", beacon);
            selfTestStage = 1;
            selfTestTicks = 0;
        } else if (++selfTestTicks >= 30) {
            scanNow(mc);
            boolean found = false;
            boolean village = false;
            for (RangeShape s : shapes) {
                if (s.type == RangeType.BEACON && Math.round(s.c - s.a) == 101) {
                    found = true;
                }
                village |= s.type == RangeType.VILLAGE && s.kind == RangeShape.Kind.SPHERE && s.d == 32;
            }
            int spot = 0;
            for (RangeShape s : shapes) {
                spot += s.type == RangeType.MOB_SPAWN ? (int) s.d : 0;
            }
            if (spot != 24 + 32 + 128) {
                RangeSight.LOG.error("Range Sight client self-test FAIL: mob spawning distances not shown ({})", spot);
                selfTestStage = 3;
                mc.displayGuiScreen(null);
                return;
            }
            if (found && village) {
                RangeSight.LOG.info("Range Sight client self-test: found the beacon's 50-block range and the village ({} outlines),"
                        + " now the settings", shapes.size());
                final BlockPos at = new BlockPos(mc.player);
                server.addScheduledTask(() -> {
                    WorldServer w = server.getWorld(dim0(mc));
                    for (int i = 0; i < 3; i++) {
                        w.setBlockState(at.add(-6 + 6 * i, 9, 8), Blocks.MOB_SPAWNER.getDefaultState(), 3);
                    }
                });
                settingsCheck = new SettingsCheck();
                selfTestStage = 4;
            } else {
                RangeSight.LOG.error("Range Sight client self-test FAIL: {} not found ({} outlines)", found ? "village" : "beacon range", shapes.size());
                selfTestStage = 3;
                mc.displayGuiScreen(null);
            }
            selfTestTicks = 0;
        }
    }

    private static int dim0(Minecraft mc) {
        return mc.world.provider.getDimension();
    }

    /** What the settings test can see and do on 1.12.2. */
    /** "world/<save folder>", "server/<address>" or "lan/<address>", like the newer versions. */
    private static String worldKey(Minecraft mc) {
        if (mc.getIntegratedServer() != null) {
            return "world/" + mc.getIntegratedServer().getFolderName();
        }
        net.minecraft.client.multiplayer.ServerData server = mc.getCurrentServerData();
        if (server == null || server.serverIP == null) {
            return "server/other";
        }
        String address = server.serverIP.trim().toLowerCase(java.util.Locale.ROOT);
        return server.isOnLAN() ? "lan/" + address.replaceAll(":\\d+$", "") : "server/" + address;
    }

    private static final class Probe12 implements SettingsCheck.Probe {
        private final Minecraft mc;

        Probe12(Minecraft mc) {
            this.mc = mc;
        }

        @Override
        public RangeConfig config() {
            return config;
        }

        @Override
        public Path testDir() {
            return config.dir().resolve("rangesight-settingstest");
        }

        @Override
        public List<RangeShape> rescan() {
            return rescanNow();
        }

        @Override
        public RangeStats stats() {
            return stats;
        }

        @Override
        public int foundTotal() {
            return lastTotal;
        }

        @Override
        public int scans() {
            return scans;
        }

        @Override
        public int lineFrames() {
            return lineFrames;
        }

        @Override
        public int lastLineAlpha() {
            return lastAlpha;
        }

        @Override
        public int ringSegments() {
            return ringSegments;
        }

        @Override
        public int particles() {
            return Fx12.particles;
        }

        @Override
        public int sounds() {
            return Fx12.sounds;
        }

        @Override
        public int messages() {
            return messages;
        }

        @Override
        public int hints() {
            return hints;
        }

        @Override
        public int hudFrames() {
            return Fx12.hudFrames;
        }

        @Override
        public List<HudLayout.Op> hudOps() {
            return HudLayout.build(config, stats, RangeType.availableTypes(VERSION), Fx12::translate,
                    mc.fontRenderer::getStringWidth, mc.fontRenderer.FONT_HEIGHT, guiWidth(), guiHeight());
        }

        @Override
        public int guiWidth() {
            return new net.minecraft.client.gui.ScaledResolution(mc).getScaledWidth();
        }

        @Override
        public int guiHeight() {
            return new net.minecraft.client.gui.ScaledResolution(mc).getScaledHeight();
        }

        @Override
        public void pressKey(RangeType type) {
            switchType(mc, type);
        }

        @Override
        public void pressNextSet() {
            nextSet(mc);
        }

        @Override
        public void pick(double x, double y, double z, boolean hide) {
            net.minecraft.util.math.Vec3d eye = mc.player.getPositionEyes(1f);
            RangeClient12.pick(mc, hide, eye.x, eye.y, eye.z, x - eye.x, y - eye.y, z - eye.z);
        }

        @Override
        public void pressSlice(boolean sneaking) {
            slice(mc, sneaking);
        }

        @Override
        public void pressSlime(boolean sneaking) {
            slime(mc, sneaking);
        }

        @Override
        public void pressPortals(boolean sneaking) {
            portals(mc, sneaking);
        }

        @Override
        public int[] buildPortal(boolean nether, int x, int y, int z, boolean alongX) {
            WorldServer w = mc.getIntegratedServer().getWorld(nether ? -1 : 0);
            BlockPos at = new BlockPos(x, y, z);
            mc.getIntegratedServer().addScheduledTask(() -> {
                for (int i = -1; i <= 2; i++) {
                    for (int j = -1; j <= 3; j++) {
                        boolean frame = i < 0 || i > 1 || j < 0 || j > 2;
                        w.setBlockState(alongX ? at.add(i, j, 0) : at.add(0, j, i), frame ? Blocks.OBSIDIAN.getDefaultState()
                                : Blocks.PORTAL.getDefaultState().withProperty(net.minecraft.block.BlockPortal.AXIS,
                                alongX ? net.minecraft.util.EnumFacing.Axis.X : net.minecraft.util.EnumFacing.Axis.Z), 18);
                    }
                }
            });
            return new int[]{x, y, z};
        }

        @Override
        public void breakPortal(int x, int y, int z, boolean alongX) {
            WorldServer w = mc.getIntegratedServer().getWorld(0);
            mc.getIntegratedServer().addScheduledTask(() -> {
                for (int i = 0; i < 2; i++) {
                    for (int j = 0; j < 3; j++) {
                        w.setBlockState(alongX ? new BlockPos(x + i, y + j, z) : new BlockPos(x, y + j, z + i), Blocks.AIR.getDefaultState(), 18);
                    }
                }
            });
        }

        @Override
        public int[] gameSaysPortal(boolean inNether, int x, int y, int z) { // 1.12.2 can only be asked by moving someone
            return null;
        }

        @Override
        public int[] feet() {
            return new int[]{(int) Math.floor(mc.player.posX), (int) Math.floor(mc.player.posY), (int) Math.floor(mc.player.posZ)};
        }

        @Override
        public boolean gameSaysSlime(int x, int z) { // an empty chunk: nothing is loaded or built for this
            return new net.minecraft.world.chunk.Chunk(mc.getIntegratedServer().getWorld(0), x, z).getRandomWithSeed(987234911L).nextInt(10) == 0;
        }

        @Override
        public void hold(String block) {
            mc.player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, block == null ? net.minecraft.item.ItemStack.EMPTY
                    : new net.minecraft.item.ItemStack(block.equals("beacon") ? Blocks.BEACON : Blocks.MOB_SPAWNER));
        }

        @Override
        public List<RangeShape> preview(boolean down) {
            // up means above every tree: a leaf over the player would be a place for the block
            RangeClient12.preview(mc, mc.player.getPositionEyes(1f).add(new net.minecraft.util.math.Vec3d(0, down ? 0 : 400, 0)), new net.minecraft.util.math.Vec3d(0, down ? -1 : 1, 0));
            scanNow(mc);
            return drawn(mc);
        }

        @Override
        public void openSettings(String page) {
            mc.displayGuiScreen(new SettingsScreen12(null, page));
        }

        @Override
        public String settingsPage() {
            return mc.currentScreen instanceof SettingsScreen12 ? ((SettingsScreen12) mc.currentScreen).page() : null;
        }

        @Override
        public boolean pressSettingsButton(String tipKey) {
            return mc.currentScreen instanceof SettingsScreen12 && ((SettingsScreen12) mc.currentScreen).pressByTip(tipKey);
        }

        @Override
        public void closeScreen() {
            mc.displayGuiScreen(HOLD);   // not to no screen at all: the test tool would close the game
        }

        @Override
        public void log(String message) {
            RangeSight.LOG.info("Range Sight client self-test: " + message);
        }

        @Override
        public void fail(String message) {
            RangeSight.LOG.error("Range Sight client self-test FAIL: settings: " + message);
        }
    }
}
