package com.cosmiclogic.rangesight.paper;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlimeSpotsTest {

    private final SlimeSpots s = new SlimeSpots(12345, SlimeSpots.GAME);

    @Test
    void aroundIsSortedAndOnlySlimeChunks() {
        List<SlimeSpots.Area> all = s.around(100.5, -200.5, 16);
        assertTrue(all.size() > 60 && all.size() < 160, "" + all.size());
        double last = 0;
        for (SlimeSpots.Area a : all) {
            assertTrue(s.slime(a.x, a.z));
            assertTrue(a.distance(100.5, -200.5) >= last);
            last = a.distance(100.5, -200.5);
        }
        assertEquals(all.get(0).distance(100.5, -200.5), s.nearest(100.5, -200.5).distance(100.5, -200.5));
    }

    @Test
    void anotherSlimeSeedGivesOtherChunks() {
        SlimeSpots other = new SlimeSpots(12345, 5);
        int different = 0;
        for (int x = 0; x < 50; x++) {
            different += s.slime(x, 3) != other.slime(x, 3) ? 1 : 0;
        }
        assertTrue(different > 0);
    }

    @Test
    void theBestSquareHasTheMost() {
        SlimeSpots.Area best = s.best(8, 8, 3);
        int most = 0;
        for (int x = -24; x <= 22; x++) {
            for (int z = -24; z <= 22; z++) {
                int n = 0;
                for (int i = 0; i < 9; i++) {
                    n += s.slime(x + i % 3, z + i / 3) ? 1 : 0;
                }
                most = Math.max(most, n);
            }
        }
        assertEquals(most, best.slimes);
        assertEquals("In the best spot (" + most + " in 3x3)", SlimeSpots.bestText(best, best.middleX(), best.middleZ()));
        assertEquals("Best spot (" + most + " in 3x3): 100 blocks east", SlimeSpots.bestText(best, best.x * 16 - 100, best.middleZ()));
    }

    @Test
    void words() {
        SlimeSpots.Area near = s.nearest(8, 8);
        assertEquals("In a slime chunk", s.text(near.middleX(), 39.9, near.middleZ()));
        assertEquals("In a slime chunk, go below Y 40", s.text(near.middleX(), 40, near.middleZ()));
        assertEquals("northwest", SlimeSpots.direction(-5, -5));
        assertEquals("north", SlimeSpots.direction(0, -5));
        assertEquals("south", SlimeSpots.direction(0, 5));
        assertEquals("west", SlimeSpots.direction(-5, 0));
    }
}
