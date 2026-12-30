package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PlacePreviewTest {

    @TempDir
    Path dir;

    private static final String HERE = "minecraft:overworld";

    private static final class Fake implements PlacePreview.World {
        int built;
        String in = HERE;
        final Map<String, String> blocks = new HashMap<>();

        @Override
        public String block(int x, int y, int z) {
            return blocks.getOrDefault(x + " " + y + " " + z, "block.minecraft.air");
        }

        @Override
        public int built(String block, int x, int y, int z) {
            return built;
        }

        @Override
        public double top() {
            return 320;
        }

        @Override
        public String dimension() {
            return in;
        }
    }

    private static String text(Object[] key) {
        return Arrays.toString(key).replace("rangesight.preview.", "");
    }

    @Test
    void everyBlockWithARange() {
        assertEquals(RangeType.BEACON, PlacePreview.type("block.minecraft.beacon"));
        assertEquals(RangeType.SCULK, PlacePreview.type("block.minecraft.sculk_shrieker"));
        assertEquals(RangeType.TRIAL, PlacePreview.type("vault"));
        for (String none : new String[]{null, "", "block.minecraft.stone", "block.othermod.beacon", "othermod:beacon"}) {
            assertNull(PlacePreview.type(none), none);
        }
        assertEquals(16, PlacePreview.range("calibrated_sculk_sensor", 0));
        assertEquals(8, PlacePreview.range("sculk_sensor", 0));
        assertEquals(96, PlacePreview.range("conduit", 42));
        assertEquals(0, PlacePreview.range("conduit", 10));
    }

    @Test
    void sizeOfABeaconThatIsNotThereYet() {
        RangeConfig c = new RangeConfig(dir);
        PlacePreview p = c.preview();
        Fake w = new Fake();
        assertTrue(p.look(c, "block.minecraft.beacon", 5, 70, -5, w), "beacons have to be looked for now");
        assertFalse(p.look(c, "block.minecraft.beacon", 6, 70, -5, w));
        List<RangeShape> s = p.with(new ArrayList<>(), HERE);
        assertEquals(2, s.size());
        assertEquals("beacon 6 70 -5 " + HERE, BlockPicks.key(s.get(0), HERE));
        assertEquals(50, BlockPicks.range(s.get(0)));
        assertTrue(p.text(PlacePreviewTest::text).contains("unbuilt.beacon"));
        w.built = 1;
        p.look(c, "block.minecraft.beacon", 6, 70, -5, w);
        assertEquals(20, BlockPicks.range(p.with(new ArrayList<>(), HERE).get(0)), "what is under it counts");
        assertFalse(p.text(PlacePreviewTest::text).contains("unbuilt"));
        c.previewBeacon = "3";
        p.look(c, "block.minecraft.beacon", 6, 70, -5, w);
        assertEquals(40, BlockPicks.range(p.with(new ArrayList<>(), HERE).get(0)));
        assertTrue(p.text(PlacePreviewTest::text).contains("unbuilt.beacon"));
        assertTrue(p.lookAway());
        assertFalse(p.lookAway());
        assertNull(p.text(PlacePreviewTest::text));
    }

    @Test
    void overlapsAndGaps() {
        RangeConfig c = new RangeConfig(dir);
        PlacePreview p = c.preview();
        Fake w = new Fake();
        w.built = 4;
        p.look(c, "beacon", 0, 64, 0, w);
        RangeShape near = RangeShape.column(RangeType.BEACON, -1, 60 - 20, -20, 61 + 20, 21, 44, 320);  // starts at x 40
        RangeShape far = RangeShape.column(RangeType.BEACON, -1, 91 - 20, -20, 92 + 20, 21, 44, 320);   // starts at x 71
        RangeShape other = RangeShape.sphere(RangeType.CONDUIT, -1, 0, 64, 0, 96);
        p.with(Arrays.asList(near, far, other), HERE);
        assertTrue(p.text(PlacePreviewTest::text).contains("[overlaps, 1]"));
        p.with(Arrays.asList(far, other), HERE);
        assertTrue(p.text(PlacePreviewTest::text).contains("[gap, 20]"), p.text(PlacePreviewTest::text));
        p.with(Collections.singletonList(other), HERE);
        assertFalse(p.text(PlacePreviewTest::text).contains("gap"));
        assertEquals(4, PlacePreview.away(RangeShape.sphere(RangeType.SCULK, -1, 0, 0, 0, 8), RangeShape.sphere(RangeType.SCULK, -1, 20, 0, 0, 8)));
    }

    @Test
    void plans() {
        RangeConfig c = new RangeConfig(dir);
        c.enterWorld("world/a");
        PlacePreview p = c.preview();
        Fake w = new Fake();
        assertNull(p.toggle(), "nothing in the hand");
        p.look(c, "beacon", 0, 64, 0, w);
        assertTrue(p.toggle());
        assertEquals(2, p.with(new ArrayList<>(), HERE).size(), "the same spot is not drawn twice");
        p.look(c, "beacon", 100, 64, 0, w);
        assertEquals(4, p.with(new ArrayList<>(), HERE).size());
        assertTrue(p.text(PlacePreviewTest::text).contains("overlaps") || p.text(PlacePreviewTest::text).contains("gap"), "a plan counts as a neighbor");
        p.lookAway();
        assertTrue(c.finds(RangeType.BEACON) && !c.finds(RangeType.CONDUIT) && c.findsAny());
        c.previewOthers = false;
        assertFalse(c.finds(RangeType.BEACON) || c.findsAny());
        List<RangeShape> found = Collections.emptyList();
        assertEquals(2, p.with(found, HERE).size());
        assertEquals(0, p.with(found, "minecraft:the_nether").size(), "a plan stays in its dimension");
        // placed: only gone once it works
        w.blocks.put("0 64 0", "block.minecraft.beacon");
        assertFalse(p.dropBuilt(w));
        w.built = 2;
        assertTrue(p.dropBuilt(w));
        assertTrue(p.isEmpty());
        for (int i = 0; i < 12; i++) {
            p.look(c, "beacon", i, 64, 0, w);
            p.toggle();
        }
        assertEquals(PlacePreview.MAX_PLANS, p.plans());
        assertFalse(p.toggle(), "again = not planned anymore");
        // the key at nothing takes everything away
        assertTrue(c.picked(new BlockPicks.Result(null, 0, false, true, false)).cleared);
        assertEquals(0, p.plans());
        assertTrue(c.picked(new BlockPicks.Result(null, 0, false, true, false)).nothing());
        c.leaveWorld();
        assertTrue(p.isEmpty());
    }
}
