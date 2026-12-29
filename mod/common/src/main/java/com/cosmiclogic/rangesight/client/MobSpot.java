package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeMath;
import com.cosmiclogic.rangesight.RangeType;

import java.util.List;

/**
 * The spot the mob spawning range is drawn around (1.6.0): where the player stood when they switched it on. It stays
 * there until the range is switched off, so you can walk away and build inside the outlines. Mobs measure their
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

    /** Every scan: adds the three spheres. Picks the spot first if the range was just switched on. */
    static void add(RangeConfig config, Object dimension, double px, double py, double pz, List<RangeShape> out) {
        if (!config.isEnabled(RangeType.MOB_SPAWN) || config.world() == null) {
            return;
        }
        String here = name(dimension);
        MobSpot spot = config.spot();
        if (spot == null) {
            spot = new MobSpot(here, px, py, pz);
            config.setSpot(spot);
        }
        if (!spot.dimension.equals(here)) {
            return; // picked in another dimension: it's still there when the player comes back
        }
        int color = config.color(RangeType.MOB_SPAWN);
        out.add(RangeShape.sphere(RangeType.MOB_SPAWN, color, spot.x, spot.y, spot.z, RangeMath.MOB_SPAWN_MIN));
        out.add(RangeShape.sphere(RangeType.MOB_SPAWN, RangeConfig.darker(color), spot.x, spot.y, spot.z, RangeMath.MOB_DESPAWN_RANDOM));
        out.add(RangeShape.sphere(RangeType.MOB_SPAWN, color, spot.x, spot.y, spot.z, RangeMath.MOB_DESPAWN_INSTANT));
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
