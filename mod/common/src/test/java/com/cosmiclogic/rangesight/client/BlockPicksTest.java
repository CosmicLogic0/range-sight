package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BlockPicksTest {

    @TempDir
    Path dir;

    private static final String HERE = "minecraft:overworld";

    /** A spawner at x, y, z like the scanner adds it. */
    private static List<RangeShape> spawner(int x, int y, int z) {
        return Arrays.asList(RangeShape.sphere(RangeType.SPAWNER, -1, x + 0.5, y + 0.5, z + 0.5, 16),
                RangeShape.box(RangeType.SPAWNER, -1, x + 0.5 - 4, y - 1, z + 0.5 - 4, x + 0.5 + 4, y + 2, z + 0.5 + 4));
    }

    private static RangeShape beacon(int x, int y, int z, int range) {
        return RangeShape.column(RangeType.BEACON, -1, x - range, z - range, x + 1 + range, z + 1 + range, y - range, 320);
    }

    private static List<RangeShape> base() {
        List<RangeShape> all = new ArrayList<>(spawner(10, 64, 0));
        all.addAll(spawner(10, 64, 6));
        all.add(beacon(-10, 70, -3, 50));
        all.add(RangeShape.column(RangeType.SPAWN_CHUNKS, -1, -80, -80, 80, 80, 0, 256));
        return all;
    }

    @Test
    void everyOutlineOfABlockBelongsToIt() {
        List<RangeShape> s = spawner(-3, -20, 7);
        assertEquals("spawner -3 -20 7 " + HERE, BlockPicks.key(s.get(0), HERE));
        assertEquals(BlockPicks.key(s.get(0), HERE), BlockPicks.key(s.get(1), HERE));
        assertEquals("beacon -10 70 -3 " + HERE, BlockPicks.key(beacon(-10, 70, -3, 50), HERE));
        assertNull(BlockPicks.key(base().get(5), HERE));
    }

    @Test
    void picksWhatThePlayerLooksAt() {
        List<RangeShape> all = base();
        RangeShape hit = BlockPicks.lookedAt(all, 0.5, 65, 0.5, 1, 0, 0, 64);
        assertEquals(10.5, hit.a);
        assertEquals(0.5, hit.c);
        assertEquals(6.5, BlockPicks.lookedAt(all, 0.5, 65, 0.5, 10, 0, 6, 64).c);
        assertEquals(RangeType.BEACON, BlockPicks.lookedAt(all, 0.5, 65, 0.5, -10, 5.5, -3, 64).type);
        assertNull(BlockPicks.lookedAt(all, 0.5, 65, 0.5, 0, 1, 0, 64), "nothing above");
        assertNull(BlockPicks.lookedAt(all, 0.5, 65, 0.5, 1, 0, 0, 8), "too far");
    }

    @Test
    void onlyHideAndBack() {
        RangeConfig c = new RangeConfig(dir);
        c.enterWorld("world/a");
        c.setAll(true);
        List<RangeShape> all = base();
        BlockPicks.Result r = c.picks().press(all, HERE, 0.5, 65, 0.5, 1, 0, 0, 64, false);
        assertTrue(r.on && r.type == RangeType.SPAWNER && r.range == 16);
        assertEquals(3, c.picks().filter(all, c, HERE, 0, 64, 0).size(), "its two outlines and the box around the block");
        assertEquals(all, c.picks().filter(all, c, "minecraft:the_nether", 0, 64, 0), "a pick only counts in its dimension");
        // hiding it instead
        assertTrue(c.picks().press(all, HERE, 0.5, 65, 0.5, 1, 0, 0, 64, true).on);
        assertEquals(4, c.picks().filter(all, c, HERE, 0, 64, 0).size());
        c.save();
        RangeConfig again = new RangeConfig(dir);
        again.load();
        again.enterWorld("world/a");
        assertEquals(1, again.picks().count(true));
        again.enterWorld("world/b");
        assertTrue(again.picks().isEmpty());
        // nothing there: everything back, then a tip
        assertTrue(c.picks().press(all, HERE, 0.5, 65, 0.5, 0, 1, 0, 64, false).cleared);
        assertTrue(c.picks().press(all, HERE, 0.5, 65, 0.5, 0, 1, 0, 64, false).nothing());
    }

    @Test
    void switchedOffRangesAndBrokenBlocks() {
        RangeConfig c = new RangeConfig(dir);
        c.enterWorld("world/a");
        List<RangeShape> all = base();
        assertFalse(c.findsAny());
        c.picks().press(all, HERE, 0.5, 65, 0.5, 1, 0, 0, 64, false);
        assertTrue(c.findsAny() && c.finds(RangeType.SPAWNER) && !c.finds(RangeType.BEACON));
        assertEquals(3, c.picks().filter(all, c, HERE, 0, 64, 0).size());
        for (int i = 0; i < 9; i++) {
            c.picks().filter(new ArrayList<>(), c, HERE, 500, 64, 0);
        }
        assertFalse(c.picks().isEmpty(), "far away it may just not be loaded");
        for (int i = 0; i < 9; i++) {
            c.picks().filter(new ArrayList<>(), c, HERE, 0, 64, 0);
        }
        assertTrue(c.picks().isEmpty(), "a broken block does not keep the rest hidden");
    }

    @Test
    void badPicksInTheFile() {
        BlockPicks p = new BlockPicks();
        assertTrue(p.load("only beacon 1 2 -3 minecraft:overworld"));
        for (String bad : new String[]{"", "only beacon 1 2", "show beacon 1 2 3 x", "only village 1 2 3 x", "hide beacon 1 b 3 x"}) {
            assertFalse(p.load(bad), bad);
        }
        assertEquals("[only beacon 1 2 -3 minecraft:overworld]", p.save().toString());
    }
}
