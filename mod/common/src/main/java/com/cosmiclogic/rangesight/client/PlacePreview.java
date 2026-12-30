package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeMath;
import com.cosmiclogic.rangesight.RangeSight;
import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * The range of a block before it is placed (1.10.0): what the block in the player's hand would reach at the spot they
 * look at, and up to {@link #MAX_PLANS} spots they keep to compare. No Minecraft classes, so every version shares it;
 * the game is asked through {@link World}.
 */
public final class PlacePreview {

    /** Most planned blocks at once; the oldest go first. */
    static final int MAX_PLANS = 8;
    /** Pyramid levels to assume: "auto" = the ones that are there, or all four if there are none yet. */
    public static final String[] BEACON_SIZES = {"auto", "1", "2", "3", "4"};

    /** What this class needs to know about the world. */
    interface World {
        /** The block's name like "beacon", or anything else if it has no range. */
        String block(int x, int y, int z);

        /** Pyramid levels under a beacon there, or conduit frame blocks around a conduit there. */
        int built(String block, int x, int y, int z);

        /** The top of the world, where a beacon's range ends. */
        double top();

        String dimension();
    }

    /** One block that isn't there yet. */
    private static final class Spot {
        final String block;
        final int x;
        final int y;
        final int z;
        final String dimension;
        final int range;
        /** False if the pyramid or frame that this range needs still has to be built. */
        final boolean built;
        final int color;
        final List<RangeShape> shapes;

        Spot(String block, int x, int y, int z, String dimension, int range, boolean built, int color, List<RangeShape> shapes) {
            this.block = block;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dimension = dimension;
            this.range = range;
            this.built = built;
            this.color = color;
            this.shapes = shapes;
        }

        boolean at(Spot o) {
            return o != null && block.equals(o.block) && x == o.x && y == o.y && z == o.z && dimension.equals(o.dimension);
        }
    }

    /** The block in the player's hand, where they look, or null. */
    private Spot current;
    private final List<Spot> plans = new ArrayList<>();
    /** The last list {@link #with} made, and what it was made from. */
    private List<RangeShape> joined;
    private List<RangeShape> joinedFrom;
    private String joinedIn;
    private boolean overlapsShown;
    private int overlaps;
    private int gap;

    /** The range a block has, or null if Range Sight has none for it. Takes "beacon" and "block.minecraft.beacon". */
    static RangeType type(String block) {
        switch (name(block)) {
            case "beacon":
                return RangeType.BEACON;
            case "conduit":
                return RangeType.CONDUIT;
            case "spawner":
                return RangeType.SPAWNER;
            case "sculk_sensor":
            case "calibrated_sculk_sensor":
            case "sculk_shrieker":
                return RangeType.SCULK;
            case "trial_spawner":
            case "vault":
                return RangeType.TRIAL;
            default:
                return null;
        }
    }

    /** "beacon" for Minecraft's own blocks, "" for blocks of other mods. */
    static String name(String block) {
        if (block == null) {
            return "";
        }
        if (block.startsWith("block.minecraft.")) {
            return block.substring("block.minecraft.".length());
        }
        return block.indexOf('.') < 0 && block.indexOf(':') < 0 ? block : "";
    }

    /** How far the block reaches with what is built around it, or 0 if it doesn't work yet. */
    static int range(String block, int built) {
        switch (block) {
            case "beacon":
                return RangeMath.beaconRange(built);
            case "conduit":
                return RangeMath.conduitRange(built);
            case "spawner":
                return RangeMath.SPAWNER_DEFAULT_PLAYER_RANGE;
            case "calibrated_sculk_sensor":
                return RangeMath.sculkSensorRange(true);
            case "sculk_sensor":
                return RangeMath.sculkSensorRange(false);
            case "sculk_shrieker":
                return RangeMath.SHRIEKER_LISTEN_RANGE;
            case "trial_spawner":
                return RangeMath.TRIAL_SPAWNER_DEFAULT_RANGE;
            case "vault":
                return (int) RangeMath.VAULT_DEFAULT_RANGE;
            default:
                return 0;
        }
    }

    private static Spot spot(RangeConfig c, String block, int x, int y, int z, World world) {
        int built = world.built(block, x, y, z);
        int now = range(block, built);
        int shown = now;
        if (block.equals("beacon") && !c.previewBeacon.equals("auto")) {
            shown = RangeMath.beaconRange(Integer.parseInt(c.previewBeacon));
        } else if (now == 0) {
            shown = range(block, block.equals("beacon") ? 4 : 42); // everything built
        }
        RangeType type = type(block);
        int color = c.color(type);
        double mx = x + 0.5;
        double my = y + 0.5;
        double mz = z + 0.5;
        List<RangeShape> s = new ArrayList<>();
        if (type == RangeType.BEACON) {
            s.add(RangeShape.column(type, color, x - shown, z - shown, x + 1 + shown, z + 1 + shown, y - shown, Math.max(world.top(), y + 1)));
        } else {
            s.add(RangeShape.sphere(type, color, mx, my, mz, shown));
        }
        if (type == RangeType.SPAWNER) {
            int r = RangeMath.SPAWNER_DEFAULT_SPAWN_RANGE;
            s.add(RangeShape.box(type, c.spawnBoxColor(), mx - r, y - 1, mz - r, mx + r, y + 2, mz + r));
        } else if (block.equals("sculk_shrieker")) {
            s.add(RangeShape.sphere(type, c.darknessColor(), mx, my, mz, RangeMath.SHRIEKER_DARKNESS_RANGE));
        }
        s.add(RangeShape.box(type, color, mx - 0.52, my - 0.52, mz - 0.52, mx + 0.52, my + 0.52, mz + 0.52)); // the block itself
        return new Spot(block, x, y, z, world.dimension(), shown, shown <= now, color, s);
    }

    /**
     * The player holds this block and would place it there. True if the world has to be looked through again, because
     * the ranges of this kind are now wanted.
     */
    boolean look(RangeConfig c, String heldBlock, int x, int y, int z, World world) {
        String block = name(heldBlock);
        RangeType before = searching();
        if (type(block) == null) {
            return lookAway();
        }
        Spot next = spot(c, block, x, y, z, world);
        if (!next.at(current) || next.range != current.range || next.built != current.built || next.color != current.color) {
            current = next;
            joined = null;
        }
        return before != searching();
    }

    /** No such block in the player's hands, or they look at the sky. Same answer as {@link #look}. */
    boolean lookAway() {
        boolean was = current != null;
        current = null;
        if (was) {
            joined = null;
        }
        return was;
    }

    /** The kind of range the player is about to place, or null. */
    RangeType searching() {
        return current == null ? null : type(current.block);
    }

    /** Ranges of this kind help to find a good spot right now. */
    boolean wants(RangeType type) {
        if (searching() == type) {
            return true;
        }
        for (Spot p : plans) {
            if (type(p.block) == type) {
                return true;
            }
        }
        return false;
    }

    boolean isEmpty() {
        return current == null && plans.isEmpty();
    }

    /** Keeps the spot the player looks at, or takes it away again. Null = no block to plan with, so nothing happened. */
    Boolean toggle() {
        if (current == null) {
            return null;
        }
        joined = null;
        if (plans.removeIf(p -> p.at(current))) {
            return false;
        }
        plans.add(current);
        if (plans.size() > MAX_PLANS) {
            plans.remove(0);
        }
        return true;
    }

    /** Takes every planned spot away; false if there were none. */
    boolean clearPlans() {
        boolean any = !plans.isEmpty();
        plans.clear();
        joined = null;
        return any;
    }

    /** Another world: nothing here counts there. */
    void clear() {
        clearPlans();
        current = null;
    }

    public int plans() {
        return plans.size();
    }

    /** A planned block that is there now and works doesn't need its plan anymore. True if one went away. */
    boolean dropBuilt(World world) {
        boolean gone = plans.removeIf(p -> p.dimension.equals(world.dimension()) && p.block.equals(name(world.block(p.x, p.y, p.z)))
                && range(p.block, world.built(p.block, p.x, p.y, p.z)) > 0);
        if (gone) {
            joined = null;
        }
        return gone;
    }

    /** Everything to draw: what was found, the planned blocks and the one in the player's hand. */
    List<RangeShape> with(List<RangeShape> found, String dimension) {
        if (isEmpty()) {
            return found;
        }
        if (joined != null && joinedFrom == found && dimension.equals(joinedIn)) {
            return joined;
        }
        List<RangeShape> all = new ArrayList<>(found);
        for (Spot p : plans) {
            if (p.dimension.equals(dimension) && !p.at(current)) {
                all.addAll(p.shapes);
            }
        }
        count(all, dimension);
        if (current != null) {
            all.addAll(current.shapes);
        }
        joinedFrom = found;
        joinedIn = dimension;
        joined = Collections.unmodifiableList(all);
        return joined;
    }

    /** How many others of the same kind this one would overlap, and how far the next one is if there are none. */
    private void count(List<RangeShape> others, String dimension) {
        overlaps = 0;
        gap = -1;
        overlapsShown = current != null;
        if (current == null) {
            return;
        }
        RangeShape mine = current.shapes.get(0);
        String own = BlockPicks.key(mine, dimension);
        Set<String> seen = new HashSet<>();
        for (RangeShape o : others) {
            String key = BlockPicks.key(o, dimension);
            if (o.type != mine.type || o.kind != mine.kind || key == null || key.equals(own) || !seen.add(key)) {
                continue;
            }
            double away = away(mine, o);
            if (away < 0) {
                overlaps++;
            } else if (gap < 0 || away < gap) {
                gap = (int) Math.round(away);
            }
        }
    }

    /** Blocks between the edges of two ranges; below 0 they overlap. Beacons reach up to the sky, so only the sides count. */
    static double away(RangeShape a, RangeShape b) {
        if (a.kind == RangeShape.Kind.COLUMN) {
            return Math.max(Math.max(a.a - b.c, b.a - a.c), Math.max(a.b - b.d, b.b - a.d));
        }
        double x = a.a - b.a;
        double y = a.b - b.b;
        double z = a.c - b.c;
        double d = Math.sqrt(x * x + y * y + z * z) - a.d - b.d;
        return Math.abs(d) < 1e-6 ? 0 : d;
    }

    /** "Beacon here: 50 blocks, once its base is built, overlaps 2", or null if the player isn't about to place one. */
    String text(Function<Object[], String> translate) {
        if (current == null) {
            return null;
        }
        String id = RangeSight.MOD_ID + ".preview.";
        StringBuilder s = new StringBuilder(translate.apply(new Object[]{id + "here",
                translate.apply(new Object[]{id + "block." + current.block}), current.range}));
        if (!current.built) {
            s.append(", ").append(translate.apply(new Object[]{id + "unbuilt." + current.block}));
        }
        if (overlapsShown && overlaps > 0) {
            s.append(", ").append(translate.apply(new Object[]{id + "overlaps", overlaps}));
        } else if (overlapsShown && gap >= 0) {
            s.append(", ").append(translate.apply(new Object[]{id + "gap", gap}));
        }
        return s.toString();
    }

    /** Language key and arguments for the message when a spot is kept or taken away. */
    Object[] message(Function<Object[], String> translate) {
        return new Object[]{RangeSight.MOD_ID + ".preview.plan", translate.apply(new Object[]{RangeSight.MOD_ID + ".preview.block." + current.block}),
                current.x, current.y, current.z};
    }

    /** The color of the line of text. */
    int color() {
        return current == null ? -1 : current.color;
    }
}
