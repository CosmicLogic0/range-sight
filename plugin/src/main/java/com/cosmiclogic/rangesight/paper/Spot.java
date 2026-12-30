package com.cosmiclogic.rangesight.paper;

/** The spot a player picked for the mob spawning distances (1.6.0) or their own range (1.7.0): where they stood when they switched it on. */
final class Spot {

    final String world;
    final double x;
    final double y;
    final double z;

    Spot(String world, double x, double y, double z) {
        this.world = world;
        this.x = Math.round(x * 100) / 100.0;
        this.y = Math.round(y * 100) / 100.0;
        this.z = Math.round(z * 100) / 100.0;
    }

    /** The middle of the block a player stands on, for their own range: distances then count in whole blocks. */
    static Spot block(String world, double x, double y, double z) {
        return new Spot(world, Math.floor(x) + 0.5, Math.floor(y + 0.01), Math.floor(z) + 0.5);
    }

    /** "x y z world" as saved in the player's file (a world name can have spaces); null if it isn't that. */
    static Spot parse(String text) {
        String[] p = text.trim().split("\\s+", 4);
        if (p.length != 4) {
            return null;
        }
        double[] at = new double[3];
        for (int i = 0; i < 3; i++) {
            try {
                at[i] = Double.parseDouble(p[i]);
            } catch (NumberFormatException e) {
                return null;
            }
            if (!(Math.abs(at[i]) <= 30000000)) {
                return null;
            }
        }
        return new Spot(p[3], at[0], at[1], at[2]);
    }

    @Override
    public String toString() {
        return x + " " + y + " " + z + " " + world;
    }
}
