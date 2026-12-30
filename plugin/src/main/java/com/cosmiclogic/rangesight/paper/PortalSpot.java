package com.cosmiclogic.rangesight.paper;

/**
 * A nether portal's place, and where it belongs in the other dimension (1.13.0): one block in the Nether is eight in the
 * Overworld. No game code, so it is unit tested. Same math as the Range Sight mod.
 */
final class PortalSpot {

    /** How far around the matching spot the game looks for a portal, in the Overworld and in the Nether (since 1.16.2). */
    static final int REACH = 128;
    static final int NETHER_REACH = 16;

    /** The world it is in, and the one on the other side. */
    final String world;
    final String other;
    final boolean nether;
    final double x;
    final int y;
    final double z;

    PortalSpot(String world, String other, boolean nether, double x, int y, double z) {
        this.world = world;
        this.other = other;
        this.nether = nether;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    static int match(double at, boolean fromNether) {
        return (int) Math.floor(fromNether ? at * 8 : at / 8);
    }

    int matchX() {
        return match(x, nether);
    }

    int matchZ() {
        return match(z, nether);
    }

    /** The same height, but inside the Nether if that's where it is. */
    int matchY() {
        return nether ? y : Math.max(5, Math.min(120, y));
    }

    /** How far the game looks to each side around the matching spot. Before 1.16.2 that was 128 blocks everywhere. */
    int reach(boolean old) {
        return nether || old ? REACH : NETHER_REACH;
    }

    /** "world" and "world_nether" belong together, like the server itself names them. Null if this world has no such name. */
    static String partner(String world, boolean nether) {
        return !nether ? world + "_nether" : world.endsWith("_nether") ? world.substring(0, world.length() - 7) : null;
    }

    /** Blocks between a place in the other dimension and the matching spot there. */
    int away(double px, double pz) {
        return (int) Math.round(Math.hypot(matchX() + 0.5 - px, matchZ() + 0.5 - pz));
    }

    /** "Portal match: 12 blocks east" for someone in the other dimension. */
    String way(double px, double pz) {
        int away = away(px, pz);
        return away <= 1 ? "At the portal match" : "Portal match: " + away + " blocks "
                + SlimeSpots.direction(matchX() + 0.5 - px, matchZ() + 0.5 - pz);
    }

    /** What is said after walking through a portal. */
    String arrived(double px, double pz) {
        int away = away(px, pz);
        String where = "X &a" + matchX() + "&7, Z &a" + matchZ();
        return away <= 3 ? "&7This portal is right at the matching spot (" + where + "&7)."
                : "&7This portal is &a" + away + " blocks &7from the matching spot at " + where + "&7."
                + (away > (nether ? 64 : 8) ? " Build one there if the way back ends at another portal." : "");
    }

    /** "In the Nether: X 12, Z -30" */
    static String coordinates(boolean inNether, double px, double pz) {
        return "In the " + (inNether ? "Overworld" : "Nether") + ": X " + match(px, inNether) + ", Z " + match(pz, inNether);
    }
}
