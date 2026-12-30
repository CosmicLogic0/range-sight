package com.cosmiclogic.rangesight.client;

import java.util.ArrayList;
import java.util.List;

/**
 * A circle made of blocks (1.7.0): which blocks to place for a round wall or tower. No game code, so it is unit tested.
 */
public final class BlockCircle {

    private BlockCircle() {
    }

    /**
     * The blocks of a circle, as x, z steps from the middle block. {@code corner}: the middle is the corner between four
     * blocks (an even width: 2 x radius), and 0, 0 is the block to the south-east of it. Otherwise the middle is a block
     * (an odd width: 2 x radius + 1).
     */
    public static List<int[]> cells(int radius, boolean corner) {
        List<int[]> out = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (in(x, z, radius, corner) && !(in(x - 1, z, radius, corner) && in(x + 1, z, radius, corner)
                        && in(x, z - 1, radius, corner) && in(x, z + 1, radius, corner))) {
                    out.add(new int[]{x, z});
                }
            }
        }
        return out;
    }

    private static boolean in(int x, int z, int radius, boolean corner) {
        double dx = corner ? x + 0.5 : x;
        double dz = corner ? z + 0.5 : z;
        double r = corner ? radius : radius + 0.5;
        return dx * dx + dz * dz < r * r;
    }
}
