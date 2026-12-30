package com.cosmiclogic.rangesight.paper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockSliceTest {

    private static boolean inside(BlockSlice s, int x, int z) {
        int crossed = 0;
        for (int[] l : s.lines) {
            if (l[1] == l[3] && l[1] > z && Math.min(l[0], l[2]) <= x && Math.max(l[0], l[2]) > x) {
                crossed++;
            }
        }
        return crossed % 2 == 1;
    }

    @Test
    void theEdgeIsExactlyAroundTheBlocksInRange() {
        for (double[] c : new double[][]{{0.5, 0.5, 16, 0}, {-3.2, 8.9, 24, 5}, {10, -10, 17.5, -17}, {0, 0, 128, 14}}) {
            BlockSlice s = new BlockSlice(c[0], c[1], c[2], c[3]);
            int count = 0;
            int r = (int) c[2] + 2;
            for (int x = (int) c[0] - r; x <= c[0] + r; x++) {
                for (int z = (int) c[1] - r; z <= c[1] + r; z++) {
                    double dx = x + 0.5 - c[0];
                    double dz = z + 0.5 - c[1];
                    boolean in = dx * dx + dz * dz + c[3] * c[3] <= c[2] * c[2];
                    count += in ? 1 : 0;
                    assertEquals(in, inside(s, x, z), x + " " + z);
                }
            }
            assertEquals(count, s.blocks);
        }
        assertEquals(33, new BlockSlice(0.5, 0.5, 16, 0).width);
    }

    @Test
    void nothingAboveTheRange() {
        BlockSlice s = new BlockSlice(0.5, 0.5, 16, 16.5);
        assertEquals(0, s.blocks);
        assertTrue(s.lines.isEmpty());
    }
}
