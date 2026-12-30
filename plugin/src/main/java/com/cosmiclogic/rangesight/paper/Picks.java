package com.cosmiclogic.rangesight.paper;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The single blocks a player picked by looking at them (1.9.0): show only these, or hide these. */
final class Picks {

    /** Most picks kept per player; the oldest go first. */
    static final int MAX = 64;
    /** How far away a block can be, in blocks. Works through walls. */
    static final double REACH = 64;

    /** "beacon 10 64 -3 world" to true = hidden, false = only these. */
    private final Map<String, Boolean> blocks = new LinkedHashMap<>();

    static boolean isBlock(RangeType type) {
        return type == RangeType.BEACON || type == RangeType.CONDUIT || type == RangeType.SPAWNER || type == RangeType.SCULK
                || type == RangeType.TRIAL;
    }

    /** The middle of the block this outline belongs to, or null (villages, raids...). */
    static double[] block(RangeDrawer.Source s) {
        if (!isBlock(s.type)) {
            return null;
        }
        // A beacon's square starts as far below the beacon as it goes to the sides.
        double y = s.kind == RangeDrawer.Kind.SQUARE ? s.minY + range(s) + 0.5 : s.cy;
        return new double[]{s.cx, y, s.cz};
    }

    static int range(RangeDrawer.Source s) {
        return (int) Math.round(s.kind == RangeDrawer.Kind.SQUARE ? (s.x2 - s.x1 - 1) / 2 : s.radius);
    }

    static String key(RangeDrawer.Source s, String world) {
        double[] at = block(s);
        return at == null ? null : s.type.id + " " + (long) Math.floor(at[0]) + " " + (long) Math.floor(at[1]) + " "
                + (long) Math.floor(at[2]) + " " + world;
    }

    /** The outline whose block is closest to where the player looks, or null. Far blocks need less exact aim. */
    static RangeDrawer.Source lookedAt(List<RangeDrawer.Source> all, double ex, double ey, double ez, double lx, double ly, double lz) {
        double length = Math.sqrt(lx * lx + ly * ly + lz * lz);
        RangeDrawer.Source best = null;
        double bestScore = Double.MAX_VALUE;
        for (RangeDrawer.Source s : all) {
            double[] at = block(s);
            if (at == null || s.kind == RangeDrawer.Kind.BOX || s.dark || length == 0) {
                continue;
            }
            double x = at[0] - ex;
            double y = at[1] - ey;
            double z = at[2] - ez;
            double along = (x * lx + y * ly + z * lz) / length;
            if (along < 0 || along > REACH) {
                continue;
            }
            double off = Math.sqrt(Math.max(0, x * x + y * y + z * z - along * along));
            double allowed = 0.9 + along * 0.035;
            double score = off / allowed + along / REACH * 0.25;
            if (off <= allowed && score < bestScore) {
                best = s;
                bestScore = score;
            }
        }
        return best;
    }

    /** Picks this block, or takes the same pick away again. True = picked now. */
    boolean toggle(String key, boolean hide) {
        Boolean before = blocks.remove(key);
        if (before != null && before == hide) {
            return false;
        }
        blocks.put(key, hide);
        while (blocks.size() > MAX) {
            blocks.remove(blocks.keySet().iterator().next());
        }
        return true;
    }

    /** Takes every pick away; false if there were none. */
    boolean clear() {
        boolean any = !blocks.isEmpty();
        blocks.clear();
        return any;
    }

    /** Back to every block of the ranges that are on; hidden blocks stay hidden. */
    void clearOnly() {
        blocks.values().removeIf(hidden -> !hidden);
    }

    boolean isEmpty() {
        return blocks.isEmpty();
    }

    int count(boolean hidden) {
        int n = 0;
        for (boolean h : blocks.values()) {
            n += h == hidden ? 1 : 0;
        }
        return n;
    }

    /** True if only picked blocks are shown in this world. */
    boolean only(String world) {
        for (Map.Entry<String, Boolean> e : blocks.entrySet()) {
            if (!e.getValue() && e.getKey().endsWith(" " + world) && e.getKey().split(" ", 5)[4].equals(world)) {
                return true;
            }
        }
        return false;
    }

    /** What has to be drawn: the ranges that are on, or just the kinds of the picked blocks. */
    Set<RangeType> types(Set<RangeType> on, String world) {
        if (!only(world)) {
            return on;
        }
        Set<RangeType> out = EnumSet.noneOf(RangeType.class);
        for (Map.Entry<String, Boolean> e : blocks.entrySet()) {
            if (!e.getValue()) {
                out.add(RangeType.byId(e.getKey().split(" ", 2)[0]));
            }
        }
        return out;
    }

    /** Leaves out what the player doesn't want to see. */
    List<RangeDrawer.Source> filter(List<RangeDrawer.Source> all, String world) {
        if (blocks.isEmpty()) {
            return all;
        }
        boolean only = only(world);
        List<RangeDrawer.Source> out = new ArrayList<>();
        for (RangeDrawer.Source s : all) {
            String key = key(s, world);
            Boolean pick = key == null ? null : blocks.get(key);
            if (only ? pick != null && !pick : pick == null || !pick) {
                out.add(s);
            }
        }
        return out;
    }

    /** A picked block that was broken must not keep everything else hidden. Blocks in chunks that aren't loaded stay picked. */
    void forgetBroken(org.bukkit.World world) {
        blocks.keySet().removeIf(key -> {
            String[] p = key.split(" ", 5);
            int x = Integer.parseInt(p[1]);
            int z = Integer.parseInt(p[3]);
            if (!p[4].equals(world.getName()) || !world.isChunkLoaded(x >> 4, z >> 4)) {
                return false;
            }
            String now = world.getBlockAt(x, Integer.parseInt(p[2]), z).getType().name();
            switch (RangeType.byId(p[0])) {
                case BEACON: return !now.equals("BEACON");
                case CONDUIT: return !now.equals("CONDUIT");
                case SPAWNER: return !now.equals("SPAWNER") && !now.equals("MOB_SPAWNER");
                case TRIAL: return !now.equals("TRIAL_SPAWNER") && !now.equals("VAULT");
                default: return !now.contains("SCULK");
            }
        });
    }

    void copyFrom(Picks o) {
        Map<String, Boolean> copy = new LinkedHashMap<>(o.blocks);
        blocks.clear();
        blocks.putAll(copy);
    }

    /** "only beacon 10 64 -3 world|hide spawner 1 2 3 world"; empty = nothing picked. */
    @Override
    public String toString() {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, Boolean> e : blocks.entrySet()) {
            out.append(out.length() == 0 ? "" : "|").append(e.getValue() ? "hide " : "only ").append(e.getKey());
        }
        return out.toString();
    }

    /** Reads what {@link #toString} wrote; reports what isn't a pick and skips it. */
    void load(String text, List<String> problems) {
        blocks.clear();
        for (String pick : text == null || text.isEmpty() ? new String[0] : text.split("\\|")) {
            String[] p = pick.split(" ", 6);
            RangeType type = p.length == 6 ? RangeType.byId(p[1]) : null;
            if (type == null || !isBlock(type) || !pick.matches("(only|hide) \\S+ -?\\d{1,9} -?\\d{1,9} -?\\d{1,9} .+")) {
                problems.add("picked: '" + pick + "' is not a block");
                continue;
            }
            blocks.put(pick.substring(5), p[0].equals("hide"));
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Picks && ((Picks) o).blocks.equals(blocks);
    }

    @Override
    public int hashCode() {
        return blocks.hashCode();
    }
}
