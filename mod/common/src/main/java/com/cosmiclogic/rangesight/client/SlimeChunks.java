package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Slime chunks (1.12.0): the one chunk in ten where slimes spawn below Y 40 at any time of day. Which chunks those are
 * follows from the world's seed: your own worlds know it, for a server you can type it in the settings. No Minecraft
 * classes, so every version shares it.
 */
public final class SlimeChunks {

    public static final String[] LOOKS = {"outline", "grid", "box"};
    public static final String[] HEIGHTS = {"follow", "top"};
    /** Slimes only spawn in blocks below this height. */
    static final int TOP = 40;
    /** Longest seed that can be typed, like in the game's own box. */
    static final int MAX_SEED = 32;
    private static final String[] DIRECTIONS = {"e", "se", "s", "sw", "w", "nw", "n", "ne"};
    /** A bit inside the chunk, so the lines of two slime chunks next to each other stay apart. */
    private static final double IN = 0.1;
    private static final double LIFT = 0.05;

    /** The square of chunks with the most slime chunks nearby. */
    static final class Spot {
        final int x;
        final int z;
        final int size;
        final int slimes;

        Spot(int x, int z, int size, int slimes) {
            this.x = x;
            this.z = z;
            this.size = size;
            this.slimes = slimes;
        }

        double middleX() {
            return x * 16 + size * 8;
        }

        double middleZ() {
            return z * 16 + size * 8;
        }
    }

    /** The seed of the player's own world, or null on a server. */
    private Long own;
    private boolean overworld;
    private double px;
    private double py;
    private double pz;
    private int bottom;

    private Spot spot;
    private String spotFor;
    private String madeWith;
    private List<RangeShape> made = Collections.emptyList();
    // The last list this was added to, so nothing is copied while nothing changes.
    private List<RangeShape> joinedTo;
    private List<RangeShape> joinedMade;
    private List<RangeShape> joined;

    /** The game's own rule. */
    public static boolean slime(long seed, int x, int z) {
        return new Random(seed + (long) (x * x * 4987142) + (long) (x * 5947611) + (long) (z * z) * 4392871L + (long) (z * 389711)
                ^ 987234911L).nextInt(10) == 0;
    }

    /** What the game makes of a typed seed: a number, or a word turned into one. Null for nothing. */
    static Long seed(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(t);
        } catch (NumberFormatException e) {
            return (long) t.hashCode();
        }
    }

    /** Every tick. */
    void tick(Long ownSeed, boolean inOverworld, double x, double y, double z, int worldBottom) {
        own = ownSeed;
        overworld = inOverworld;
        px = x;
        py = y;
        pz = z;
        bottom = worldBottom;
    }

    /** The world was left. */
    void clear() {
        own = null;
        overworld = false;
        spot = null;
        spotFor = null;
    }

    /** True in the player's own world, where nothing has to be typed. */
    boolean knowsSeed() {
        return own != null;
    }

    Long seedNow(RangeConfig c) {
        return own != null ? own : seed(c.seed());
    }

    /** The key: slime chunks on or off. While sneaking: the best place for a farm, looked for from here. Returns what to say. */
    Object[] press(RangeConfig c, boolean sneaking) {
        if (sneaking) {
            c.slimeBest = !c.slimeBest;
            c.slimeShow |= c.slimeBest;
            spotFor = null;
        } else {
            c.slimeShow = !c.slimeShow;
        }
        c.save();
        if (c.slimeShow && !overworld) {
            return new Object[]{"rangesight.slime.overworld"};
        }
        if (c.slimeShow && seedNow(c) == null) {
            return new Object[]{"rangesight.slime.noseed"};
        }
        if (!sneaking) {
            return new Object[]{"rangesight.slime"};
        }
        Spot at = c.slimeBest ? best(c) : null;
        return at == null ? new Object[]{"rangesight.slime.best"}
                : new Object[]{"rangesight.slime.best.at", at.slimes, at.size, at.size, (int) at.middleX(), (int) at.middleZ()};
    }

    static boolean pressed(RangeConfig c, boolean sneaking) {
        return sneaking ? c.slimeBest : c.slimeShow;
    }

    /** The HUD's lines; empty if there is nothing to say. Every line is a language key, its arguments, and the direction's key last (or null). */
    List<Object[]> text(RangeConfig c) {
        List<Object[]> out = new ArrayList<>();
        if (!c.slimeShow || !c.slimeText || !overworld) {
            return out;
        }
        Long seed = seedNow(c);
        if (seed == null) {
            out.add(new Object[]{"rangesight.hud.slime.noseed"});
            return out;
        }
        int cx = chunk(px);
        int cz = chunk(pz);
        if (slime(seed, cx, cz)) {
            out.add(new Object[]{py < TOP ? "rangesight.hud.slime.here" : "rangesight.hud.slime.above"});
        } else {
            int[] near = nearest(seed, cx, cz);
            if (near != null) {
                out.add(new Object[]{"rangesight.hud.slime.near", (int) Math.ceil(Math.sqrt(gapSq(near[0], near[1], 1))),
                        direction(near[0] * 16 + 8 - px, near[1] * 16 + 8 - pz)});
            }
        }
        Spot at = c.slimeBest ? best(c) : null;
        if (at != null) {
            double gap = gapSq(at.x, at.z, at.size);
            out.add(gap == 0 ? new Object[]{"rangesight.hud.slime.best.here", at.slimes, at.size, at.size}
                    : new Object[]{"rangesight.hud.slime.best", at.slimes, at.size, at.size, (int) Math.ceil(Math.sqrt(gap)),
                    direction(at.middleX() - px, at.middleZ() - pz)});
        }
        return out;
    }

    /** The language key of the direction to go: east is +x, south is +z. */
    static String direction(double dx, double dz) {
        return "rangesight.direction." + DIRECTIONS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
    }

    private static int chunk(double at) {
        return (int) Math.floor(at / 16);
    }

    /** Squared distance from the player to the edge of a square of chunks, 0 inside it. */
    private double gapSq(int x, int z, int size) {
        double dx = Math.max(0, Math.max(x * 16 - px, px - (x + size) * 16));
        double dz = Math.max(0, Math.max(z * 16 - pz, pz - (z + size) * 16));
        return dx * dx + dz * dz;
    }

    private int[] nearest(long seed, int cx, int cz) {
        int[] best = null;
        double bestGap = 0;
        for (int r = 1; r <= 16; r++) {
            if (best != null && (r - 1) * 16.0 * ((r - 1) * 16.0) > bestGap) {
                break; // everything further out is further away
            }
            for (int x = cx - r; x <= cx + r; x++) {
                int step = Math.abs(x - cx) == r ? 1 : 2 * r; // only the edge of the square
                for (int z = cz - r; z <= cz + r; z += step) {
                    if (slime(seed, x, z) && (best == null || gapSq(x, z, 1) < bestGap)) {
                        best = new int[]{x, z};
                        bestGap = gapSq(x, z, 1);
                    }
                }
            }
        }
        return best;
    }

    /**
     * The square with the most slime chunks, looked for around the player. It stays the same while they walk there, and
     * is only looked for again when a setting changes, with the key, or after going far away from it.
     */
    Spot best(RangeConfig c) {
        Long seed = seedNow(c);
        if (seed == null || !overworld) {
            return null;
        }
        String with = seed + " " + c.slimeFarm + " " + c.slimeSearch;
        double far = (c.slimeSearch + c.slimeFarm + 1) * 16.0;
        if (spot == null || !with.equals(spotFor) || Math.abs(spot.middleX() - px) > far || Math.abs(spot.middleZ() - pz) > far) {
            spot = find(seed, chunk(px), chunk(pz), c.slimeFarm, c.slimeSearch);
            spotFor = with;
        }
        return spot;
    }

    /** The square of size chunks within distance chunks around cx, cz that has the most slime chunks; the nearest one of those. */
    static Spot find(long seed, int cx, int cz, int size, int distance) {
        int wide = 2 * distance + 1;
        int[][] sum = new int[wide + 1][wide + 1]; // slime chunks in the rectangle before x, z
        for (int x = 0; x < wide; x++) {
            for (int z = 0; z < wide; z++) {
                sum[x + 1][z + 1] = sum[x][z + 1] + sum[x + 1][z] - sum[x][z] + (slime(seed, cx - distance + x, cz - distance + z) ? 1 : 0);
            }
        }
        Spot best = null;
        double bestAway = 0;
        for (int x = 0; x + size <= wide; x++) {
            for (int z = 0; z + size <= wide; z++) {
                int n = sum[x + size][z + size] - sum[x][z + size] - sum[x + size][z] + sum[x][z];
                double dx = x + size / 2.0 - distance - 0.5;
                double dz = z + size / 2.0 - distance - 0.5;
                double away = dx * dx + dz * dz;
                if (best == null || n > best.slimes || n == best.slimes && away < bestAway) {
                    best = new Spot(cx - distance + x, cz - distance + z, size, n);
                    bestAway = away;
                }
            }
        }
        return best;
    }

    /** Everything that is drawn, with the slime chunks. */
    List<RangeShape> with(List<RangeShape> shapes, RangeConfig c) {
        Long seed = c.slimeShow && overworld ? seedNow(c) : null;
        if (seed == null) {
            madeWith = null;
            return shapes;
        }
        double y = "top".equals(c.slimeHeight) ? TOP : Math.floor(py + 0.01) + LIFT;
        Spot at = c.slimeBest ? best(c) : null;
        String now = seed + " " + chunk(px) + " " + chunk(pz) + " " + y + " " + bottom + " " + c.slimeRadius + " " + c.slimeLook + " "
                + c.slimeColor + (at == null ? "" : " " + at.x + " " + at.z + " " + at.size);
        if (!now.equals(madeWith)) {
            madeWith = now;
            made = shapes(seed, c, y, at);
        }
        if (shapes != joinedTo || made != joinedMade) {
            joinedTo = shapes;
            joinedMade = made;
            joined = new ArrayList<>(shapes);
            joined.addAll(made);
        }
        return joined;
    }

    private List<RangeShape> shapes(long seed, RangeConfig c, double y, Spot at) {
        int cx = chunk(px);
        int cz = chunk(pz);
        List<RangeShape> out = new ArrayList<>();
        if (at != null) { // a fence around it, so it doesn't look like one more chunk
            RangeShape.Segments fence = new RangeShape.Segments(20);
            double x1 = at.x * 16;
            double z1 = at.z * 16;
            double x2 = x1 + at.size * 16;
            double z2 = z1 + at.size * 16;
            for (int i = 0; i <= 3; i++) {
                RangeShape.rect(fence, x1, z1, x2, z2, y + i);
            }
            for (int i = 0; i <= at.size; i++) {
                double x = x1 + i * 16;
                double z = z1 + i * 16;
                fence.add(x, y, z1, x, y + 3, z1);
                fence.add(x, y, z2, x, y + 3, z2);
                fence.add(x1, y, z, x1, y + 3, z);
                fence.add(x2, y, z, x2, y + 3, z);
            }
            out.add(RangeShape.flat(RangeType.MOB_SPAWN, RangeConfig.darker(c.slimeColor), fence.done(), x1, z1, x2, z2, y));
        }
        List<int[]> chunks = new ArrayList<>();
        for (int x = cx - c.slimeRadius; x <= cx + c.slimeRadius; x++) {
            for (int z = cz - c.slimeRadius; z <= cz + c.slimeRadius; z++) {
                if (slime(seed, x, z)) {
                    chunks.add(new int[]{x, z, (x - cx) * (x - cx) + (z - cz) * (z - cz)});
                }
            }
        }
        chunks.sort((a, b) -> a[2] - b[2]); // nearest first, in case there are more particles than allowed
        for (int[] at2 : chunks) {
            RangeShape.Segments s = new RangeShape.Segments(12);
            double x1 = at2[0] * 16 + IN;
            double z1 = at2[1] * 16 + IN;
            double x2 = x1 + 16 - 2 * IN;
            double z2 = z1 + 16 - 2 * IN;
            RangeShape.rect(s, x1, z1, x2, z2, y);
            if ("grid".equals(c.slimeLook)) {
                for (int i = 4; i < 16; i += 4) {
                    s.add(at2[0] * 16 + i, y, z1, at2[0] * 16 + i, y, z2);
                    s.add(x1, y, at2[1] * 16 + i, x2, y, at2[1] * 16 + i);
                }
            } else if ("box".equals(c.slimeLook)) { // where they spawn: from the bottom of the world up to Y 40
                RangeShape.rect(s, x1, z1, x2, z2, bottom);
                RangeShape.rect(s, x1, z1, x2, z2, TOP);
                for (double x : new double[]{x1, x2}) {
                    for (double z : new double[]{z1, z2}) {
                        s.add(x, bottom, z, x, Math.max(y, TOP), z);
                    }
                }
            }
            out.add(RangeShape.flat(RangeType.MOB_SPAWN, c.slimeColor, s.done(), x1, z1, x2, z2, y));
        }
        return out;
    }
}
