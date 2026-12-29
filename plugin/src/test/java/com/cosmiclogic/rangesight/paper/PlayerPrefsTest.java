package com.cosmiclogic.rangesight.paper;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerPrefsTest {

    private final PlayerPrefs.Limits all = PlayerPrefs.allowAll();

    @Test
    void everySettingRefusesBadValuesAndCanChange() {
        PlayerPrefs p = new PlayerPrefs();
        PlayerPrefs d = new PlayerPrefs();
        for (PlayerPrefs.Setting s : PlayerPrefs.SETTINGS) {
            String before = p.get(s.key);
            assertNotNull(p.set(s.key, "not a value", all), s.key);
            assertEquals(before, p.get(s.key), s.key);
            p.next(s.key, 1, all);
            assertNotEquals(before, p.get(s.key), s.key);
        }
        p.reset(d);
        assertTrue(p.sameAs(d));
    }

    @Test
    void mapRoundTripKeepsEverything() {
        PlayerPrefs p = new PlayerPrefs();
        p.set("color.beacon", "#FF8800", all);
        p.set("particle", "end_rod", all);
        p.set("actionbar", "on", all);
        Map<String, String> m = p.toMap();
        PlayerPrefs q = new PlayerPrefs();
        assertTrue(q.fromMap(m, all).isEmpty());
        assertTrue(q.sameAs(p));
        assertEquals("custom", q.preset);
    }

    @Test
    void nearestOfEachKeepsWholeBlocks() {
        java.util.List<RangeDrawer.Source> all = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            all.add(RangeDrawer.Source.sphere(RangeType.SPAWNER, i * 10 + 0.5, 64.5, 0.5, 16, null));
            all.add(RangeDrawer.Source.box(RangeType.SPAWNER, i * 10 - 3.5, 63, -3.5, i * 10 + 4.5, 66, 4.5));
        }
        all.add(RangeDrawer.Source.square(RangeType.BEACON, -50, -50, 51, 51, 10));
        assertEquals(3, RangeDrawer.nearestOfEach(all, 1).size(), "one spawner (sphere + box) and one beacon");
        assertEquals(5, RangeDrawer.nearestOfEach(all, 2).size());
        assertEquals(7, RangeDrawer.nearestOfEach(all, 0).size());
        assertEquals(7, RangeDrawer.nearestOfEach(all, 20).size());
    }

    @Test
    void rangesThatWereOnAreRemembered() {
        PlayerPrefs p = new PlayerPrefs();
        p.remember(java.util.EnumSet.of(RangeType.BEACON, RangeType.SCULK));
        assertFalse(p.sameAs(new PlayerPrefs()), "needs a file");
        PlayerPrefs q = new PlayerPrefs();
        assertTrue(q.fromMap(p.toMap(), all).isEmpty());
        assertEquals(p.shown, q.shown);
        q.reset(new PlayerPrefs());
        assertEquals(p.shown, q.shown, "reset keeps which ranges are on");
        assertNull(q.set("remember", "off", all));
        assertTrue(q.shown.isEmpty());
        Map<String, String> m = new PlayerPrefs().toMap();
        m.put("shown", "beacon, dragon");
        assertEquals(1, q.fromMap(m, all).size());
        assertTrue(q.shown.isEmpty() == !q.remember);
    }

    @Test
    void theMobSpotIsSavedWhileItsRangeIsOn() {
        PlayerPrefs p = new PlayerPrefs();
        p.spot = new Spot("my world", 1.234, 64, -5);
        p.remember(java.util.EnumSet.of(RangeType.BEACON));
        assertNull(p.toMap().get("spot"));
        p.remember(java.util.EnumSet.of(RangeType.MOB_SPAWN));
        assertEquals("1.23 64.0 -5.0 my world", p.toMap().get("spot"));
        PlayerPrefs q = new PlayerPrefs();
        assertTrue(q.fromMap(p.toMap(), all).isEmpty());
        assertEquals("my world", q.spot.world);
        q.reset(new PlayerPrefs());
        assertEquals(-5.0, q.spot.z, "a settings reset keeps the spot");
        Map<String, String> m = p.toMap();
        m.put("spot", "over there");
        assertEquals(1, q.fromMap(m, all).size());
        assertNull(q.spot);
        assertTrue(q.shown.contains(RangeType.MOB_SPAWN));
    }

    @Test
    void ownerLimitsAreKept() {
        PlayerPrefs.Limits l = PlayerPrefs.allowAll();
        l.particles = new ArrayList<>(Collections.singletonList("dust"));
        l.maxSize = 2;
        PlayerPrefs p = new PlayerPrefs();
        assertNotNull(p.set("particle", "flame", l));
        assertNotNull(p.set("size", "2.5", l));
        assertNull(p.set("size", "2", l));
        p.next("particle", 1, l);
        assertEquals("dust", p.particle, "next() must skip particles the owner doesn't allow");
        PlayerPrefs over = new PlayerPrefs();
        over.set("size", "4", all);
        assertTrue(over.fitTo(l, new PlayerPrefs()).contains("size"));
        assertEquals(1.0, over.size);
    }

    @Test
    void badSavedValuesFallBackOneByOne() {
        PlayerPrefs p = new PlayerPrefs();
        Map<String, String> m = new PlayerPrefs().toMap();
        m.put("size", "99");
        m.put("color.spawner", "pink");
        m.put("particle", "flame");
        assertEquals(2, p.fromMap(m, all).size());
        assertEquals(1.0, p.size);
        assertEquals("flame", p.particle);
        assertFalse(p.sameAs(new PlayerPrefs()));
    }
}
