package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which nether portals link to each other (1.13.0). One block in the Nether is eight in the Overworld; the game takes the
 * portal nearest to the matching spot, or builds a new one if there is none in reach. The client only knows the dimension
 * it is in, so portals are remembered when the player comes near them. No Minecraft classes, so every version shares it.
 */
public final class Portals {

    static final int OVERWORLD = 0;
    static final int NETHER = -1;
    /** The End and dimensions of other mods: no portal links there. */
    static final int OTHER = 1;
    /** Portals this close to the player are noticed, and half as far up and down. */
    static final int SIGHT = 16;
    /** The game looks this far around the matching spot in the Overworld, on every version. */
    static final int REACH = 128;
    /** Most portals remembered in one world; the oldest go first. */
    static final int MAX = 200;
    private static final int LONGEST = 23;
    private static final double LIFT = 0.06;
    static final int BOTH_WAYS = 0xFF55FF55;
    static final int ONE_WAY = 0xFFFFAA00;
    static final int NO_PARTNER = 0xFFAAAAAA;

    /** The game's blocks around the player. */
    interface World {
        boolean loaded(int x, int z);

        boolean portal(int x, int y, int z);
    }

    /** A portal that was seen, or the place of one the player plans to build. */
    static final class Portal {
        final boolean plan;
        final boolean nether;
        /** The lowest portal block with the smallest x and z. */
        final int x;
        final int y;
        final int z;
        final boolean alongX;
        final int width;
        final int height;

        Portal(boolean plan, boolean nether, int x, int y, int z, boolean alongX, int width, int height) {
            this.plan = plan;
            this.nether = nether;
            this.x = x;
            this.y = y;
            this.z = z;
            this.alongX = alongX;
            this.width = width;
            this.height = height;
        }

        double middleX() {
            return x + (alongX ? width : 1) / 2.0;
        }

        double middleZ() {
            return z + (alongX ? 1 : width) / 2.0;
        }

        /** The matching block in the other dimension, for someone who walks through the middle. */
        int matchX() {
            return match(middleX(), nether);
        }

        int matchZ() {
            return match(middleZ(), nether);
        }

        /** The same height, but inside the Nether if that's where it is. */
        int matchY() {
            return nether ? y : Math.max(5, Math.min(120, y));
        }

        private boolean touches(Portal o) {
            return nether == o.nether && x < o.x + (o.alongX ? o.width : 1) && o.x < x + (alongX ? width : 1)
                    && z < o.z + (o.alongX ? 1 : o.width) && o.z < z + (alongX ? 1 : width) && y < o.y + o.height && o.y < y + height;
        }

        private boolean same(Portal o) {
            return plan == o.plan && nether == o.nether && x == o.x && y == o.y && z == o.z && alongX == o.alongX && width == o.width && height == o.height;
        }

        double distanceSq(double px, double py, double pz) {
            double dx = middleX() - px;
            double dy = Math.max(y, Math.min(y + height, py)) - py;
            double dz = middleZ() - pz;
            return dx * dx + dy * dy + dz * dz;
        }

        @Override
        public String toString() { // how it is saved
            return (plan ? "plan " : "portal ") + (nether ? "nether " : "overworld ") + x + " " + y + " " + z + (alongX ? " x " : " z ") + width + " " + height;
        }
    }

    /** What is saved: the portals of every world and server, the last visited one at the end. */
    private final Map<String, List<Portal>> worlds = new LinkedHashMap<>();
    private int dimension = OTHER;
    private int netherReach = 16;
    private boolean lowest;
    private double px;
    private double py;
    private double pz;
    private int column;
    private int changes;

    private String madeWith;
    private List<RangeShape> made = Collections.emptyList();
    // The last list this was added to, so nothing is copied while nothing changes.
    private List<RangeShape> joinedTo;
    private List<RangeShape> joinedMade;
    private List<RangeShape> joined;

    /** The other dimension's block that belongs to this one. */
    static int match(double at, boolean fromNether) {
        return (int) Math.floor(fromNether ? at * 8 : at / 8);
    }

    /** The portals of the world the player is in. */
    List<Portal> known(RangeConfig c) {
        return c.world() == null ? Collections.<Portal>emptyList() : worlds.getOrDefault(c.world(), Collections.<Portal>emptyList());
    }

    int count(RangeConfig c, boolean nether) {
        int n = 0;
        for (Portal p : known(c)) {
            n += !p.plan && p.nether == nether ? 1 : 0;
        }
        return n;
    }

    Portal plan(RangeConfig c) {
        for (Portal p : known(c)) {
            if (p.plan) {
                return p;
            }
        }
        return null;
    }

    /**
     * Every tick. Looks for portals around the player, one row of blocks at a time, and forgets the ones that are gone.
     * old = Minecraft 1.12.2, which looks 128 blocks far in the Nether too and only measures to the lowest portal blocks.
     */
    void tick(RangeConfig c, World world, int inDimension, double x, double y, double z, boolean old) {
        dimension = inDimension;
        px = x;
        py = y;
        pz = z;
        netherReach = old ? REACH : 16;
        lowest = old;
        if (!c.portalsShow || dimension == OTHER || c.world() == null) {
            return;
        }
        column = (column + 1) % (2 * SIGHT + 1);
        look(c, world, (int) Math.floor(x) - SIGHT + column, (int) Math.floor(y), (int) Math.floor(z));
    }

    /** Everything around the player at once. */
    void lookAround(RangeConfig c, World world) {
        for (int i = 0; i <= 2 * SIGHT && dimension != OTHER && c.world() != null; i++) {
            look(c, world, (int) Math.floor(px) - SIGHT + i, (int) Math.floor(py), (int) Math.floor(pz));
        }
    }

    private void look(RangeConfig c, World world, int x, int cy, int cz) {
        boolean nether = dimension == NETHER;
        List<Portal> now = null;
        for (Portal p : known(c)) {
            if (!p.plan && p.nether == nether && p.x == x && Math.abs(p.z - cz) <= SIGHT && Math.abs(p.y - cy) <= SIGHT / 2
                    && world.loaded(p.x, p.z) && !world.portal(p.x, p.y, p.z)) {
                now = now == null ? new ArrayList<>(known(c)) : now;
                now.remove(p);
            }
        }
        for (int z = cz - SIGHT; z <= cz + SIGHT; z++) {
            for (int y = cy - SIGHT / 2; y <= cy + SIGHT / 2; y++) {
                if (world.portal(x, y, z)) {
                    Portal found = whole(world, nether, x, y, z);
                    List<Portal> in = now == null ? known(c) : now;
                    boolean there = false;
                    for (Portal p : in) {
                        there |= p.same(found);
                    }
                    if (!there) {
                        now = new ArrayList<>(in);
                        now.removeIf(p -> p.touches(found) || p.plan && p.nether == nether && p.distanceSq(found.middleX(), found.y, found.middleZ()) <= 9);
                        now.add(found);
                    }
                    y = found.y + found.height; // the rest of this column belongs to it
                }
            }
        }
        if (now != null) {
            put(c, now);
        }
    }

    private void put(RangeConfig c, List<Portal> now) {
        while (now.size() > MAX) {
            now.remove(0);
        }
        worlds.remove(c.world()); // to the end
        if (!now.isEmpty()) {
            worlds.put(c.world(), now);
        }
        while (worlds.size() > RangeConfig.MAX_WORLDS) {
            worlds.remove(worlds.keySet().iterator().next());
        }
        changes++;
        c.save();
    }

    /** The portal this block belongs to. */
    static Portal whole(World w, boolean nether, int x, int y, int z) {
        for (int i = 0; i < LONGEST && w.portal(x, y - 1, z); i++) {
            y--;
        }
        boolean alongX = w.portal(x - 1, y, z) || w.portal(x + 1, y, z);
        for (int i = 0; i < LONGEST && w.portal(alongX ? x - 1 : x, y, alongX ? z : z - 1); i++) {
            x -= alongX ? 1 : 0;
            z -= alongX ? 0 : 1;
        }
        int width = 1;
        while (width < LONGEST && w.portal(alongX ? x + width : x, y, alongX ? z : z + width)) {
            width++;
        }
        int height = 1;
        while (height < LONGEST && w.portal(x, y + height, z)) {
            height++;
        }
        return new Portal(false, nether, x, y, z, alongX, width, height);
    }

    /** The player left the world. */
    void clear() {
        dimension = OTHER;
    }

    /** Removes the planned portal. */
    void dropPlan(RangeConfig c) {
        List<Portal> now = new ArrayList<>(known(c));
        if (now.remove(plan(c))) {
            put(c, now);
        }
    }

    /** Forgets every portal of this world, also the planned one. */
    void forget(RangeConfig c) {
        if (c.world() != null) {
            put(c, new ArrayList<>());
        }
    }

    // ---------------------------------------------------------------- the game's rule

    private int reach(boolean inNether) {
        return inNether ? netherReach : REACH;
    }

    /** The portal someone comes out of who walks into this one; null = the game builds a new one (or there is one the player never saw). */
    Portal leadsTo(Portal from, List<Portal> all) {
        int tx = from.matchX();
        int tz = from.matchZ();
        int reach = reach(!from.nether);
        Portal best = null;
        long bestSq = 0;
        int bestY = 0;
        for (Portal p : all) {
            if (p.nether == from.nether) {
                continue;
            }
            for (int i = 0; i < p.width; i++) {
                long dx = p.x + (p.alongX ? i : 0) - tx;
                long dz = p.z + (p.alongX ? 0 : i) - tz;
                if (Math.abs(dx) > reach || Math.abs(dz) > reach) {
                    continue;
                }
                for (int j = 0; j < (lowest ? 1 : p.height); j++) {
                    long dy = p.y + j - from.y;
                    long sq = dx * dx + dy * dy + dz * dz;
                    if (best == null || sq < bestSq || sq == bestSq && p.y + j < bestY) {
                        best = p;
                        bestSq = sq;
                        bestY = p.y + j;
                    }
                }
            }
        }
        return best;
    }

    /** Green: links both ways. Orange: the way back ends at another portal or at none. Gray: no partner known. */
    int state(Portal p, List<Portal> all) {
        Portal to = leadsTo(p, all);
        return to == null ? NO_PARTNER : leadsTo(to, all) == p ? BOTH_WAYS : ONE_WAY;
    }

    // ---------------------------------------------------------------- key and HUD

    /** The key: links on or off. While sneaking: plan a portal where the player stands, or remove the plan next to them. Returns what to say. */
    Object[] press(RangeConfig c, boolean sneaking) {
        if (!sneaking) {
            c.portalsShow = !c.portalsShow;
            c.save();
            return new Object[]{c.portalsShow && dimension == OTHER ? "rangesight.portals.nowhere" : "rangesight.portals"};
        }
        if (dimension == OTHER || c.world() == null) {
            return new Object[]{"rangesight.portals.nowhere"};
        }
        c.portalsShow = true;
        Portal old = plan(c);
        List<Portal> now = new ArrayList<>(known(c));
        now.remove(old);
        if (old != null && old.nether == (dimension == NETHER) && old.distanceSq(px, py, pz) <= 9) {
            put(c, now);
            return new Object[]{"rangesight.portals.plan"};
        }
        Portal p = here(true);
        now.add(p);
        put(c, now);
        return new Object[]{p.nether ? "rangesight.portals.plan.overworld" : "rangesight.portals.plan.nether", p.matchX(), p.matchY(), p.matchZ()};
    }

    boolean pressed(RangeConfig c, boolean sneaking) {
        return sneaking ? plan(c) != null : c.portalsShow;
    }

    /** A portal where the player stands. */
    private Portal here(boolean plan) {
        return new Portal(plan, dimension == NETHER, (int) Math.floor(px), (int) Math.floor(py + 0.01), (int) Math.floor(pz), true, 1, 3);
    }

    /** The HUD's lines; empty if there is nothing to say. The key, its arguments, and the direction's key last. */
    List<Object[]> text(RangeConfig c) {
        List<Object[]> out = new ArrayList<>();
        if (!c.portalsShow || dimension == OTHER) {
            return out;
        }
        boolean nether = dimension == NETHER;
        if (c.portalsCoords) {
            out.add(new Object[]{nether ? "rangesight.hud.portals.overworld" : "rangesight.hud.portals.nether", match(px, nether), match(pz, nether)});
        }
        if (!c.portalsText) {
            return out;
        }
        List<Portal> all = known(c);
        List<Portal> mine = nearest(all, false, 1);
        Portal at = !mine.isEmpty() && mine.get(0).distanceSq(px, py, pz) <= 64 ? mine.get(0) : null;
        if (at != null) {
            Portal to = leadsTo(at, all);
            Portal back = to == null ? null : leadsTo(to, all);
            out.add(to == null ? new Object[]{"rangesight.hud.portals.none"} : back == null ? new Object[]{"rangesight.hud.portals.lost", to.x, to.y, to.z} : back == at ? new Object[]{"rangesight.hud.portals.both", to.x, to.y, to.z}
                    : new Object[]{"rangesight.hud.portals.other", to.x, to.y, to.z, back.x, back.y, back.z});
        } else {
            Portal to = leadsTo(here(false), all);
            out.add(to == null ? new Object[]{"rangesight.hud.portals.new"} : new Object[]{"rangesight.hud.portals.here", to.x, to.y, to.z});
        }
        for (Portal p : nearest(all, true, 1)) { // the way to the matching spot of the nearest portal over there
            double dx = p.matchX() + 0.5 - px;
            double dz = p.matchZ() + 0.5 - pz;
            int away = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            out.add(away <= 1 ? new Object[]{"rangesight.hud.portals.match.here", p.x, p.z}
                    : new Object[]{"rangesight.hud.portals.match", p.x, p.z, away, SlimeChunks.direction(dx, dz)});
        }
        return out;
    }

    /** The portals nearest to the player: of this dimension, or of the other one, measured to their matching spots. */
    private List<Portal> nearest(List<Portal> all, boolean other, int most) {
        List<Portal> out = new ArrayList<>();
        for (Portal p : all) {
            if ((p.nether == (dimension == NETHER)) != other) {
                out.add(p);
            }
        }
        out.sort((a, b) -> Double.compare(other ? matchSq(a) : a.distanceSq(px, py, pz), other ? matchSq(b) : b.distanceSq(px, py, pz)));
        return out.size() > most ? new ArrayList<>(out.subList(0, most)) : out;
    }

    private double matchSq(Portal p) {
        double dx = p.matchX() + 0.5 - px;
        double dz = p.matchZ() + 0.5 - pz;
        return dx * dx + dz * dz;
    }

    // ---------------------------------------------------------------- drawing

    /** Everything that is drawn, with the portals. */
    List<RangeShape> with(List<RangeShape> shapes, RangeConfig c) {
        if (!c.portalsShow || dimension == OTHER || known(c).isEmpty()) {
            madeWith = null;
            return shapes;
        }
        String now = c.world() + " " + changes + " " + dimension + " " + Math.floor(px / 4) + " " + Math.floor(py + 0.01) + " " + Math.floor(pz / 4) + " "
                + netherReach + " " + c.portalsArea + " " + c.portalsLinks + " " + c.portalsCount + " " + c.portalsColor;
        if (!now.equals(madeWith)) {
            madeWith = now;
            made = shapes(c);
        }
        if (shapes != joinedTo || made != joinedMade) {
            joinedTo = shapes;
            joinedMade = made;
            joined = new ArrayList<>(shapes);
            joined.addAll(made);
        }
        return joined;
    }

    private List<RangeShape> shapes(RangeConfig c) {
        List<Portal> all = known(c);
        List<RangeShape> out = new ArrayList<>();
        double feet = Math.floor(py + 0.01) + LIFT;
        for (Portal p : nearest(all, true, c.portalsCount)) { // the matching spots of the portals over there
            double x = p.matchX();
            double y = p.matchY();
            double z = p.matchZ();
            RangeShape.Segments s = new RangeShape.Segments(16);
            box(s, x, y, z, x + 1, y + 3, z + 1);
            s.add(x, y + LIFT, z, x + 1, y + LIFT, z + 1);
            s.add(x + 1, y + LIFT, z, x, y + LIFT, z + 1);
            out.add(tall(c.portalsColor, s, x, y, z, x + 1, y + 3, z + 1));
            if (c.portalsArea) { // a portal in here can be the one it leads to
                int r = reach(dimension == NETHER);
                RangeShape.Segments area = new RangeShape.Segments(4);
                RangeShape.rect(area, x - r, z - r, x + r + 1, z + r + 1, feet);
                out.add(RangeShape.flat(RangeType.MOB_SPAWN, RangeConfig.darker(c.portalsColor), area.done(), x - r, z - r, x + r + 1, z + r + 1, feet));
            }
        }
        for (Portal p : nearest(all, false, c.portalsCount)) { // the ones here, in the color of how they link
            int color = p.plan ? c.portalsColor : state(p, all);
            double x2 = p.x + (p.alongX ? p.width : 1);
            double z2 = p.z + (p.alongX ? 1 : p.width);
            RangeShape.Segments s = new RangeShape.Segments(12);
            box(s, p.x, p.y, p.z, x2, p.y + p.height, z2);
            out.add(tall(color, s, p.x, p.y, p.z, x2, p.y + p.height, z2));
            Portal to = c.portalsLinks ? leadsTo(p, all) : null;
            if (to != null) { // from the portal to the matching spot of the one it leads to: how far off it is
                double tx = to.matchX() + 0.5;
                double ty = to.matchY() + 1.5;
                double tz = to.matchZ() + 0.5;
                double y = p.y + 1.5;
                RangeShape.Segments line = new RangeShape.Segments(1);
                line.add(p.middleX(), y, p.middleZ(), tx, ty, tz);
                out.add(tall(color, line, Math.min(p.middleX(), tx), Math.min(y, ty), Math.min(p.middleZ(), tz),
                        Math.max(p.middleX(), tx), Math.max(y, ty), Math.max(p.middleZ(), tz)));
            }
        }
        return out;
    }

    private static void box(RangeShape.Segments s, double x1, double y1, double z1, double x2, double y2, double z2) {
        RangeShape.rect(s, x1, z1, x2, z2, y1);
        RangeShape.rect(s, x1, z1, x2, z2, y2);
        for (double x : new double[]{x1, x2}) {
            for (double z : new double[]{z1, z2}) {
                s.add(x, y1, z, x, y2, z);
            }
        }
    }

    /** Only these lines: no ring at the player's height, like a round range has. */
    private static RangeShape tall(int color, RangeShape.Segments s, double x1, double y1, double z1, double x2, double y2, double z2) {
        return RangeShape.flat(RangeType.MOB_SPAWN, color, s.done(), x1, z1, x2, z2, (y1 + y2) / 2);
    }

    // ---------------------------------------------------------------- saving

    Map<String, List<String>> save() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<Portal>> e : worlds.entrySet()) {
            List<String> in = new ArrayList<>();
            for (Portal p : e.getValue()) {
                in.add(p.toString());
            }
            out.put(e.getKey(), in);
        }
        return out;
    }

    /** False if the text isn't a portal. */
    boolean load(String world, String text) {
        String[] t = text.trim().split(" +");
        if (t.length != 8 || !t[0].equals("plan") && !t[0].equals("portal") || !t[1].equals("nether") && !t[1].equals("overworld")
                || !t[5].equals("x") && !t[5].equals("z")) {
            return false;
        }
        try {
            Portal p = new Portal(t[0].equals("plan"), t[1].equals("nether"), Integer.parseInt(t[2]), Integer.parseInt(t[3]), Integer.parseInt(t[4]),
                    t[5].equals("x"), Integer.parseInt(t[6]), Integer.parseInt(t[7]));
            if (Math.abs((long) p.x) > 30000000 || Math.abs((long) p.z) > 30000000 || Math.abs((long) p.y) > 4096 || p.width < 1 || p.width > LONGEST
                    || p.height < 1 || p.height > LONGEST) {
                return false;
            }
            List<Portal> in = worlds.computeIfAbsent(world, w -> new ArrayList<>());
            if (in.size() < MAX) {
                in.add(p);
            }
            changes++;
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
