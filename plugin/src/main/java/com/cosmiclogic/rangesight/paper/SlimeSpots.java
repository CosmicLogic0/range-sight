package com.cosmiclogic.rangesight.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Which chunks are slime chunks (1.12.0): the one in ten where slimes spawn below Y 40 in any light. No game code, so
 * it is unit tested. Same math as the Range Sight mod, plus the slime seed that Spigot lets server owners change.
 */
final class SlimeSpots {

    /** Slimes only spawn in blocks below this height. */
    static final int TOP = 40;
    /** The game's own slime seed; "seed-slime" in spigot.yml. */
    static final long GAME = 987234911L;
    /** How far away the best place for a farm can be, in chunks. */
    static final int SEARCH = 24;
    private static final String[] DIRECTIONS = {"east", "southeast", "south", "southwest", "west", "northwest", "north", "northeast"};

    /** A square of chunks: one slime chunk, or the best place for a farm. */
    static final class Area {
        final int x;
        final int z;
        final int size;
        /** Slime chunks in it. */
        final int slimes;
        /** The world it is in. */
        final SlimeSpots of;

        Area(SlimeSpots of, int x, int z, int size, int slimes) {
            this.of = of;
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

        /** Blocks to its edge, 0 inside. */
        double distance(double px, double pz) {
            double dx = Math.max(0, Math.max(x * 16 - px, px - (x + size) * 16));
            double dz = Math.max(0, Math.max(z * 16 - pz, pz - (z + size) * 16));
            return Math.sqrt(dx * dx + dz * dz);
        }

        /** "23 blocks east" */
        String way(double px, double pz) {
            int away = (int) Math.ceil(distance(px, pz));
            return away + (away == 1 ? " block " : " blocks ") + direction(middleX() - px, middleZ() - pz);
        }
    }

    private final long seed;
    private final long slimeSeed;

    SlimeSpots(long seed, long slimeSeed) {
        this.seed = seed;
        this.slimeSeed = slimeSeed;
    }

    boolean slime(int x, int z) {
        return new Random(seed + (long) (x * x * 4987142) + (long) (x * 5947611) + (long) (z * z) * 4392871L + (long) (z * 389711)
                ^ slimeSeed).nextInt(10) == 0;
    }

    static int chunk(double at) {
        return (int) Math.floor(at / 16);
    }

    /** East is +x, south is +z. */
    static String direction(double dx, double dz) {
        return DIRECTIONS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
    }

    /** The slime chunks at most radius chunks away, nearest first. */
    List<Area> around(double px, double pz, int radius) {
        List<Area> out = new ArrayList<>();
        int cx = chunk(px);
        int cz = chunk(pz);
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                if (slime(x, z)) {
                    out.add(new Area(this, x, z, 1, 1));
                }
            }
        }
        out.sort((a, b) -> Double.compare(a.distance(px, pz), b.distance(px, pz)));
        return out;
    }

    /** The nearest slime chunk, or null if there is none within 16 chunks (that never happens in practice). */
    Area nearest(double px, double pz) {
        for (int r = 4; r <= 16; r *= 2) {
            List<Area> found = around(px, pz, r);
            if (!found.isEmpty() && found.get(0).distance(px, pz) <= r * 16) {
                return found.get(0);
            }
        }
        return null;
    }

    /** The square of size chunks with the most slime chunks, the nearest one of those. */
    Area best(double px, double pz, int size) {
        int wide = 2 * SEARCH + 1;
        int left = chunk(px) - SEARCH;
        int top = chunk(pz) - SEARCH;
        int[][] sum = new int[wide + 1][wide + 1]; // slime chunks in the rectangle before x, z
        for (int x = 0; x < wide; x++) {
            for (int z = 0; z < wide; z++) {
                sum[x + 1][z + 1] = sum[x][z + 1] + sum[x + 1][z] - sum[x][z] + (slime(left + x, top + z) ? 1 : 0);
            }
        }
        Area best = null;
        double bestAway = 0;
        for (int x = 0; x + size <= wide; x++) {
            for (int z = 0; z + size <= wide; z++) {
                Area at = new Area(this, left + x, top + z, size, sum[x + size][z + size] - sum[x][z + size] - sum[x + size][z] + sum[x][z]);
                double away = Math.hypot(at.middleX() - px, at.middleZ() - pz);
                if (best == null || at.slimes > best.slimes || at.slimes == best.slimes && away < bestAway) {
                    best = at;
                    bestAway = away;
                }
            }
        }
        return best;
    }

    /** "In a slime chunk" or "Slime chunk: 23 blocks east". */
    String text(double px, double py, double pz) {
        if (slime(chunk(px), chunk(pz))) {
            return py < TOP ? "In a slime chunk" : "In a slime chunk, go below Y " + TOP;
        }
        Area near = nearest(px, pz);
        return near == null ? "No slime chunk nearby" : "Slime chunk: " + near.way(px, pz);
    }

    /** "Best spot (4 in 3x3): 120 blocks northwest" */
    static String bestText(Area best, double px, double pz) {
        String what = " (" + best.slimes + " in " + best.size + "x" + best.size + ")";
        return best.distance(px, pz) == 0 ? "In the best spot" + what : "Best spot" + what + ": " + best.way(px, pz);
    }
}
