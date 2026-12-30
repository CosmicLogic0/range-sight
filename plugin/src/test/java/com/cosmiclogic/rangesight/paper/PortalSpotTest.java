package com.cosmiclogic.rangesight.paper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PortalSpotTest {

    private final PortalSpot up = new PortalSpot("world", "world_nether", false, 801, -20, -0.5);
    private final PortalSpot down = new PortalSpot("world_nether", "world", true, -12.5, 60, 3.5);

    @Test
    void matches() {
        assertEquals(100, up.matchX());
        assertEquals(-1, up.matchZ());
        assertEquals(5, up.matchY());
        assertEquals(-100, down.matchX());
        assertEquals(28, down.matchZ());
        assertEquals(60, down.matchY());
    }

    @Test
    void reach() {
        assertEquals(16, up.reach(false));
        assertEquals(128, up.reach(true));
        assertEquals(128, down.reach(false));
    }

    @Test
    void worldsThatBelongTogether() {
        assertEquals("smp_nether", PortalSpot.partner("smp", false));
        assertEquals("smp", PortalSpot.partner("smp_nether", true));
        assertNull(PortalSpot.partner("hell", true));
    }

    @Test
    void text() {
        assertEquals("At the portal match", up.way(100.5, -0.5));
        assertEquals("Portal match: 20 blocks west", up.way(120.5, -0.5));
        assertEquals("In the Nether: X 100, Z -1", PortalSpot.coordinates(false, 801, -0.5));
        assertEquals("In the Overworld: X -100, Z 28", PortalSpot.coordinates(true, -12.5, 3.5));
        assertEquals("&7This portal is right at the matching spot (X &a100&7, Z &a-1&7).", up.arrived(101, 1));
        assertEquals("&7This portal is &a10 blocks &7from the matching spot at X &a100&7, Z &a-1&7. Build one there if the way back ends at another portal.",
                up.arrived(110.5, -0.5));
    }
}
