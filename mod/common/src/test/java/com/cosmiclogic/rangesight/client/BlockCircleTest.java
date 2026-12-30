package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockCircleTest {

    @Test
    void widthsAreOddAroundABlockAndEvenAroundACorner() {
        for (int r = 1; r <= 256; r = r * 2 + 1) {
            assertEquals(2 * r + 1, width(BlockCircle.cells(r, false)), "block " + r);
            assertEquals(2 * r, width(BlockCircle.cells(r, true)), "corner " + r);
        }
    }

    @Test
    void circlesAreClosedAndMirrored() {
        for (boolean corner : new boolean[]{false, true}) {
            for (int r : new int[]{2, 5, 16, 63}) {
                Set<Long> all = new HashSet<>();
                List<int[]> cells = BlockCircle.cells(r, corner);
                for (int[] c : cells) {
                    all.add(key(c[0], c[1]));
                }
                int m = corner ? -1 : 0;
                for (int[] c : cells) {
                    assertTrue(all.contains(key(m - c[0], c[1])) && all.contains(key(c[1], c[0])), r + " is lopsided");
                    int next = 0;
                    for (int x = -1; x <= 1; x++) {
                        for (int z = -1; z <= 1; z++) {
                            next += (x != 0 || z != 0) && all.contains(key(c[0] + x, c[1] + z)) ? 1 : 0;
                        }
                    }
                    assertTrue(next >= 2, r + " has a gap at " + c[0] + ", " + c[1]);
                }
            }
        }
        assertEquals(8, BlockCircle.cells(1, false).size()); // 3x3 without its middle
        assertEquals(4, BlockCircle.cells(1, true).size());  // 2x2
    }

    @Test
    void shapesKnowTheirSizeAndHeight() {
        RangeShape tall = RangeShape.cylinder(RangeType.CUSTOM, -1, 0, 0, 10, 60, 80);
        assertEquals(10, tall.reach());
        assertTrue(tall.playerRing(70).length > 0);
        assertEquals(0, tall.playerRing(90).length);
        assertEquals(0, RangeShape.circle(RangeType.CUSTOM, -1, 0, 60, 0, 10).playerRing(60).length);
        List<RangeShape> one = java.util.Collections.singletonList(tall);
        assertTrue(RangeStats.of(one, 5, 70, 5).inside(RangeType.CUSTOM));
        assertTrue(!RangeStats.of(one, 5, 90, 5).inside(RangeType.CUSTOM));
    }

    private static int width(List<int[]> cells) {
        int min = 9999;
        int max = -9999;
        for (int[] c : cells) {
            min = Math.min(min, c[0]);
            max = Math.max(max, c[0]);
        }
        return max - min + 1;
    }

    private static long key(int x, int z) {
        return x * 100000L + z;
    }
}
