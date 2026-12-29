package com.cosmiclogic.rangesight.paper;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectionAreaTest {

    private static SectionArea one(Set<Long> cells, int[] window) {
        List<SectionArea> all = SectionArea.split(cells, window);
        assertEquals(1, all.size());
        return all.get(0);
    }

    @Test
    void packingKeepsNegativeSections() {
        for (int[] s : new int[][]{{0, 0, 0}, {-1, -4, -1}, {1874999, 19, -1875000}, {-7, 5, 12}}) {
            long c = SectionArea.pack(s[0], s[1], s[2]);
            assertEquals(s[0], SectionArea.x(c));
            assertEquals(s[1], SectionArea.y(c));
            assertEquals(s[2], SectionArea.z(c));
        }
    }

    @Test
    void oneClaimedBedGivesA48BlockCube() {
        SectionArea a = one(SectionArea.around(Collections.singletonList(SectionArea.pack(-1, 4, 0))), null);
        assertEquals(27, a.size());
        assertEquals(-32, a.minX);
        assertEquals(16, a.maxX);
        assertEquals(48, a.minY);
        assertEquals(96, a.maxY);
        assertEquals(12 * 3 * 6, a.edges().length, "only the cube's 12 edges, 3 sections long each");
        assertEquals(4 * 3 * 6, a.ring(70).length);
        assertEquals(0, a.ring(100).length);
        assertTrue(a.contains(-32, 48, -16));
        assertFalse(a.contains(16, 70, 0));
        assertEquals(0, a.distance(0, 70, 0));
        assertEquals(10, a.distance(26, 70, 0), 1e-9);
    }

    @Test
    void villagesNextToEachOtherAreOneArea() {
        Set<Long> beds = new HashSet<>(Arrays.asList(SectionArea.pack(0, 4, 0), SectionArea.pack(3, 4, 0), SectionArea.pack(20, 4, 0)));
        List<SectionArea> all = SectionArea.split(SectionArea.around(beds), null);
        assertEquals(2, all.size());
        assertEquals(27 * 3, all.get(0).size() + all.get(1).size());
    }

    @Test
    void anInnerCornerIsDrawnButAFlatSideIsNot() {
        // an L of three sections: 2 long outside edges of 2, and one inner corner line up the middle
        Set<Long> l = new HashSet<>(Arrays.asList(SectionArea.pack(0, 0, 0), SectionArea.pack(1, 0, 0), SectionArea.pack(0, 0, 1)));
        SectionArea a = one(l, null);
        assertEquals((8 + 8 + 6) * 6, a.edges().length); // 8 pieces on top, 8 below, 6 upright corners
        assertEquals(8 * 6, a.ring(3).length);
    }

    @Test
    void noEdgeWhereTheSearchStopped() {
        // everything in the window is village: it goes on outside, so there is nothing to draw
        Set<Long> all = SectionArea.around(Collections.singletonList(SectionArea.pack(0, 0, 0)));
        SectionArea a = one(all, new int[]{-1, -1, -1, 1, 1, 1});
        assertEquals(0, a.edges().length);
        assertEquals(0, a.ring(8).length);
        // the search went one further to the east: only that side is an edge
        assertEquals(3 * 6, one(all, new int[]{-1, -1, -1, 2, 1, 1}).ring(8).length);
    }
}
