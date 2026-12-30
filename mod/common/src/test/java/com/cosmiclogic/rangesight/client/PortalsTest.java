package com.cosmiclogic.rangesight.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortalsTest {

    @TempDir
    Path dir;
    private RangeConfig c;
    private Portals portals;
    private final Set<String> blocks = new HashSet<>();
    private boolean loaded = true;
    private final Portals.World world = new Portals.World() {
        @Override
        public boolean loaded(int x, int z) {
            return loaded;
        }

        @Override
        public boolean portal(int x, int y, int z) {
            return blocks.contains(x + " " + y + " " + z);
        }
    };

    @BeforeEach
    void setUp() {
        c = new RangeConfig(dir);
        c.enterWorld("server/a");
        c.portalsShow = true;
        portals = c.portals();
    }

    private void build(int x, int y, int z, boolean alongX, int width, int height) {
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < height; j++) {
                blocks.add((alongX ? x + i : x) + " " + (y + j) + " " + (alongX ? z : z + i));
            }
        }
    }

    private void walk(int dimension, double x, double y, double z) {
        for (int i = 0; i < 33; i++) {
            portals.tick(c, world, dimension, x, y, z, false);
        }
    }

    private Portals.Portal add(String text) {
        assertTrue(portals.load("server/a", text), text);
        return portals.known(c).get(portals.known(c).size() - 1);
    }

    @Test
    void coordinates() {
        assertEquals(-1, Portals.match(-0.5, false));
        assertEquals(12, Portals.match(100, false));
        assertEquals(-4, Portals.match(-0.5, true));
        assertEquals(100, Portals.match(12.5, true));
    }

    @Test
    void portalsAreSeenRememberedAndForgotten() {
        build(5, 64, -3, true, 4, 5);
        build(-10, 60, 12, false, 2, 3);
        walk(Portals.OVERWORLD, 0.5, 62, 0.5);
        assertEquals(2, portals.count(c, false));
        Portals.Portal big = portals.known(c).get(1);
        assertEquals("portal overworld 5 64 -3 x 4 5", big.toString());
        assertEquals("portal overworld -10 60 12 z 2 3", portals.known(c).get(0).toString());
        assertEquals(7, big.middleX());

        RangeConfig again = new RangeConfig(dir);
        again.load();
        again.enterWorld("server/a");
        assertEquals(2, again.portals().count(again, false));
        assertTrue(again.badValues.isEmpty());

        blocks.clear();
        loaded = false;
        walk(Portals.OVERWORLD, 0.5, 62, 0.5);
        assertEquals(2, portals.count(c, false), "the chunk isn't there yet");
        loaded = true;
        walk(Portals.NETHER, 0.5, 62, 0.5);
        assertEquals(2, portals.count(c, false), "another dimension");
        walk(Portals.OVERWORLD, 500, 62, 0.5);
        assertEquals(2, portals.count(c, false), "far away");
        walk(Portals.OVERWORLD, 0.5, 62, 0.5);
        assertEquals(0, portals.count(c, false));
    }

    @Test
    void aPortalThatWasBuiltBiggerIsStillOne() {
        build(5, 64, -3, true, 2, 3);
        walk(Portals.NETHER, 0.5, 62, 0.5);
        build(3, 64, -3, true, 5, 5);
        walk(Portals.NETHER, 0.5, 62, 0.5);
        assertEquals(1, portals.known(c).size());
        assertEquals("portal nether 3 64 -3 x 5 5", portals.known(c).get(0).toString());
    }

    @Test
    void nothingIsLookedForWhileItIsOff() {
        c.portalsShow = false;
        build(5, 64, -3, true, 2, 3);
        walk(Portals.OVERWORLD, 0.5, 62, 0.5);
        assertTrue(portals.known(c).isEmpty());
        assertTrue(portals.text(c).isEmpty());
        List<RangeShape> none = new java.util.ArrayList<>();
        assertSame(none, portals.with(none, c));
    }

    @Test
    void linksLikeTheGame() {
        walk(Portals.OVERWORLD, 0, 64, 0);
        Portals.Portal a = add("portal overworld 800 64 800 x 2 3"); // matches 100, 100
        assertEquals(Portals.NO_PARTNER, portals.state(a, portals.known(c)));
        Portals.Portal edge = add("portal nether 116 64 100 z 2 3");
        assertSame(edge, portals.leadsTo(a, portals.known(c)), "16 blocks is still in reach");
        assertEquals(Portals.ONE_WAY, portals.state(a, portals.known(c)), "932 is 131 blocks from 801");
        Portals.Portal near = add("portal nether 98 64 99 x 2 3");
        assertSame(near, portals.leadsTo(a, portals.known(c)));
        Portals.Portal wrong = add("portal overworld 780 64 780 x 2 3");
        assertSame(near, portals.leadsTo(wrong, portals.known(c)));
        assertSame(a, portals.leadsTo(near, portals.known(c)));
        assertEquals(Portals.ONE_WAY, portals.state(wrong, portals.known(c)));
        portals.forget(c);
        a = add("portal overworld 800 64 800 x 2 3");
        add("portal nether 117 64 100 z 2 3");
        assertNull(portals.leadsTo(a, portals.known(c)), "17 blocks is too far");
        portals.tick(c, world, Portals.OVERWORLD, 0, 64, 0, true);
        assertNotNull(portals.leadsTo(a, portals.known(c)), "but not on 1.12.2");
    }

    @Test
    void heightCounts() {
        walk(Portals.OVERWORLD, 0, 64, 0);
        Portals.Portal a = add("portal overworld 800 20 800 x 2 3");
        add("portal nether 100 100 100 x 2 3");
        Portals.Portal low = add("portal nether 110 22 100 x 2 3");
        assertSame(low, portals.leadsTo(a, portals.known(c)));
    }

    @Test
    void planning() {
        walk(Portals.OVERWORLD, 80.5, -20, -80.5);
        assertArrayEquals(new Object[]{"rangesight.portals.plan.nether", 10, 5, -11}, portals.press(c, true));
        assertTrue(portals.pressed(c, true));
        Portals.Portal plan = portals.plan(c);
        assertEquals("plan overworld 80 -20 -81 x 1 3", plan.toString());
        assertEquals(0, portals.count(c, false));
        walk(Portals.NETHER, 10.5, 60, -10.5);
        assertEquals("rangesight.hud.portals.match.here", portals.text(c).get(2)[0]);
        assertEquals("rangesight.hud.portals.here", portals.text(c).get(1)[0]);
        walk(Portals.OVERWORLD, 80.5, -20, -80.5);
        build(81, -20, -82, true, 2, 3); // built next to the plan
        walk(Portals.OVERWORLD, 80.5, -20, -80.5);
        assertNull(portals.plan(c));
        assertEquals(1, portals.count(c, false));
        portals.press(c, true);
        assertNotNull(portals.plan(c));
        portals.press(c, true);
        assertNull(portals.plan(c));
        portals.press(c, true);
        portals.dropPlan(c);
        assertNull(portals.plan(c));
        assertEquals(1, portals.count(c, false));
        walk(Portals.OTHER, 0, 60, 0);
        assertEquals("rangesight.portals.nowhere", portals.press(c, true)[0]);
    }

    @Test
    void hudAndDrawing() {
        walk(Portals.OVERWORLD, 801, 64, 790);
        add("portal overworld 800 64 800 x 2 3");
        assertArrayEquals(new Object[]{"rangesight.hud.portals.nether", 100, 98}, portals.text(c).get(0));
        assertEquals("rangesight.hud.portals.new", portals.text(c).get(1)[0]);
        assertEquals(2, portals.text(c).size());
        add("portal nether 101 64 100 x 2 3"); // matches 816, 804
        assertEquals("rangesight.hud.portals.here", portals.text(c).get(1)[0]);
        assertArrayEquals(new Object[]{"rangesight.hud.portals.match", 101, 100, 21, "rangesight.direction.se"}, portals.text(c).get(2));
        walk(Portals.OVERWORLD, 801, 90, 790); // too high to be looked at
        List<RangeShape> none = new java.util.ArrayList<>();
        List<RangeShape> drawn = portals.with(none, c);
        assertEquals(4, drawn.size());
        assertSame(drawn, portals.with(none, c));
        RangeShape area = drawn.get(1);
        assertEquals(257, area.c - area.a);
        assertEquals(816 - 128, area.a);
        assertEquals(Portals.BOTH_WAYS, drawn.get(2).color);
        c.portalsArea = false;
        c.portalsLinks = false;
        assertEquals(2, portals.with(none, c).size());
        portals.forget(c);
        assertSame(none, portals.with(none, c));
    }

    @Test
    void badPortalsAreNotLoaded() {
        for (String bad : new String[]{"", "portal", "portal nether 1 2 3 x 2", "portal nether 1 2 3 y 2 3", "door nether 1 2 3 x 2 3",
                "portal end 1 2 3 x 2 3", "portal nether 1 2 3 x 0 3", "portal nether 1 2 3 x 2 99", "portal nether 99999999999 2 3 x 2 3",
                "portal nether -2147483648 2 3 x 2 3"}) {
            assertFalse(portals.load("server/a", bad), bad);
        }
    }
}
