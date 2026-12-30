package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeSight;
import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The single blocks a player picked in one world by looking at them (1.9.0): show only these, or hide these.
 * Only blocks with a range of their own can be picked, never an area like a village or the spawn chunks.
 * No Minecraft classes, so every version shares it.
 */
public final class BlockPicks {

    /** Most picks kept per world; the oldest go first. */
    static final int MAX = 64;
    /** After this many looks without finding a picked block right next to the player, it was broken: the pick goes away. */
    private static final int GONE = 5;

    /** "beacon 10 64 -3 minecraft:overworld" to true = hidden, false = only these. */
    private final Map<String, Boolean> picks = new LinkedHashMap<>();
    private final Map<String, Integer> missing = new LinkedHashMap<>();

    /** What a press of the key did. */
    public static final class Result {
        /** The block's range type, or null if nothing was picked. */
        public final RangeType type;
        /** How many blocks its range reaches. */
        public final int range;
        public final boolean hide;
        /** Picked (true), or the pick was taken away again (false). */
        public final boolean on;
        /** Nothing to pick there, so every pick was taken away. */
        public final boolean cleared;

        Result(RangeType type, int range, boolean hide, boolean on, boolean cleared) {
            this.type = type;
            this.range = range;
            this.hide = hide;
            this.on = on;
            this.cleared = cleared;
        }

        /** No block there and nothing to take away: the player needs to know how it works. */
        public boolean nothing() {
            return type == null && !cleared;
        }

        /** Language key and arguments of the message ("...: ON" or "...: OFF" follows). */
        public Object[] message(java.util.function.Function<Object[], String> translate) {
            return cleared ? new Object[]{RangeSight.MOD_ID + ".pick.all"}
                    : new Object[]{RangeSight.MOD_ID + (hide ? ".pick.hide" : ".pick.only"), translate.apply(new Object[]{type.labelKey()}), range};
        }
    }

    /** Range types that belong to one block. */
    public static boolean isBlock(RangeType type) {
        return type == RangeType.BEACON || type == RangeType.CONDUIT || type == RangeType.SPAWNER || type == RangeType.SCULK
                || type == RangeType.TRIAL;
    }

    /** The middle of the block an outline belongs to, or null if it doesn't belong to one. */
    static double[] block(RangeShape s) {
        if (!isBlock(s.type)) {
            return null;
        }
        switch (s.kind) {
            case SPHERE:
                return new double[]{s.a, s.b, s.c};
            case COLUMN: // a beacon: its range goes that far down, too
                return new double[]{(s.a + s.c) / 2, s.minY + range(s) + 0.5, (s.b + s.d) / 2};
            case BOX:
                return new double[]{(s.a + s.c) / 2, (s.minY + s.maxY) / 2, (s.b + s.d) / 2};
            default:
                return null;
        }
    }

    private static int range(RangeShape s) {
        return (int) Math.round(s.kind == RangeShape.Kind.SPHERE ? s.d : (s.c - s.a - 1) / 2);
    }

    static String key(RangeShape s, String dimension) {
        double[] at = block(s);
        return at == null ? null : s.type.id + " " + (long) Math.floor(at[0]) + " " + (long) Math.floor(at[1]) + " "
                + (long) Math.floor(at[2]) + " " + dimension;
    }

    /**
     * The outline whose block is closest to where the player looks, also through walls, or null. The farther away the
     * block, the less exact they need to aim.
     */
    static RangeShape lookedAt(List<RangeShape> all, double ex, double ey, double ez, double lx, double ly, double lz, double most) {
        double length = Math.sqrt(lx * lx + ly * ly + lz * lz);
        RangeShape best = null;
        double bestScore = Double.MAX_VALUE;
        for (RangeShape s : all) {
            double[] at = block(s);
            if (at == null || s.kind == RangeShape.Kind.BOX || length == 0) {
                continue;
            }
            double x = at[0] - ex;
            double y = at[1] - ey;
            double z = at[2] - ez;
            double along = (x * lx + y * ly + z * lz) / length;
            if (along < 0 || along > most) {
                continue;
            }
            double off = Math.sqrt(Math.max(0, x * x + y * y + z * z - along * along));
            double allowed = 0.9 + along * 0.035;
            double score = off / allowed + along / most * 0.25;
            if (off <= allowed && (score < bestScore || score == bestScore && best != null && range(s) < range(best))) {
                best = s;
                bestScore = score;
            }
        }
        return best;
    }

    /** What the key does: picks the block the player looks at, takes that pick away again, or without a block there takes all away. */
    Result press(List<RangeShape> all, String dimension, double ex, double ey, double ez, double lx, double ly, double lz, double most, boolean hide) {
        RangeShape target = lookedAt(all, ex, ey, ez, lx, ly, lz, most);
        if (target == null) {
            return new Result(null, 0, hide, true, clear());
        }
        String key = key(target, dimension);
        Boolean before = picks.remove(key); // to the end
        missing.remove(key);
        boolean on = before == null || before != hide;
        if (on) {
            picks.put(key, hide);
            while (picks.size() > MAX) {
                picks.remove(picks.keySet().iterator().next());
            }
        }
        return new Result(target.type, range(target), hide, on, false);
    }

    /** Takes every pick away; false if there were none. */
    boolean clear() {
        boolean any = !picks.isEmpty();
        picks.clear();
        missing.clear();
        return any;
    }

    /** Back to every block of the ranges that are on; hidden blocks stay hidden. */
    void clearOnly() {
        picks.values().removeIf(hidden -> !hidden);
    }

    public boolean isEmpty() {
        return picks.isEmpty();
    }

    /** How many blocks are picked: shown alone, or hidden. */
    public int count(boolean hidden) {
        int n = 0;
        for (boolean h : picks.values()) {
            n += h == hidden ? 1 : 0;
        }
        return n;
    }

    /** True if a block of this type is shown alone, so it has to be looked for even when its range is off. */
    boolean needs(RangeType type) {
        for (Map.Entry<String, Boolean> e : picks.entrySet()) {
            if (!e.getValue() && e.getKey().startsWith(type.id + " ")) {
                return true;
            }
        }
        return false;
    }

    private boolean anyOnly(String dimension) {
        for (Map.Entry<String, Boolean> e : picks.entrySet()) {
            if (!e.getValue() && e.getKey().endsWith(" " + dimension)) {
                return true;
            }
        }
        return false;
    }

    /** Leaves out what the player doesn't want to see. {@code all} is what the last look around found. */
    List<RangeShape> filter(List<RangeShape> all, RangeConfig c, String dimension, double px, double py, double pz) {
        if (picks.isEmpty()) {
            return all;
        }
        boolean gone = forgetBroken(all, dimension, px, py, pz);
        boolean only = anyOnly(dimension);
        List<RangeShape> out = new ArrayList<>();
        Set<String> marked = new HashSet<>();
        for (RangeShape s : all) {
            String key = key(s, dimension);
            Boolean pick = key == null ? null : picks.get(key);
            if (only ? pick == null || pick : key != null && (!c.isEnabled(s.type) || pick != null)) {
                continue;
            }
            out.add(s);
            if (only && c.pickBox && marked.add(key)) {
                double[] at = block(s);
                out.add(RangeShape.box(s.type, c.color(s.type), at[0] - 0.52, at[1] - 0.52, at[2] - 0.52, at[0] + 0.52, at[1] + 0.52, at[2] + 0.52));
            }
        }
        if (gone) {
            c.save();
        }
        return out;
    }

    /** A picked block that isn't there anymore must not keep everything else hidden. Only sure close to the player. */
    private boolean forgetBroken(List<RangeShape> all, String dimension, double px, double py, double pz) {
        Set<String> found = new HashSet<>();
        for (RangeShape s : all) {
            found.add(key(s, dimension));
        }
        List<String> broken = new ArrayList<>();
        for (String key : picks.keySet()) {
            String[] p = key.split(" ", 5);
            double x = Long.parseLong(p[1]) - px;
            double z = Long.parseLong(p[3]) - pz;
            if (!p[4].equals(dimension) || found.contains(key) || Math.abs(x) > 16 || Math.abs(z) > 16) {
                missing.remove(key);
            } else if (missing.merge(key, 1, Integer::sum) >= GONE) {
                broken.add(key);
            }
        }
        for (String key : broken) {
            picks.remove(key);
            missing.remove(key);
        }
        return !broken.isEmpty();
    }

    // ------------------------------------------------------------------ in the config file

    /** "only beacon 10 64 -3 minecraft:overworld" */
    List<String> save() {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Boolean> e : picks.entrySet()) {
            out.add((e.getValue() ? "hide " : "only ") + e.getKey());
        }
        return out;
    }

    /** False if this isn't a pick. */
    boolean load(String text) {
        String[] p = text.trim().split("\\s+");
        if (p.length != 6 || !p[0].equals("only") && !p[0].equals("hide") || RangeType.byId(p[1]) == null || !isBlock(RangeType.byId(p[1]))) {
            return false;
        }
        try {
            picks.put(p[1] + " " + Long.parseLong(p[2]) + " " + Long.parseLong(p[3]) + " " + Long.parseLong(p[4]) + " " + p[5], p[0].equals("hide"));
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
