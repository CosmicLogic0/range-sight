package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlimeChunksTest {

    private static final long SEED = 12345;

    @TempDir
    Path dir;
    private RangeConfig c;
    private SlimeChunks slimes;

    @BeforeEach
    void setUp() {
        c = new RangeConfig(dir);
        slimes = c.slimes();
        at(8, 30, 8);
    }

    private void at(double x, double y, double z) {
        slimes.tick(SEED, true, x, y, z, -64);
    }

    private static int count(int x, int z, int size) {
        int n = 0;
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                n += SlimeChunks.slime(SEED, x + i, z + j) ? 1 : 0;
            }
        }
        return n;
    }

    @Test
    void seedsAreReadLikeTheGameDoes() {
        assertNull(SlimeChunks.seed("  "));
        assertNull(SlimeChunks.seed(null));
        assertEquals(-42L, SlimeChunks.seed(" -42 "));
        assertEquals((long) "glacier".hashCode(), SlimeChunks.seed("glacier"));
        assertEquals((long) "99999999999999999999".hashCode(), SlimeChunks.seed("99999999999999999999"));
    }

    @Test
    void offOrElsewhereAddsNothing() {
        List<RangeShape> shapes = Collections.emptyList();
        assertSame(shapes, slimes.with(shapes, c));
        assertTrue(slimes.text(c).isEmpty());
        c.slimeShow = true;
        slimes.tick(SEED, false, 0, 30, 0, 0);
        assertSame(shapes, slimes.with(shapes, c));
        assertTrue(slimes.text(c).isEmpty());
        slimes.tick(null, true, 0, 30, 0, 0);
        assertSame(shapes, slimes.with(shapes, c));
        assertEquals("rangesight.hud.slime.noseed", slimes.text(c).get(0)[0]);
        assertEquals("rangesight.slime", slimes.press(c, false)[0]); // off
        assertEquals("rangesight.slime.noseed", slimes.press(c, false)[0]);
    }

    @Test
    void drawsTheSlimeChunksAround() {
        c.slimeShow = true;
        RangeShape other = RangeShape.sphere(RangeType.SPAWNER, -1, 0, 0, 0, 16);
        List<RangeShape> in = Collections.singletonList(other);
        List<RangeShape> out = slimes.with(in, c);
        assertEquals(1 + count(-6, -6, 13), out.size());
        assertSame(other, out.get(0));
        assertSame(out, slimes.with(in, c));
        double last = 0;
        for (RangeShape s : out.subList(1, out.size())) {
            assertTrue(SlimeChunks.slime(SEED, (int) Math.floor(s.a / 16), (int) Math.floor(s.b / 16)));
            assertEquals(30.05, s.minY, 1e-9);
            assertEquals(24, s.segments.length);
        }
        at(8, 31, 8);
        assertEquals(31.05, slimes.with(in, c).get(1).minY, 1e-9);
        c.slimeHeight = "top";
        c.slimeLook = "box";
        RangeShape box = slimes.with(in, c).get(1);
        double low = 0;
        for (int i = 1; i < box.segments.length; i += 3) {
            low = Math.min(low, box.segments[i]);
        }
        assertEquals(-64, low);
        assertEquals(40, box.minY);
    }

    @Test
    void theNearestOneAndTheWayThere() {
        c.slimeShow = true;
        for (int cx = -20; cx < 20; cx++) {
            double x = cx * 16 + 3;
            double z = cx * 48 - 5;
            at(x, 39.9, z);
            Object[] line = slimes.text(c).get(0);
            int px = Math.floorDiv((int) Math.floor(x), 16);
            int pz = Math.floorDiv((int) Math.floor(z), 16);
            if (SlimeChunks.slime(SEED, px, pz)) {
                assertEquals("rangesight.hud.slime.here", line[0]);
                at(x, 40, z);
                assertEquals("rangesight.hud.slime.above", slimes.text(c).get(0)[0]);
                continue;
            }
            double best = Double.MAX_VALUE;
            for (int i = px - 16; i <= px + 16; i++) {
                for (int j = pz - 16; j <= pz + 16; j++) {
                    if (SlimeChunks.slime(SEED, i, j)) {
                        double dx = Math.max(0, Math.max(i * 16 - x, x - i * 16 - 16));
                        double dz = Math.max(0, Math.max(j * 16 - z, z - j * 16 - 16));
                        best = Math.min(best, Math.sqrt(dx * dx + dz * dz));
                    }
                }
            }
            assertEquals((int) Math.ceil(best), line[1]);
        }
        assertEquals("rangesight.direction.e", SlimeChunks.direction(10, 1));
        assertEquals("rangesight.direction.s", SlimeChunks.direction(0, 10));
        assertEquals("rangesight.direction.nw", SlimeChunks.direction(-10, -10));
        assertEquals("rangesight.direction.w", SlimeChunks.direction(-10, 0.1));
        assertEquals("rangesight.direction.n", SlimeChunks.direction(0, -3));
    }

    @Test
    void theBestPlaceStaysWhileYouWalkThere() {
        c.slimeSearch = 8;
        Object[] said = slimes.press(c, true);
        assertTrue(c.slimeShow && c.slimeBest);
        SlimeChunks.Spot spot = slimes.best(c);
        assertNotNull(spot);
        int most = 0;
        for (int x = -8; x + 3 <= 9; x++) {
            for (int z = -8; z + 3 <= 9; z++) {
                most = Math.max(most, count(x, z, 3));
            }
        }
        assertEquals(most, spot.slimes);
        assertEquals(most, count(spot.x, spot.z, 3));
        assertEquals(most, said[1]);
        assertEquals(2, slimes.text(c).size());
        at(spot.middleX(), 30, spot.middleZ());
        assertSame(spot, slimes.best(c));
        assertEquals("rangesight.hud.slime.best.here", slimes.text(c).get(1)[0]);
        assertEquals(48, slimes.with(Collections.emptyList(), c).get(0).c - slimes.with(Collections.emptyList(), c).get(0).a);
        at(spot.middleX() + 4000, 30, 0);
        assertFalse(spot == slimes.best(c));
        c.slimeFarm = 1;
        assertEquals(1, slimes.best(c).slimes);
    }

    @Test
    void aServersSeedIsRememberedForThatServer() {
        slimes.tick(null, true, 0, 30, 0, 0);
        assertFalse(c.setSeed("5"));
        c.enterWorld("server/a");
        assertTrue(c.setSeed(" 12345 "));
        assertEquals(SEED, slimes.seedNow(c));
        c.enterWorld("server/b");
        assertNull(slimes.seedNow(c));
        RangeConfig again = new RangeConfig(dir);
        again.load();
        again.enterWorld("server/a");
        assertEquals("12345", again.seed());
        assertTrue(again.setSeed(""));
        assertEquals("", again.seed());
        slimes.tick(7L, true, 0, 30, 0, 0);
        c.enterWorld("world/x");
        assertFalse(c.setSeed("1"));
        assertEquals(7L, slimes.seedNow(c));
    }
}
