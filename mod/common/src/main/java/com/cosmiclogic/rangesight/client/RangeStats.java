package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeMath;
import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the HUD shows for each range type: how many were found, how far the nearest one is, and whether you are
 * inside one right now. Worked out once per scan from all found outlines (not only the drawn ones).
 */
public final class RangeStats {

    public static final RangeStats EMPTY = new RangeStats();

    private final int[] count = new int[RangeType.values().length];
    private final double[] nearest = new double[RangeType.values().length];
    private final boolean[] inside = new boolean[RangeType.values().length];

    private RangeStats() {
        java.util.Arrays.fill(nearest, Double.MAX_VALUE);
    }

    /** Which block an outline belongs to: a spawner's sphere and spawn box (or a shrieker's two spheres) count as one. */
    private static String source(RangeShape s) {
        double cx = s.kind == RangeShape.Kind.SPHERE ? s.a : (s.a + s.c) / 2;
        double cy = s.kind == RangeShape.Kind.SPHERE ? s.b : s.kind == RangeShape.Kind.BOX ? (s.minY + s.maxY) / 2 : 0;
        double cz = s.kind == RangeShape.Kind.SPHERE ? s.c : (s.b + s.d) / 2;
        return s.type.ordinal() + ":" + Math.round(cx * 2) + ":" + Math.round(cy * 2) + ":" + Math.round(cz * 2);
    }

    /** What gets drawn: the nearest few of each range (if that's set), then the outline limit. {@code all} is nearest first. */
    public static List<RangeShape> limit(List<RangeShape> all, RangeConfig c) {
        List<RangeShape> out = all;
        if (c.nearestPerType > 0) {
            out = new ArrayList<>();
            int[] kept = new int[RangeType.values().length];
            Set<String> chosen = new HashSet<>();
            for (RangeShape s : all) {
                String source = source(s);
                if (!chosen.contains(source)) {
                    if (kept[s.type.ordinal()] >= c.nearestPerType) {
                        continue;
                    }
                    kept[s.type.ordinal()]++;
                    chosen.add(source);
                }
                out.add(s);
            }
        }
        return out.size() > c.maxOutlines ? new ArrayList<>(out.subList(0, c.maxOutlines)) : out;
    }

    public static RangeStats of(List<RangeShape> shapes, double px, double py, double pz) {
        RangeStats stats = new RangeStats();
        Set<String> seen = new HashSet<>();
        for (RangeShape s : shapes) {
            int t = s.type.ordinal();
            double cx;
            double cy;
            double cz;
            boolean in;
            if (s.kind == RangeShape.Kind.AREA) { // distance to its edge: an area has no middle that matters
                stats.inside[t] |= s.area.contains(px, py, pz);
                stats.count[t]++;
                stats.nearest[t] = Math.min(stats.nearest[t], s.area.distance(px, py, pz));
                continue;
            }
            if (s.kind == RangeShape.Kind.SPHERE) {
                cx = s.a;
                cy = s.b;
                cz = s.c;
                double dx = px - cx;
                double dy = py - cy;
                double dz = pz - cz;
                in = dx * dx + dy * dy + dz * dz <= s.d * s.d
                        && (s.type != RangeType.MOB_SPAWN || s.d == RangeMath.MOB_SPAWN_MIN); // inside = where nothing spawns
            } else if (s.kind == RangeShape.Kind.CIRCLE) { // a flat one: only how far you are to the side counts
                cx = (s.a + s.c) / 2;
                cy = py;
                cz = (s.b + s.d) / 2;
                in = (px - cx) * (px - cx) + (pz - cz) * (pz - cz) <= s.reach() * s.reach()
                        && (s.minY == s.maxY || py >= s.minY && py <= s.maxY);
            } else if (s.kind == RangeShape.Kind.COLUMN) {
                cx = (s.a + s.c) / 2;
                cy = py;
                cz = (s.b + s.d) / 2;
                in = px >= s.a && px <= s.c && pz >= s.b && pz <= s.d && py >= s.minY && py <= s.maxY;
            } else {
                continue; // a spawner's spawn box belongs to its sphere
            }
            stats.inside[t] |= in;
            if (seen.add(t + ":" + Math.round(cx * 2) + ":" + Math.round(cy * 2) + ":" + Math.round(cz * 2))) {
                stats.count[t]++;
            }
            double dx = px - cx;
            double dy = py - cy;
            double dz = pz - cz;
            stats.nearest[t] = Math.min(stats.nearest[t], Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return stats;
    }

    public int count(RangeType type) {
        return count[type.ordinal()];
    }

    /** Distance in blocks to the nearest one, or -1 if none was found. */
    public double nearest(RangeType type) {
        return nearest[type.ordinal()] == Double.MAX_VALUE ? -1 : nearest[type.ordinal()];
    }

    public boolean inside(RangeType type) {
        return inside[type.ordinal()];
    }
}
