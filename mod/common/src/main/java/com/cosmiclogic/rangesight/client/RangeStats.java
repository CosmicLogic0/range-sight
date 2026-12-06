package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;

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

    public static RangeStats of(List<RangeShape> shapes, double px, double py, double pz) {
        RangeStats stats = new RangeStats();
        Set<String> seen = new HashSet<>();
        for (RangeShape s : shapes) {
            int t = s.type.ordinal();
            double cx;
            double cy;
            double cz;
            boolean in;
            if (s.kind == RangeShape.Kind.SPHERE) {
                cx = s.a;
                cy = s.b;
                cz = s.c;
                double dx = px - cx;
                double dy = py - cy;
                double dz = pz - cz;
                in = dx * dx + dy * dy + dz * dz <= s.d * s.d;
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
