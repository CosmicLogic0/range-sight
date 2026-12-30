package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SliceTest {

    @TempDir
    Path dir;
    private RangeConfig c;
    private Slice slice;

    @BeforeEach
    void setUp() {
        c = new RangeConfig(dir);
        slice = c.slice();
        slice.player(64);
    }

    private List<RangeShape> cut(RangeShape s) {
        return slice.cut(Collections.singletonList(s), c);
    }

    private static RangeShape sphere(RangeType type, double x, double y, double z, double r) {
        return RangeShape.sphere(type, 0xFFFFFFFF, x, y, z, r);
    }

    /** Counts line crossings between a block's middle and far away: odd = inside the edge. */
    private static boolean inside(RangeShape s, int x, int z) {
        int crossed = 0;
        for (int i = 0; i < s.segments.length; i += 6) {
            double z1 = s.segments[i + 2];
            if (z1 == s.segments[i + 5] && z1 > z + 0.5
                    && Math.min(s.segments[i], s.segments[i + 3]) < x + 0.5 && Math.max(s.segments[i], s.segments[i + 3]) > x + 0.5) {
                crossed++;
            }
        }
        return crossed % 2 == 1;
    }

    /** Also the same way along x, so both kinds of lines are checked. */
    private static boolean insideToo(RangeShape s, int x, int z) {
        int crossed = 0;
        for (int i = 0; i < s.segments.length; i += 6) {
            double x1 = s.segments[i];
            if (x1 == s.segments[i + 3] && x1 > x + 0.5
                    && Math.min(s.segments[i + 2], s.segments[i + 5]) < z + 0.5 && Math.max(s.segments[i + 2], s.segments[i + 5]) > z + 0.5) {
                crossed++;
            }
        }
        return crossed % 2 == 1;
    }

    @Test
    void offChangesNothing() {
        List<RangeShape> shapes = Collections.singletonList(sphere(RangeType.SPAWNER, 0.5, 64.5, 0.5, 16));
        assertSame(shapes, slice.cut(shapes, c));
        assertNull(slice.text(c));
    }

    @Test
    void theEdgeIsExactlyAroundTheBlocksInRange() {
        c.sliceMode = "fixed";
        for (double[] at : new double[][]{{0.5, 64.5, 0.5, 16}, {-3.2, 70, 8.9, 24}, {10, 60, -10, 17.5}, {0, 50, 0, 128}}) {
            for (int y : new int[]{64, 70, 75}) {
                c.sliceHeight = y;
                RangeShape s = cut(sphere(RangeType.MOB_SPAWN, at[0], at[1], at[2], at[3])).get(0);
                int count = 0;
                int r = (int) at[3] + 2;
                for (int x = (int) at[0] - r; x <= at[0] + r; x++) {
                    for (int z = (int) at[2] - r; z <= at[2] + r; z++) {
                        double dx = x + 0.5 - at[0];
                        double dy = y - at[1];
                        double dz = z + 0.5 - at[2];
                        boolean in = dx * dx + dy * dy + dz * dz <= at[3] * at[3];
                        count += in ? 1 : 0;
                        assertEquals(in, inside(s, x, z), x + " " + y + " " + z);
                        assertEquals(in, insideToo(s, x, z), x + " " + y + " " + z);
                    }
                }
                assertEquals(String.format(java.util.Locale.ROOT, "%,d", count), slice.text(c)[3]);
                assertEquals(y, slice.text(c)[1]);
                assertEquals(y + 0.05, s.minY, 1e-9);
                assertEquals(0, s.playerRing(y + 0.05).length);
                assertEquals(at[3], s.reach(), 1e-9);
            }
        }
    }

    @Test
    void outsideTheSphereNothingIsLeft() {
        c.sliceMode = "follow";
        slice.player(100);
        assertTrue(cut(sphere(RangeType.SPAWNER, 0.5, 64.5, 0.5, 16)).isEmpty());
        assertEquals("rangesight.hud.slice.none", slice.text(c)[0]);
        slice.player(64);
        assertEquals(1, cut(sphere(RangeType.SPAWNER, 0.5, 64.5, 0.5, 16)).size());
    }

    @Test
    void onlyBigRoundRangesAreCut() {
        c.sliceMode = "follow";
        c.sliceFrom = 16;
        assertEquals(RangeShape.Kind.SPHERE, cut(sphere(RangeType.SCULK, 0.5, 64.5, 0.5, 8)).get(0).kind);
        assertNull(slice.text(c));
        assertEquals(RangeShape.Kind.COLUMN, cut(RangeShape.column(RangeType.BEACON, -1, 0, 0, 101, 101, 0, 320)).get(0).kind);
        RangeShape flat = RangeShape.circle(RangeType.CUSTOM, -1, 0, 64, 0, 40);
        assertSame(flat, cut(flat).get(0));
        RangeShape tall = cut(RangeShape.cylinder(RangeType.CUSTOM, -1, 0.5, 0.5, 20.5, 60, 80)).get(0);
        assertEquals(tall.minY, tall.maxY);
        assertEquals(41, slice.text(c)[2]);
        slice.player(90);
        assertTrue(cut(RangeShape.cylinder(RangeType.CUSTOM, -1, 0.5, 0.5, 20.5, 60, 80)).isEmpty());
    }

    @Test
    void layersAndGrid() {
        c.sliceMode = "follow";
        RangeShape s = sphere(RangeType.SPAWNER, 0.5, 64.5, 0.5, 16);
        int edge = cut(s).get(0).segments.length;
        c.sliceLook = "grid";
        RangeShape grid = cut(s).get(0);
        assertTrue(grid.segments.length > edge);
        for (int i = edge; i < grid.segments.length; i += 6) {
            boolean alongX = grid.segments[i + 2] == grid.segments[i + 5];
            assertEquals(0, Math.floorMod((int) grid.segments[alongX ? i + 2 : i], 4));
        }
        c.sliceLook = "edge";
        c.sliceLayers = 3;
        c.sliceGap = 4;
        assertEquals(7, cut(s).size());
        c.sliceGap = 7; // 21 blocks up and down is outside the sphere
        assertEquals(5, cut(s).size());
    }

    @Test
    void theKeySwitchesLocksAndFollows() {
        assertEquals("rangesight.slice", slice.press(c, false)[0]);
        assertEquals("follow", c.sliceMode);
        slice.player(-12.3);
        assertEquals(-13, slice.press(c, true)[1]);
        assertEquals("fixed", c.sliceMode);
        slice.player(200);
        assertEquals(-13, slice.height(c));
        slice.press(c, true);
        assertEquals("follow", c.sliceMode);
        assertEquals(200, slice.height(c));
        slice.press(c, false);
        assertEquals("off", c.sliceMode);
    }
}
