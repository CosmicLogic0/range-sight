package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeMath;
import com.cosmiclogic.rangesight.RangeType;

import java.util.List;

/**
 * The spot the mob spawning range (1.6.0) or the player's own range (1.7.0) is drawn around: where the player stood when
 * they switched it on. It stays there until the range is switched off, so you can walk away and build inside the outlines. Mobs measure their
 * distance to the player's feet, so the feet are the middle.
 */
public final class MobSpot {

    public final String dimension;
    public final double x;
    public final double y;
    public final double z;

    public MobSpot(String dimension, double x, double y, double z) {
        this.dimension = dimension;
        this.x = round(x);
        this.y = round(y);
        this.z = round(z);
    }

    /** Every scan: adds the ranges that are drawn around a spot. Picks the spot first if the range was just switched on. */
    static void add(RangeConfig config, Object dimension, double px, double py, double pz, List<RangeShape> out) {
        String here = name(dimension);
        MobSpot spot = spot(config, RangeType.MOB_SPAWN, here, px, py, pz);
        if (spot != null) {
            int color = config.color(RangeType.MOB_SPAWN);
            out.add(RangeShape.sphere(RangeType.MOB_SPAWN, color, spot.x, spot.y, spot.z, RangeMath.MOB_SPAWN_MIN));
            out.add(RangeShape.sphere(RangeType.MOB_SPAWN, RangeConfig.darker(color), spot.x, spot.y, spot.z, RangeMath.MOB_DESPAWN_RANDOM));
            out.add(RangeShape.sphere(RangeType.MOB_SPAWN, color, spot.x, spot.y, spot.z, RangeMath.MOB_DESPAWN_INSTANT));
        }
        // The player's own range (1.7.0) starts from the middle of the block they stand on, like measuring with blocks.
        double bx = Math.floor(px) + 0.5;
        double by = Math.floor(py + 0.01);
        double bz = Math.floor(pz) + 0.5;
        spot = spot(config, RangeType.CUSTOM, here, bx, by, bz);
        if (config.customFollow && config.isEnabled(RangeType.CUSTOM)) {
            spot = new MobSpot(here, bx, by, bz); // the picked spot is kept for when following is switched off again
        }
        if (spot != null) {
            out.add(own(config, spot));
        }
    }

    /** The player's own range around this spot, in the size and shape they chose. */
    private static RangeShape own(RangeConfig config, MobSpot spot) {
        int color = config.color(RangeType.CUSTOM);
        int r = config.customRadius;
        boolean corner = config.customMiddle.equals("corner");
        double cx = spot.x + (corner ? 0.5 : 0);
        double cz = spot.z + (corner ? 0.5 : 0);
        // Height 0: as far up and down as to the sides. Otherwise that many blocks up from the ground.
        double low = config.customHeight == 0 ? spot.y - r : spot.y;
        double high = config.customHeight == 0 ? spot.y + r : spot.y + config.customHeight;
        switch (config.customShape) {
            case "circle":
                return RangeShape.circle(RangeType.CUSTOM, color, cx, spot.y + 0.05, cz, r);
            case "blocks":
                return RangeShape.blocks(RangeType.CUSTOM, color, spot.x, spot.y + 0.05, spot.z, r, corner);
            case "cylinder":
                return RangeShape.cylinder(RangeType.CUSTOM, color, cx, cz, r, low, high);
            case "cube":
                return RangeShape.column(RangeType.CUSTOM, color, cx - r, cz - r, cx + r, cz + r, low, high);
            default:
                return RangeShape.sphere(RangeType.CUSTOM, color, cx, spot.y, cz, r);
        }
    }

    /** Where this range is drawn around, or null if it's off or its spot is in another dimension. */
    private static MobSpot spot(RangeConfig config, RangeType type, String here, double x, double y, double z) {
        if (!config.isEnabled(type) || config.world() == null) {
            return null;
        }
        MobSpot spot = config.spot(type);
        if (spot == null) {
            spot = new MobSpot(here, x, y, z);
            config.setSpot(type, spot);
        }
        return spot.dimension.equals(here) ? spot : null; // it's still there when the player comes back
    }

    /** "minecraft:the_nether" from "ResourceKey[minecraft:dimension / minecraft:the_nether]"; 1.12.2 gives the number. */
    static String name(Object dimension) {
        String s = String.valueOf(dimension);
        int slash = s.indexOf(" / ");
        return slash < 0 || !s.endsWith("]") ? s : s.substring(slash + 3, s.length() - 1);
    }

    /** "x y z dimension", as saved in the config; null if it isn't that. */
    static MobSpot parse(String text) {
        String[] p = text.trim().split("\\s+");
        if (p.length != 4) {
            return null;
        }
        try {
            double[] at = new double[3];
            for (int i = 0; i < 3; i++) {
                at[i] = Double.parseDouble(p[i]);
                if (!(Math.abs(at[i]) <= 30000000)) {
                    return null;
                }
            }
            return new MobSpot(p[3], at[0], at[1], at[2]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public String toString() {
        return x + " " + y + " " + z + " " + dimension;
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
