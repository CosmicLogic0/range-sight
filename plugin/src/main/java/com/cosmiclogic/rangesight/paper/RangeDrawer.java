package com.cosmiclogic.rangesight.paper;

import com.cosmiclogic.logiclib.paper.LogicVersion;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Finds range sources near a player and draws their outlines with LogicLib particles.
 * Spheres are drawn as one circle at the player's height (the slice you are standing in),
 * squares as one ring at the player's height, so the edge is always where you are.
 */
final class RangeDrawer {

    /** Trial spawner default "required_player_range" (vanilla 1.21). */
    static final int TRIAL_SPAWNER_DEFAULT_RANGE = 14;
    /** Vault: a player within this many blocks makes it "active" (vanilla 1.21). */
    static final int VAULT_ACTIVATION_RANGE = 4;

    private static final Set<String> BEACON_BASE = new HashSet<>(Arrays.asList(
            "IRON_BLOCK", "GOLD_BLOCK", "EMERALD_BLOCK", "DIAMOND_BLOCK", "NETHERITE_BLOCK"));
    private static final Set<String> CONDUIT_FRAME = new HashSet<>(Arrays.asList(
            "PRISMARINE", "PRISMARINE_BRICKS", "SEA_LANTERN", "DARK_PRISMARINE"));

    final RangeSightPlugin plugin;
    private final Map<UUID, Scan> scans = new HashMap<>();
    private volatile PluginSettings settings = new PluginSettings();

    RangeDrawer(RangeSightPlugin plugin) {
        this.plugin = plugin;
    }

    void settings(PluginSettings settings) {
        this.settings = settings;
        scans.clear();
        slimes.clear();
    }

    /** Most particles per player per redraw, so big bases can't flood a player's game. */
    static final int MAX_POINTS = 2500;

    /** Draws the player's chosen ranges in their own style (1.2.0). Returns how many particles were sent. */
    int draw(Player player, Set<RangeType> types, PlayerPrefs prefs, Spot spot, Spot own) {
        Location eye = player.getLocation();
        double y = eye.getY() + 0.15;
        World world = player.getWorld();
        if (!prefs.picks.isEmpty()) {
            prefs.picks.forgetBroken(world);
        }
        types = prefs.picks.types(types, world.getName()); // only picked blocks (1.9.0): nothing else is drawn
        Scan scan = scan(player, types, prefs.nearest, prefs.picks);
        Pen pen = new Pen(player, prefs, settings.farParticles);
        drawSources(pen, scan.sources, types, prefs, y);
        if (types.contains(RangeType.SPAWN_CHUNKS)) {
            int[] chunks = spawnChunks(world);
            if (chunks != null) {
                pen.square(chunks[0] * 16, chunks[1] * 16, (chunks[2] + 1) * 16, (chunks[3] + 1) * 16, y,
                        prefs.color(RangeType.SPAWN_CHUNKS));
            }
        }
        if (types.contains(RangeType.CUSTOM)) {
            drawSources(pen, ownSource(own, prefs, world.getName()), types, prefs, y);
        }
        if (types.contains(RangeType.MOB_SPAWN)) { // last: the biggest circles must not use up the particle limit
            drawSources(pen, spotSources(spot, world.getName()), types, prefs, y);
        }
        return pen.points;
    }

    /** The mob spawning distances around a picked spot (1.6.0); nothing if it was picked in another world. */
    static List<Source> spotSources(Spot spot, String world) {
        List<Source> out = new ArrayList<>();
        if (spot != null && spot.world.equals(world)) {
            out.add(Source.sphere(RangeType.MOB_SPAWN, spot.x, spot.y, spot.z, RangeMath.MOB_SPAWN_MIN, null));
            Source random = Source.sphere(RangeType.MOB_SPAWN, spot.x, spot.y, spot.z, RangeMath.MOB_DESPAWN_RANDOM, null);
            random.dark = true;
            out.add(random);
            out.add(Source.sphere(RangeType.MOB_SPAWN, spot.x, spot.y, spot.z, RangeMath.MOB_DESPAWN_INSTANT, null));
        }
        return out;
    }

    /** The player's own range around their spot (1.7.0); nothing if it was picked in another world. */
    static List<Source> ownSource(Spot spot, PlayerPrefs prefs, String world) {
        List<Source> out = new ArrayList<>();
        if (spot != null && spot.world.equals(world)) {
            int r = prefs.radius;
            boolean corner = prefs.middle.equals("corner");
            double x = spot.x + (corner ? 0.5 : 0);
            double z = spot.z + (corner ? 0.5 : 0);
            // Height 0: as far up and down as to the sides. Otherwise that many blocks up from the ground.
            double low = prefs.height == 0 ? spot.y - r : spot.y;
            double high = prefs.height == 0 ? spot.y + r : spot.y + prefs.height;
            Source s;
            switch (prefs.area) {
                case "blocks":
                    s = Source.sphere(RangeType.CUSTOM, x, spot.y, z, corner ? r : r + 0.5, null);
                    s.kind = Kind.CIRCLE;
                    s.blocks = BlockCircle.cells(r, corner);
                    s.shift = corner ? 0.5 : 0;
                    break;
                case "circle":
                    s = Source.sphere(RangeType.CUSTOM, x, spot.y, z, r, null);
                    s.kind = Kind.CIRCLE;
                    break;
                case "cylinder":
                    s = Source.sphere(RangeType.CUSTOM, x, spot.y, z, r, null);
                    s.kind = Kind.CYLINDER;
                    s.minY = low;
                    s.maxY = high;
                    break;
                case "cube":
                    s = Source.square(RangeType.CUSTOM, x - r, z - r, x + r, z + r, low);
                    s.maxY = high;
                    break;
                default:
                    s = Source.sphere(RangeType.CUSTOM, x, spot.y, z, r, null);
            }
            out.add(s);
        }
        return out;
    }

    /**
     * The block in the player's hand and their planned ones (1.10.0), and the ranges of the same kind that are there
     * already. Returns how many particles were sent.
     */
    int drawPreview(Player player, List<Source> sources, PlayerPrefs prefs) {
        Pen pen = new Pen(player, prefs, settings.farParticles);
        drawSources(pen, sources, EnumSet.allOf(RangeType.class), prefs, player.getLocation().getY() + 0.15);
        return pen.points;
    }

    // ---------------------------------------------------------------- nether portals (1.13.0)

    static final int PORTAL = 0xB45CFF;
    /** Only this much of the search area's edge is drawn: 48 blocks around the player. */
    private static final double PORTAL_NEAR = 48;

    /** Minecraft before 1.16.2 looks 128 blocks far in the Nether too. */
    static boolean oldPortals() {
        return !com.cosmiclogic.logiclib.paper.LogicVersion.current().isAtLeast(1, 16, 2);
    }

    /** The matching spot of a portal, and the edge of the area where the game looks for the other one. Returns how many particles were sent. */
    int drawPortal(Player player, PortalSpot spot, PlayerPrefs prefs) {
        Location at = player.getLocation();
        Pen pen = new Pen(player, prefs, settings.farParticles);
        drawPortal(pen, spot, oldPortals(), prefs.portalArea, at.getX(), at.getY() + 0.15, at.getZ());
        return pen.points;
    }

    static void drawPortal(Pen pen, PortalSpot spot, boolean old, boolean area, double px, double y, double pz) {
        int x = spot.matchX();
        int z = spot.matchZ();
        if (Math.hypot(x - px, z - pz) <= PORTAL_NEAR) {
            pen.box(x, spot.matchY(), z, x + 1, spot.matchY() + 3, z + 1, PORTAL);
            pen.line(x + 0.5, y, z + 0.5, x + 0.5, y + 6, z + 0.5, PORTAL); // easy to see from the player's height
        }
        if (area) {
            int r = spot.reach(old);
            for (double i = -r; i <= r + 1; i++) {
                for (int side = 0; side < 4; side++) {
                    double ex = side == 0 ? x - r : side == 1 ? x + r + 1 : x + i;
                    double ez = side == 2 ? z - r : side == 3 ? z + r + 1 : z + i;
                    if (Math.abs(ex - px) <= PORTAL_NEAR && Math.abs(ez - pz) <= PORTAL_NEAR) {
                        pen.point(ex, y, ez, darker(PORTAL));
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- slime chunks (1.12.0)

    /** The color of slime chunks; the best place for a farm is darker. */
    static final int SLIME = 0x5CFF5C;
    private final Map<UUID, SlimeSpots.Area> slimeBest = new HashMap<>();
    private final Map<String, SlimeSpots> slimes = new HashMap<>();

    /** The slime chunks of a world, or null where the game has none (the Nether and the End). */
    SlimeSpots slimes(World world) {
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return null;
        }
        return slimes.computeIfAbsent(world.getName(), name -> new SlimeSpots(world.getSeed(), slimeSeed(
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("spigot.yml")), name)));
    }

    /** Spigot's own setting: "seed-slime" for this world, or for all of them. */
    static long slimeSeed(org.bukkit.configuration.ConfigurationSection spigot, String world) {
        return spigot.getLong("world-settings." + world + ".seed-slime", spigot.getLong("world-settings.default.seed-slime", SlimeSpots.GAME));
    }

    /**
     * The best place for a slime farm. It stays the same while the player walks there; again = look again from here.
     */
    SlimeSpots.Area slimeBest(Player player, SlimeSpots all, PlayerPrefs prefs, boolean again) {
        Location at = player.getLocation();
        SlimeSpots.Area best = slimeBest.get(player.getUniqueId());
        if (again || best == null || best.of != all || best.size != prefs.slimeFarm
                || best.distance(at.getX(), at.getZ()) > (SlimeSpots.SEARCH + 1) * 16 * 1.5) {
            best = all.best(at.getX(), at.getZ(), prefs.slimeFarm);
            slimeBest.put(player.getUniqueId(), best);
        }
        return best;
    }

    /** Draws the slime chunks around the player at their height. Returns how many particles were sent. */
    int drawSlimes(Player player, SlimeSpots all, PlayerPrefs prefs) {
        Location at = player.getLocation();
        Pen pen = new Pen(player, prefs, settings.farParticles);
        drawSlimes(pen, all.around(at.getX(), at.getZ(), prefs.slimeRadius), prefs.slimeBest ? slimeBest(player, all, prefs, false) : null, at.getY() + 0.15);
        return pen.points;
    }

    static void drawSlimes(Pen pen, List<SlimeSpots.Area> chunks, SlimeSpots.Area best, double y) {
        if (best != null) { // two lines above each other, so it doesn't look like one more chunk
            for (int up = 0; up <= 1; up++) {
                pen.square(best.x * 16, best.z * 16, (best.x + best.size) * 16, (best.z + best.size) * 16, y + up, darker(SLIME));
            }
        }
        for (SlimeSpots.Area c : chunks) { // nearest first, in case there are more particles than allowed
            pen.square(c.x * 16 + 0.2, c.z * 16 + 0.2, c.x * 16 + 15.8, c.z * 16 + 15.8, y, SLIME);
        }
    }

    /** For the line above the hotbar. */
    String slimeText(Player player, SlimeSpots all, PlayerPrefs prefs) {
        Location at = player.getLocation();
        String text = all.text(at.getX(), at.getY(), at.getZ());
        return prefs.slimeBest ? text + "  " + SlimeSpots.bestText(slimeBest(player, all, prefs, false), at.getX(), at.getZ()) : text;
    }

    private Scan scan(Player player, Set<RangeType> types, int nearest, Picks picks) {
        World world = player.getWorld();
        Scan scan = scans.get(player.getUniqueId());
        long now = System.currentTimeMillis();
        if (scan == null || now - scan.time > settings.rescanMs || !scan.world.equals(world.getName()) || !scan.types.equals(types)
                || scan.nearest != nearest || !scan.picks.equals(picks.toString())) {
            scan = new Scan(world.getName(), now, findSources(world, player.getLocation(), types.contains(RangeType.RAID), types, nearest, picks),
                    types, nearest, picks.toString());
            scans.put(player.getUniqueId(), scan);
        }
        return scan;
    }

    /** Puts every source's outline on the pen (also used by the self-test with no player). */
    static void drawSources(Pen pen, List<Source> sources, Set<RangeType> types, PlayerPrefs prefs, double y) {
        boolean full = prefs.shape.equals("full");
        boolean sliced = !prefs.slice.equals("off");
        int sliceY = sliceY(prefs, y - 0.15);
        for (Source s : sources) {
            if (!types.contains(s.type)) {
                continue;
            }
            int color = s.dark ? darker(prefs.color(s.type)) : prefs.color(s.type);
            if (sliced && s.round()) {
                pen.slice(s.at(sliceY), sliceY + 0.15, color);
                continue;
            }
            switch (s.kind) {
                case SQUARE:
                    if (y >= s.minY && y <= s.maxY) {
                        pen.square(s.x1, s.z1, s.x2, s.z2, y, color);
                    }
                    if (full) {
                        pen.square(s.x1, s.z1, s.x2, s.z2, s.minY, color);
                        if (s.maxY < Double.MAX_VALUE) {
                            pen.square(s.x1, s.z1, s.x2, s.z2, s.maxY, color);
                        }
                    }
                    break;
                case CIRCLE:
                    if (s.blocks == null) {
                        pen.circle(s.cx, s.cy + 0.15, s.cz, s.radius, color);
                    } else {
                        for (int[] c : s.blocks) { // one particle on every block to place
                            pen.point(s.cx - s.shift + c[0], s.cy + 0.15, s.cz - s.shift + c[1], color);
                        }
                    }
                    break;
                case CYLINDER:
                    if (y >= s.minY && y <= s.maxY) {
                        pen.circle(s.cx, y, s.cz, s.radius, color);
                    }
                    if (full) {
                        pen.circle(s.cx, s.minY, s.cz, s.radius, color);
                        pen.circle(s.cx, s.maxY, s.cz, s.radius, color);
                    }
                    break;
                case SPHERE:
                    double r = RangeMath.sliceRadius(s.radius, y - s.cy);
                    if (r > 0.5) {
                        pen.circle(s.cx, y, s.cz, r, color);
                    }
                    if (full) {
                        for (int i = -2; i <= 2; i++) {
                            double dy = s.radius * i / 3.0;
                            pen.circle(s.cx, s.cy + dy, s.cz, RangeMath.sliceRadius(s.radius, dy), color);
                        }
                    }
                    break;
                case AREA:
                    pen.lines(s.area.ring(y), color);
                    if (full) {
                        pen.lines(s.area.edges(), color);
                    }
                    break;
                case BOX:
                    pen.box(s.x1, s.minY, s.z1, s.x2, s.maxY, s.z2, color);
                    break;
                default:
                    break;
            }
        }
        for (int i = 1; sliced && i <= prefs.layers; i++) { // last, so the particle limit leaves these out first
            for (Source s : sources) {
                if (types.contains(s.type) && s.round()) {
                    int color = darker(s.dark ? darker(prefs.color(s.type)) : prefs.color(s.type));
                    pen.slice(s.at(sliceY + i * prefs.gap), sliceY + i * prefs.gap + 0.15, color);
                    pen.slice(s.at(sliceY - i * prefs.gap), sliceY - i * prefs.gap + 0.15, color);
                }
            }
        }
    }

    /** The height round ranges are cut at (1.11.0): the player's feet, or the one they fixed. */
    static int sliceY(PlayerPrefs prefs, double feet) {
        return prefs.slice.equals("fixed") ? prefs.sliceY : (int) Math.floor(feet + 0.01);
    }

    /** "Spawners at Y 64: 31 blocks wide, 797 blocks" for the nearest round range, or null if there is none. */
    String sliceText(Player player, Set<RangeType> types, PlayerPrefs prefs, Spot spot, Spot own) {
        String world = player.getWorld().getName();
        List<Source> all = new ArrayList<>(scan(player, prefs.picks.types(types, world), prefs.nearest, prefs.picks).sources);
        if (types.contains(RangeType.CUSTOM)) {
            all.addAll(ownSource(own, prefs, world));
        }
        if (types.contains(RangeType.MOB_SPAWN)) {
            all.addAll(spotSources(spot, world));
        }
        return sliceText(all, sliceY(prefs, player.getLocation().getY()));
    }

    static String sliceText(List<Source> nearestFirst, int y) {
        for (Source s : nearestFirst) {
            if (s.round()) {
                BlockSlice slice = s.at(y);
                return s.type.label + " at Y " + y + ": " + (slice == null || slice.blocks == 0 ? "nothing in range"
                        : slice.width + " blocks wide, " + slice.blocks + " blocks");
            }
        }
        return null;
    }

    /** The action-bar summary: count per type, a check mark when the player is inside one. Null before the first scan. */
    String summary(Player player, Set<RangeType> types, PlayerPrefs prefs, Spot spot, Spot own) {
        Scan scan = scans.get(player.getUniqueId());
        if (scan == null) {
            return null;
        }
        types = prefs.picks.types(types, player.getWorld().getName());
        Location at = player.getLocation();
        StringBuilder sb = new StringBuilder();
        for (RangeType t : RangeType.values()) {
            if (!types.contains(t)) {
                continue;
            }
            int count = 0;
            boolean inside = false;
            for (Source s : scan.sources) {
                if (s.type != t || s.kind == Kind.BOX || s.dark) {
                    continue;
                }
                count++;
                inside |= s.contains(at);
            }
            if (t == RangeType.SPAWN_CHUNKS) {
                int[] c = spawnChunks(player.getWorld());
                count = c == null ? 0 : 1;
                inside = c != null && (at.getBlockX() >> 4) >= c[0] && (at.getBlockX() >> 4) <= c[2]
                        && (at.getBlockZ() >> 4) >= c[1] && (at.getBlockZ() >> 4) <= c[3];
            }
            if (t == RangeType.MOB_SPAWN) { // a check mark = within 24 blocks of the spot, where nothing spawns
                List<Source> spheres = spotSources(spot, player.getWorld().getName());
                count = spheres.isEmpty() ? 0 : 1;
                inside = !spheres.isEmpty() && spheres.get(0).contains(at);
            }
            if (t == RangeType.CUSTOM) {
                List<Source> mine = ownSource(own, prefs, player.getWorld().getName());
                count = mine.size();
                inside = !mine.isEmpty() && mine.get(0).contains(at);
            }
            if (sb.length() > 0) {
                sb.append("§7  ");
            }
            sb.append(Effects.legacyColor(prefs.color(t))).append("■ ");
            if (!prefs.compact) {
                sb.append(t.label).append(": ");
            }
            sb.append(inside ? "✔" : String.valueOf(count));
        }
        if (prefs.picks.only(player.getWorld().getName())) {
            sb.append("§7  only picked blocks");
        } else if (prefs.picks.count(true) > 0) {
            sb.append("§7  ").append(prefs.picks.count(true)).append(" hidden");
        }
        if (!prefs.slice.equals("off")) {
            String size = sliceText(player, types, prefs, spot, own);
            if (size != null) {
                sb.append("§7  ").append(size);
            }
        }
        return sb.toString();
    }

    static int darker(int rgb) {
        int r = (rgb >> 16 & 0xFF) * 3 / 5;
        int g = (rgb >> 8 & 0xFF) * 3 / 5;
        int b = (rgb & 0xFF) * 3 / 5;
        return r << 16 | g << 8 | b;
    }

    /** Puts particles along shapes, evenly spaced by the player's spacing, up to {@link #MAX_POINTS}. */
    static class Pen {
        final Player player;
        final PlayerPrefs prefs;
        final boolean far;
        int points;

        Pen(Player player, PlayerPrefs prefs, boolean far) {
            this.player = player;
            this.prefs = prefs;
            this.far = far;
        }

        void point(double x, double y, double z, int rgb) {
            if (points < MAX_POINTS) {
                points++;
                if (player != null) {
                    Effects.point(player, x, y, z, rgb, prefs, far);
                }
            }
        }

        void line(double x1, double y1, double z1, double x2, double y2, double z2, int rgb) {
            double dx = x2 - x1;
            double dy = y2 - y1;
            double dz = z2 - z1;
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            int n = Math.max(1, (int) Math.ceil(len / Math.max(0.25, prefs.spacing)));
            for (int i = 0; i <= n; i++) {
                double t = (double) i / n;
                point(x1 + dx * t, y1 + dy * t, z1 + dz * t, rgb);
            }
        }

        /** Lines as x1,y1,z1,x2,y2,z2. */
        void lines(double[] seg, int rgb) {
            for (int i = 0; i + 5 < seg.length; i += 6) {
                line(seg[i], seg[i + 1], seg[i + 2], seg[i + 3], seg[i + 4], seg[i + 5], rgb);
            }
        }

        void square(double x1, double z1, double x2, double z2, double y, int rgb) {
            line(x1, y, z1, x2, y, z1, rgb);
            line(x2, y, z1, x2, y, z2, rgb);
            line(x2, y, z2, x1, y, z2, rgb);
            line(x1, y, z2, x1, y, z1, rgb);
        }

        /** The 128-block mob distance gets wider gaps (2 blocks), so one circle can't use up the particle limit. */
        private double gap(double r) {
            return Math.max(Math.max(0.25, prefs.spacing), r > RangeMath.RAID_RANGE ? r / 64 : 0);
        }

        /** The edge of the blocks in range: a particle at every corner and evenly along the longer parts. */
        void slice(BlockSlice slice, double y, int rgb) {
            if (slice == null) {
                return;
            }
            double gap = gap(slice.width / 2.0);
            for (int[] l : slice.lines) {
                double len = Math.abs(l[2] - l[0]) + Math.abs(l[3] - l[1]);
                int n = Math.max(1, (int) Math.ceil(len / gap));
                for (int i = 0; i < n; i++) {
                    point(l[0] + (l[2] - l[0]) * (double) i / n, y, l[1] + (l[3] - l[1]) * (double) i / n, rgb);
                }
            }
        }

        void circle(double cx, double y, double cz, double r, int rgb) {
            if (r <= 0) {
                return;
            }
            double gap = gap(r);
            int n = Math.max(12, (int) Math.ceil(2 * Math.PI * r / gap));
            for (int i = 0; i < n; i++) {
                double a = 2 * Math.PI * i / n;
                point(cx + Math.cos(a) * r, y, cz + Math.sin(a) * r, rgb);
            }
        }

        void box(double x1, double y1, double z1, double x2, double y2, double z2, int rgb) {
            square(x1, z1, x2, z2, y1, rgb);
            square(x1, z1, x2, z2, y2, rgb);
            line(x1, y1, z1, x1, y2, z1, rgb);
            line(x2, y1, z1, x2, y2, z1, rgb);
            line(x2, y1, z2, x2, y2, z2, rgb);
            line(x1, y1, z2, x1, y2, z2, rgb);
        }
    }

    void forget(UUID player) {
        slimeBest.remove(player);
        scans.remove(player);
    }

    /** All range sources near a location for the given types, nearest first (at most {@code nearest} of each, 0 = all, and max-outlines). */
    List<Source> findSources(World world, Location at, boolean raids, Set<RangeType> types, int nearest) {
        return findSources(world, at, raids, types, nearest, new Picks());
    }

    /** The same, without the blocks this player doesn't want to see (1.9.0). */
    List<Source> findSources(World world, Location at, boolean raids, Set<RangeType> types, int nearest, Picks picks) {
        PluginSettings settings = this.settings;
        int pcx = at.getBlockX() >> 4;
        int pcz = at.getBlockZ() >> 4;
        List<Source> found = new ArrayList<>();

        for (int cx = pcx - settings.scanChunks; cx <= pcx + settings.scanChunks; cx++) {
            for (int cz = pcz - settings.scanChunks; cz <= pcz + settings.scanChunks; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    continue;
                }
                for (BlockState state : world.getChunkAt(cx, cz).getTileEntities()) {
                    addSource(world, state, found);
                }
            }
        }
        if (raids) {
            addRaids(world, found);
        }
        if (types == null || types.contains(RangeType.VILLAGE)) {
            addVillages(world, at, (settings.scanChunks + 4) * 16, found);
        }

        if (types != null) {
            found.removeIf(s -> !types.contains(s.type)); // only what the player asked for counts toward the limit
        }
        found.sort((a, b) -> Double.compare(a.distanceSq(at), b.distanceSq(at)));
        found = nearestOfEach(picks.filter(found, world.getName()), nearest);
        int max = nearest < 0 ? Integer.MAX_VALUE : settings.maxOutlines; // -1 = really all of them
        return found.size() > max ? new ArrayList<>(found.subList(0, max)) : found;
    }

    /** Keeps the nearest {@code n} blocks of each range (0 = all). A spawner's sphere and spawn box count as one block. */
    static List<Source> nearestOfEach(List<Source> nearestFirst, int n) {
        if (n <= 0) {
            return nearestFirst;
        }
        List<Source> out = new ArrayList<>();
        int[] kept = new int[RangeType.values().length];
        Set<String> chosen = new HashSet<>();
        for (Source s : nearestFirst) {
            String block = s.type + ":" + Math.round(s.cx * 2) + ":" + Math.round(s.cy * 2) + ":" + Math.round(s.cz * 2);
            if (!chosen.contains(block)) {
                if (kept[s.type.ordinal()] >= n) {
                    continue;
                }
                kept[s.type.ordinal()]++;
                chosen.add(block);
            }
            out.add(s);
        }
        return out;
    }

    private void addSource(World world, BlockState state, List<Source> out) {
        String name = state.getType().name();
        int x = state.getX();
        int y = state.getY();
        int z = state.getZ();
        switch (name) {
            case "BEACON": {
                int range = RangeMath.beaconRange(beaconLevels(world, x, y, z));
                if (range > 0) {
                    // Vanilla: x/z from beacon - range to beacon + 1 + range, from beacon y - range up to the sky.
                    out.add(Source.square(RangeType.BEACON, x - range, z - range, x + 1 + range, z + 1 + range, y - range));
                }
                break;
            }
            case "CONDUIT": {
                int range = RangeMath.conduitRange(conduitFrames(world, x, y, z));
                if (range > 0) {
                    out.add(Source.sphere(RangeType.CONDUIT, x + 0.5, y + 0.5, z + 0.5, range, null));
                }
                break;
            }
            case "SPAWNER":
            case "MOB_SPAWNER": {
                int playerRange = RangeMath.SPAWNER_DEFAULT_PLAYER_RANGE;
                int spawnRange = RangeMath.SPAWNER_DEFAULT_SPAWN_RANGE;
                if (state instanceof CreatureSpawner) {
                    try {
                        playerRange = ((CreatureSpawner) state).getRequiredPlayerRange();
                        spawnRange = ((CreatureSpawner) state).getSpawnRange();
                    } catch (Throwable ignored) {
                        // Older API: keep the defaults.
                    }
                }
                out.add(Source.sphere(RangeType.SPAWNER, x + 0.5, y + 0.5, z + 0.5, playerRange, null));
                out.add(Source.box(RangeType.SPAWNER, x + 0.5 - spawnRange, y - 1, z + 0.5 - spawnRange,
                        x + 0.5 + spawnRange, y + 2, z + 0.5 + spawnRange));
                break;
            }
            case "TRIAL_SPAWNER": {
                int range = TRIAL_SPAWNER_DEFAULT_RANGE;
                try {
                    // Paper 1.21+: org.bukkit.block.TrialSpawner#getRequiredPlayerRange (newer than our compile API).
                    Object value = state.getClass().getMethod("getRequiredPlayerRange").invoke(state);
                    if (value instanceof Integer && (Integer) value > 0) {
                        range = (Integer) value;
                    }
                } catch (Throwable ignored) {
                    // Keep the vanilla default.
                }
                out.add(Source.sphere(RangeType.TRIAL, x + 0.5, y + 0.5, z + 0.5, range, null));
                break;
            }
            case "VAULT":
                out.add(Source.sphere(RangeType.TRIAL, x + 0.5, y + 0.5, z + 0.5, VAULT_ACTIVATION_RANGE, null));
                break;
            case "SCULK_SENSOR":
            case "CALIBRATED_SCULK_SENSOR":
                out.add(Source.sphere(RangeType.SCULK, x + 0.5, y + 0.5, z + 0.5,
                        RangeMath.sculkSensorRange(name.startsWith("CALIBRATED")), null));
                break;
            case "SCULK_SHRIEKER":
                out.add(Source.sphere(RangeType.SCULK, x + 0.5, y + 0.5, z + 0.5, RangeMath.SHRIEKER_LISTEN_RANGE, null));
                Source dark = Source.sphere(RangeType.SCULK, x + 0.5, y + 0.5, z + 0.5, RangeMath.SHRIEKER_DARKNESS_RANGE, null);
                dark.dark = true; // the shrieker's Darkness reach: a darker sculk color
                out.add(dark);
                break;
            default:
                break;
        }
    }

    static int beaconLevels(World world, int x, int y, int z) {
        int levels = 0;
        for (int level = 1; level <= 4; level++) {
            int by = y - level;
            if (by < -64) {
                break;
            }
            for (int bx = x - level; bx <= x + level; bx++) {
                for (int bz = z - level; bz <= z + level; bz++) {
                    if (!BEACON_BASE.contains(world.getBlockAt(bx, by, bz).getType().name())) {
                        return levels;
                    }
                }
            }
            levels = level;
        }
        return levels;
    }

    static int conduitFrames(World world, int x, int y, int z) {
        int count = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (RangeMath.isConduitFramePosition(dx, dy, dz)
                            && CONDUIT_FRAME.contains(world.getBlockAt(x + dx, y + dy, z + dz).getType().name())) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    /** Raids exist from 1.14; the API is newer than what we compile against, so use reflection. */
    private static void addRaids(World world, List<Source> out) {
        try {
            Method getRaids = world.getClass().getMethod("getRaids");
            Object raids = getRaids.invoke(world);
            if (!(raids instanceof Collection)) {
                return;
            }
            for (Object raid : (Collection<?>) raids) {
                Object loc = raid.getClass().getMethod("getLocation").invoke(raid);
                if (loc instanceof Location) {
                    Location l = (Location) loc;
                    out.add(Source.sphere(RangeType.RAID, l.getX(), l.getY(), l.getZ(), RangeMath.RAID_RANGE, null));
                }
            }
        } catch (Throwable ignored) {
            // No raids on this version.
        }
    }

    /**
     * Villages from 1.14: every 16-block section with a claimed bed, workstation or bell, and the sections around it.
     * The server API can't list those, but each villager remembers the ones it claimed, so the villagers near the
     * player are asked. Reflection: the API is newer than what we compile against.
     */
    private static void addVillages(World world, Location at, int reach, List<Source> out) {
        try {
            Class<?> key = Class.forName("org.bukkit.entity.memory.MemoryKey");
            Method getMemory = org.bukkit.entity.LivingEntity.class.getMethod("getMemory", key);
            List<Object> keys = new ArrayList<>();
            for (String name : new String[]{"HOME", "JOB_SITE", "MEETING_POINT"}) {
                keys.add(key.getField(name).get(null));
            }
            Set<Long> claimed = new HashSet<>();
            for (org.bukkit.entity.Villager v : world.getEntitiesByClass(org.bukkit.entity.Villager.class)) {
                Location l = v.getLocation();
                if (Math.abs(l.getX() - at.getX()) > reach || Math.abs(l.getZ() - at.getZ()) > reach) {
                    continue;
                }
                for (Object k : keys) {
                    Object spot = getMemory.invoke(v, k);
                    if (spot instanceof Location && world.equals(((Location) spot).getWorld())) {
                        Location p = (Location) spot;
                        claimed.add(SectionArea.pack(p.getBlockX() >> 4, p.getBlockY() >> 4, p.getBlockZ() >> 4));
                    }
                }
            }
            for (SectionArea area : SectionArea.split(SectionArea.around(claimed), null)) {
                out.add(Source.area(RangeType.VILLAGE, area));
            }
        } catch (Throwable ignored) {
            // No such villages on this version.
        }
    }

    static int[] spawnChunks(World world) {
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return null;
        }
        LogicVersion v = LogicVersion.current();
        int[] version = {v.major, v.minor, v.patch};
        int radius = 2;
        if (v.isAtLeast(1, 20, 5)) {
            try {
                String value = world.getGameRuleValue("spawnChunkRadius");
                if (value != null) {
                    radius = Integer.parseInt(value.trim());
                }
            } catch (Throwable ignored) {
                // Keep the default.
            }
        } else {
            try {
                if (!world.getKeepSpawnInMemory()) {
                    return null;
                }
            } catch (Throwable ignored) {
                // Assume kept.
            }
        }
        Location spawn = world.getSpawnLocation();
        return RangeMath.spawnChunks(version, spawn.getBlockX(), spawn.getBlockZ(), radius);
    }

    private static final class Scan {
        final String world;
        final long time;
        final List<Source> sources;
        final Set<RangeType> types;
        final int nearest;
        final String picks;

        Scan(String world, long time, List<Source> sources, Set<RangeType> types, int nearest, String picks) {
            this.nearest = nearest;
            this.picks = picks;
            this.world = world;
            this.time = time;
            this.sources = sources;
            this.types = types.isEmpty() ? EnumSet.noneOf(RangeType.class) : EnumSet.copyOf(types);
        }
    }

    enum Kind { SQUARE, SPHERE, BOX, AREA, CIRCLE, CYLINDER }

    static final class Source {
        RangeType type;
        /** A circle made of blocks (1.7.0): x, z steps from its middle block, which is {@link #shift} from the middle. */
        List<int[]> blocks;
        double shift;
        Kind kind;
        double x1, z1, x2, z2, minY, maxY;
        double cx, cy, cz, radius;
        Color color;
        /** Drawn in a darker shade of the type's color (a shrieker's Darkness). */
        boolean dark;
        SectionArea area;

        /** A sphere or a tall cylinder: what the slice view cuts. */
        boolean round() {
            return kind == Kind.SPHERE || kind == Kind.CYLINDER;
        }

        /**
         * The blocks in range at one height (1.11.0), or null if there are none. The game measures to a player's or mob's
         * feet for most ranges, but to the middle of a block for sculk and conduits (and for a player's own range).
         */
        BlockSlice at(int y) {
            if (kind == Kind.CYLINDER) {
                return y + 0.5 < minY || y + 0.5 > maxY ? null : new BlockSlice(cx, cz, radius, 0);
            }
            boolean middle = type == RangeType.SCULK || type == RangeType.CONDUIT || type == RangeType.CUSTOM;
            double dy = y + (middle ? 0.5 : 0) - cy;
            return Math.abs(dy) > radius ? null : new BlockSlice(cx, cz, radius, dy);
        }

        static Source area(RangeType type, SectionArea area) {
            Source s = box(type, area.minX, area.minY, area.minZ, area.maxX, area.maxY, area.maxZ);
            s.kind = Kind.AREA;
            s.area = area;
            return s;
        }

        static Source square(RangeType type, double x1, double z1, double x2, double z2, double minY) {
            Source s = new Source();
            s.type = type;
            s.kind = Kind.SQUARE;
            s.x1 = x1;
            s.z1 = z1;
            s.x2 = x2;
            s.z2 = z2;
            s.minY = minY;
            s.maxY = Double.MAX_VALUE;
            s.cx = (x1 + x2) / 2;
            s.cy = minY;
            s.cz = (z1 + z2) / 2;
            return s;
        }

        static Source sphere(RangeType type, double cx, double cy, double cz, double radius, Color color) {
            Source s = new Source();
            s.type = type;
            s.kind = Kind.SPHERE;
            s.cx = cx;
            s.cy = cy;
            s.cz = cz;
            s.radius = radius;
            s.color = color;
            return s;
        }

        static Source box(RangeType type, double x1, double y1, double z1, double x2, double y2, double z2) {
            Source s = new Source();
            s.type = type;
            s.kind = Kind.BOX;
            s.x1 = x1;
            s.minY = y1;
            s.z1 = z1;
            s.x2 = x2;
            s.maxY = y2;
            s.z2 = z2;
            s.cx = (x1 + x2) / 2;
            s.cy = (y1 + y2) / 2;
            s.cz = (z1 + z2) / 2;
            return s;
        }

        @Override
        public String toString() {
            switch (kind) {
                case SQUARE:
                    return type.id + " square " + (int) Math.round((x2 - x1 - 1) / 2);
                case SPHERE:
                    return type.id + " sphere " + (int) radius;
                case AREA:
                    return type.id + " area " + area.size();
                default:
                    return type.id + " box " + (int) Math.round((x2 - x1) / 2);
            }
        }

        /** The player is inside this range (squares: within the area at any height above minY). */
        boolean contains(Location at) {
            if (kind == Kind.AREA) {
                return area.contains(at.getX(), at.getY(), at.getZ());
            }
            if (kind == Kind.CYLINDER && (at.getY() < minY || at.getY() > maxY)) {
                return false;
            }
            if (kind == Kind.SQUARE) {
                return at.getX() >= x1 && at.getX() <= x2 && at.getZ() >= z1 && at.getZ() <= z2 && at.getY() >= minY
                        && at.getY() <= maxY;
            }
            double dx = at.getX() - cx;
            double dy = kind == Kind.CIRCLE || kind == Kind.CYLINDER ? 0 : at.getY() - cy;
            double dz = at.getZ() - cz;
            return dx * dx + dy * dy + dz * dz <= radius * radius;
        }

        double distanceSq(Location at) {
            if (kind == Kind.AREA) {
                double gap = area.distance(at.getX(), at.getY(), at.getZ());
                return gap * gap;
            }
            double dx = cx - at.getX();
            double dy = cy - at.getY();
            double dz = cz - at.getZ();
            return dx * dx + dy * dy + dz * dz;
        }
    }
}
