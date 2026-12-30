package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Cuts big round ranges at one height (1.11.0): instead of a net of rings around you, the exact edge of the blocks
 * that are in range there, block by block. The height follows the player or stays where they locked it. No Minecraft
 * classes, so every version shares it.
 */
public final class Slice {

    public static final String[] MODES = {"off", "follow", "fixed"};
    public static final String[] LOOKS = {"edge", "grid"};
    /** Blocks between the lines of the "grid" look. */
    static final int GRID = 4;
    /** Above the ground, so the lines don't flicker in the floor. */
    private static final double LIFT = 0.05;

    /** One line of blocks in range: {@link #from} to {@link #to} (both in range). Nothing if from > to. */
    private static final class Row {
        final int from;
        final int to;

        Row(int from, int to) {
            this.from = from;
            this.to = to;
        }

        boolean empty() {
            return from > to;
        }
    }

    private int playerY;
    // The last result and what it was made from: cutting again every frame would be a waste.
    private List<RangeShape> cutFrom;
    private String cutWith;
    private List<RangeShape> cut = Collections.emptyList();
    private boolean anyRound;
    private int width;
    private int blocks;

    /** Where the player's feet are, every tick. */
    void player(double y) {
        playerY = (int) Math.floor(y + 0.01); // farmland and paths are a bit lower than a block, soul sand too
    }

    static boolean on(RangeConfig c) {
        return !"off".equals(c.sliceMode);
    }

    /** The height that is cut: the blocks your feet would be in. */
    int height(RangeConfig c) {
        return "fixed".equals(c.sliceMode) ? c.sliceHeight : playerY;
    }

    /** The key: the slice on or off. While sneaking: keep it at this height, or let it follow again. Returns what to say. */
    Object[] press(RangeConfig c, boolean sneaking) {
        if (sneaking && !"fixed".equals(c.sliceMode)) {
            c.sliceMode = "fixed";
            RangeConfig.Setting height = RangeConfig.setting("slice.height");
            c.sliceHeight = (int) Math.max(height.min, Math.min(height.max, playerY));
        } else {
            c.sliceMode = sneaking || !on(c) ? "follow" : "off";
        }
        c.save();
        return "fixed".equals(c.sliceMode) ? new Object[]{"rangesight.slice.fixed", c.sliceHeight}
                : new Object[]{sneaking ? "rangesight.slice.follow" : "rangesight.slice"};
    }

    /** The HUD's line, or null: the size of the nearest range at this height. */
    Object[] text(RangeConfig c) {
        if (!on(c) || !c.sliceText || !anyRound) {
            return null;
        }
        return blocks == 0 ? new Object[]{"rangesight.hud.slice.none", height(c)}
                : new Object[]{"rangesight.hud.slice", height(c), width, String.format(Locale.ROOT, "%,d", blocks)};
    }

    /** The outlines to draw: big round ones cut, everything else as it is. */
    List<RangeShape> cut(List<RangeShape> shapes, RangeConfig c) {
        if (!on(c)) {
            return shapes;
        }
        int y = height(c);
        String with = y + " " + c.sliceFrom + " " + c.sliceLook + " " + c.sliceLayers + " " + c.sliceGap;
        if (shapes == cutFrom && with.equals(cutWith)) {
            return cut;
        }
        List<RangeShape> out = new ArrayList<>();
        anyRound = false;
        blocks = 0;
        width = 0;
        for (RangeShape s : shapes) {
            if (!cuts(s, c)) {
                out.add(s);
                continue;
            }
            List<Row> rows = rows(s, y);
            if (!anyRound) { // shapes come nearest first
                anyRound = true;
                blocks = count(rows);
                width = widest(rows);
            }
            add(out, s, rows, y, s.color, "grid".equals(c.sliceLook));
            for (int i = 1; i <= c.sliceLayers; i++) {
                for (int side = -1; side <= 1; side += 2) {
                    int at = y + side * i * c.sliceGap;
                    add(out, s, rows(s, at), at, RangeConfig.darker(s.color), false);
                }
            }
        }
        cutFrom = shapes;
        cutWith = with;
        cut = out;
        return out;
    }

    /** Spheres and tall cylinders from the chosen size on. Flat circles are only at one height already. */
    static boolean cuts(RangeShape s, RangeConfig c) {
        return (s.kind == RangeShape.Kind.SPHERE || s.kind == RangeShape.Kind.CIRCLE && s.maxY > s.minY) && s.reach() >= c.sliceFrom;
    }

    private static void add(List<RangeShape> out, RangeShape s, List<Row> rows, int y, int color, boolean grid) {
        if (count(rows) > 0) {
            RangeShape.Segments lines = new RangeShape.Segments(rows.size() * 4);
            edge(lines, rows, left(s), y + LIFT);
            if (grid) {
                grid(lines, rows, left(s), y + LIFT);
            }
            double r = s.reach();
            out.add(RangeShape.flat(s.type, color, lines.done(), middleX(s) - r, middleZ(s) - r, middleX(s) + r, middleZ(s) + r, y + LIFT));
        }
    }

    private static double middleX(RangeShape s) {
        return s.kind == RangeShape.Kind.SPHERE ? s.a : (s.a + s.c) / 2;
    }

    private static double middleZ(RangeShape s) {
        return s.kind == RangeShape.Kind.SPHERE ? s.c : (s.b + s.d) / 2;
    }

    /** The first column of blocks that can be in range. */
    private static int left(RangeShape s) {
        return (int) Math.floor(middleX(s) - s.reach());
    }

    /**
     * The game measures to a player's or mob's feet for most ranges, but to the middle of a block for sculk sensors and
     * conduits (and that is what "blocks in a sphere" means for your own range).
     */
    private static double point(RangeType type) {
        return type == RangeType.SCULK || type == RangeType.CONDUIT || type == RangeType.CUSTOM ? 0.5 : 0;
    }

    /** For every column of blocks from {@link #left}: the blocks (along z) whose middle is in range at height y. */
    private static List<Row> rows(RangeShape s, int y) {
        double r = s.reach();
        double square = r * r;
        if (s.kind == RangeShape.Kind.SPHERE) {
            double dy = y + point(s.type) - s.b;
            square -= dy * dy;
        } else if (y + 0.5 < s.minY || y + 0.5 > s.maxY) {
            square = -1;
        }
        List<Row> out = new ArrayList<>();
        int first = left(s);
        int last = (int) Math.floor(middleX(s) + r);
        for (int x = first; x <= last; x++) {
            double dx = x + 0.5 - middleX(s);
            double rest = square - dx * dx;
            if (rest < 0) {
                out.add(new Row(0, -1));
                continue;
            }
            double half = Math.sqrt(rest);
            out.add(new Row((int) Math.ceil(middleZ(s) - half - 0.5 - 1e-9), (int) Math.floor(middleZ(s) + half - 0.5 + 1e-9)));
        }
        return out;
    }

    private static int count(List<Row> rows) {
        int n = 0;
        for (Row r : rows) {
            n += r.to - r.from + 1;
        }
        return n;
    }

    private static int widest(List<Row> rows) {
        int n = 0;
        for (Row r : rows) {
            n = Math.max(n, r.to - r.from + 1);
        }
        return n;
    }

    /** The staircase around the blocks. Straight parts become one line, however long they are. */
    private static void edge(RangeShape.Segments out, List<Row> rows, int left, double y) {
        Row none = new Row(0, -1);
        int lowStart = 0;
        int highStart = 0;
        for (int i = 0; i <= rows.size(); i++) {
            Row before = i == 0 ? none : rows.get(i - 1);
            Row now = i == rows.size() ? none : rows.get(i);
            double x = left + i;
            boolean lowChanged = before.empty() != now.empty() || !now.empty() && before.from != now.from;
            boolean highChanged = before.empty() != now.empty() || !now.empty() && before.to != now.to;
            if (lowChanged) {
                if (!before.empty()) {
                    out.add(left + lowStart, y, before.from, x, y, before.from);
                }
                lowStart = i;
            }
            if (highChanged) {
                if (!before.empty()) {
                    out.add(left + highStart, y, before.to + 1, x, y, before.to + 1);
                }
                highStart = i;
            }
            if (before.empty() && now.empty()) {
                continue;
            }
            if (before.empty() || now.empty()) {
                Row one = before.empty() ? now : before;
                out.add(x, y, one.from, x, y, one.to + 1);
                continue;
            }
            if (before.from != now.from) {
                out.add(x, y, before.from, x, y, now.from);
            }
            if (before.to != now.to) {
                out.add(x, y, before.to + 1, x, y, now.to + 1);
            }
        }
    }

    /** Lines through the area every {@link #GRID} blocks, on the world's own grid (4 to a chunk). */
    private static void grid(RangeShape.Segments out, List<Row> rows, int left, double y) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int i = 0; i < rows.size(); i++) {
            Row now = rows.get(i);
            if (now.empty()) {
                continue;
            }
            low = Math.min(low, now.from);
            high = Math.max(high, now.to);
            if (i > 0 && !rows.get(i - 1).empty() && Math.floorMod(left + i, GRID) == 0) {
                Row before = rows.get(i - 1);
                out.add(left + i, y, Math.max(before.from, now.from), left + i, y, Math.min(before.to, now.to) + 1);
            }
        }
        for (int z = low; z <= high; z++) {
            if (Math.floorMod(z, GRID) != 0) {
                continue;
            }
            int start = -1;
            for (int i = 0; i <= rows.size(); i++) {
                boolean in = i < rows.size() && rows.get(i).from < z && rows.get(i).to >= z;
                if (in && start < 0) {
                    start = i;
                } else if (!in && start >= 0) {
                    out.add(left + start, y, z, left + i, y, z);
                    start = -1;
                }
            }
        }
    }
}
