package com.cosmiclogic.rangesight.paper;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The range of a block before it is placed (1.10.0): what the block in a player's hand would reach at the spot they look
 * at, and the spots they keep with /range plan to compare.
 */
final class Preview {

    /** Most planned blocks per player; the oldest go first. */
    static final int MAX_PLANS = 8;
    /** How far away the spot can be, in blocks. */
    static final int REACH = 32;

    private Preview() {
    }

    /** One block that isn't there yet. */
    static final class Spot {
        final RangeType type;
        /** "beacon", "sculk_sensor"... */
        final String block;
        final String world;
        final int x;
        final int y;
        final int z;
        final int range;
        /** False if the pyramid or frame that this range needs still has to be built. */
        final boolean built;
        final List<RangeDrawer.Source> sources = new ArrayList<>();

        Spot(String block, String world, int x, int y, int z, int found, String levels) {
            this.block = block;
            this.type = type(block);
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            int now = reach(block, found);
            int shown = now;
            if (block.equals("beacon") && !levels.equals("auto")) {
                shown = RangeMath.beaconRange(Integer.parseInt(levels));
            } else if (now == 0) {
                shown = reach(block, block.equals("beacon") ? 4 : 42); // everything built
            }
            range = shown;
            built = shown <= now;
            if (type == RangeType.BEACON) {
                sources.add(RangeDrawer.Source.square(type, x - shown, z - shown, x + 1 + shown, z + 1 + shown, y - shown));
            } else {
                sources.add(RangeDrawer.Source.sphere(type, x + 0.5, y + 0.5, z + 0.5, shown, null));
            }
            if (type == RangeType.SPAWNER) {
                int r = RangeMath.SPAWNER_DEFAULT_SPAWN_RANGE;
                sources.add(RangeDrawer.Source.box(type, x + 0.5 - r, y - 1, z + 0.5 - r, x + 0.5 + r, y + 2, z + 0.5 + r));
            } else if (block.equals("sculk_shrieker")) {
                RangeDrawer.Source dark = RangeDrawer.Source.sphere(type, x + 0.5, y + 0.5, z + 0.5, RangeMath.SHRIEKER_DARKNESS_RANGE, null);
                dark.dark = true;
                sources.add(dark);
            }
            sources.add(RangeDrawer.Source.box(type, x, y, z, x + 1, y + 1, z + 1)); // the block itself
        }

        boolean at(Spot o) {
            return o != null && block.equals(o.block) && x == o.x && y == o.y && z == o.z && world.equals(o.world);
        }

        String name() {
            String text = block.replace('_', ' ');
            return Character.toUpperCase(text.charAt(0)) + text.substring(1);
        }
    }

    /** The range a block has, or null. Takes the block's name in small letters. */
    static RangeType type(String block) {
        switch (block) {
            case "beacon": return RangeType.BEACON;
            case "conduit": return RangeType.CONDUIT;
            case "spawner": return RangeType.SPAWNER;
            case "sculk_sensor":
            case "calibrated_sculk_sensor":
            case "sculk_shrieker": return RangeType.SCULK;
            case "trial_spawner":
            case "vault": return RangeType.TRIAL;
            default: return null;
        }
    }

    static String name(Material m) {
        String n = m.name().toLowerCase(java.util.Locale.ROOT);
        return n.equals("mob_spawner") ? "spawner" : n;
    }

    /** How far the block reaches with this many pyramid levels or frame blocks, or 0 if it doesn't work yet. */
    static int reach(String block, int found) {
        switch (block) {
            case "beacon": return RangeMath.beaconRange(found);
            case "conduit": return RangeMath.conduitRange(found);
            case "spawner": return RangeMath.SPAWNER_DEFAULT_PLAYER_RANGE;
            case "calibrated_sculk_sensor": return RangeMath.sculkSensorRange(true);
            case "sculk_sensor": return RangeMath.sculkSensorRange(false);
            case "sculk_shrieker": return RangeMath.SHRIEKER_LISTEN_RANGE;
            case "trial_spawner": return RangeDrawer.TRIAL_SPAWNER_DEFAULT_RANGE;
            case "vault": return RangeDrawer.VAULT_ACTIVATION_RANGE;
            default: return 0;
        }
    }

    private static int found(World world, String block, int x, int y, int z) {
        return block.equals("beacon") ? RangeDrawer.beaconLevels(world, x, y, z)
                : block.equals("conduit") ? RangeDrawer.conduitFrames(world, x, y, z) : 0;
    }

    /** What the player is about to place, or null: the main hand first, then the other one. */
    static Spot held(Player player, String levels) {
        for (ItemStack item : new ItemStack[]{player.getInventory().getItemInMainHand(), player.getInventory().getItemInOffHand()}) {
            if (item != null && type(name(item.getType())) != null) {
                Location eye = player.getEyeLocation();
                return look(player.getWorld(), name(item.getType()), eye.toVector(), eye.getDirection(), levels);
            }
        }
        return null;
    }

    /** The free block in front of the first solid one in this direction, or null if there is none close enough. */
    static Spot look(World world, String block, Vector eye, Vector look, String levels) {
        if (look.lengthSquared() == 0) {
            return null;
        }
        Vector step = look.clone().normalize().multiply(0.05);
        Vector at = eye.clone();
        int[] free = null;
        int x = 0;
        int y = 0;
        int z = 0;
        for (int i = 0; i <= REACH * 20; i++, at.add(step)) {
            int nx = at.getBlockX();
            int ny = at.getBlockY();
            int nz = at.getBlockZ();
            if (i > 0 && nx == x && ny == y && nz == z) {
                continue;
            }
            x = nx;
            y = ny;
            z = nz;
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                return null;
            }
            if (world.getBlockAt(x, y, z).getType().isSolid()) {
                return free == null ? null : new Spot(block, world.getName(), free[0], free[1], free[2],
                        found(world, block, free[0], free[1], free[2]), levels);
            }
            free = new int[]{x, y, z};
        }
        return null;
    }

    /** Keeps this spot, or takes it away again. True = kept. */
    static boolean toggle(List<Spot> plans, Spot spot) {
        if (plans.removeIf(p -> p.at(spot))) {
            return false;
        }
        plans.add(spot);
        if (plans.size() > MAX_PLANS) {
            plans.remove(0);
        }
        return true;
    }

    /** Planned blocks that are there now and work don't need their plan anymore. */
    static void dropBuilt(List<Spot> plans, World world) {
        plans.removeIf(p -> p.world.equals(world.getName()) && world.isChunkLoaded(p.x >> 4, p.z >> 4)
                && name(world.getBlockAt(p.x, p.y, p.z).getType()).equals(p.block)
                && reach(p.block, found(world, p.block, p.x, p.y, p.z)) > 0);
    }

    /** Blocks between the edges of two ranges; below 0 they overlap. Beacons reach up to the sky, so only the sides count. */
    static double away(RangeDrawer.Source a, RangeDrawer.Source b) {
        if (a.kind == RangeDrawer.Kind.SQUARE) {
            return Math.max(Math.max(a.x1 - b.x2, b.x1 - a.x2), Math.max(a.z1 - b.z2, b.z1 - a.z2));
        }
        double x = a.cx - b.cx;
        double y = a.cy - b.cy;
        double z = a.cz - b.cz;
        double d = Math.sqrt(x * x + y * y + z * z) - a.radius - b.radius;
        return Math.abs(d) < 1e-6 ? 0 : d;
    }

    /** "Beacon here: 50 blocks once its pyramid is built, overlaps 2" */
    static String text(Spot spot, List<RangeDrawer.Source> others) {
        RangeDrawer.Source mine = spot.sources.get(0);
        String own = Picks.key(mine, spot.world);
        Set<String> seen = new HashSet<>();
        int overlaps = 0;
        double gap = -1;
        for (RangeDrawer.Source o : others) {
            String key = Picks.key(o, spot.world);
            if (o.type != mine.type || o.kind != mine.kind || o.dark || key == null || key.equals(own) || !seen.add(key)) {
                continue;
            }
            double away = away(mine, o);
            if (away < 0) {
                overlaps++;
            } else if (gap < 0 || away < gap) {
                gap = away;
            }
        }
        return spot.name() + " here: " + spot.range + " blocks"
                + (spot.built ? "" : spot.type == RangeType.BEACON ? " once its pyramid is built" : " once its frame is built")
                + (overlaps > 0 ? ", overlaps " + overlaps : gap >= 0 ? ", " + Math.round(gap) + " blocks to the next one" : "");
    }
}
