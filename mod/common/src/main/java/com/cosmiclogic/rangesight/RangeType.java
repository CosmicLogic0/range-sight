package com.cosmiclogic.rangesight;

import java.util.ArrayList;
import java.util.List;

/**
 * Every range Range Sight can show. Each has its own default color and toggle key.
 * Default keys are numpad 1-8, * and / (numpad 0 = all), written as GLFW key numbers (321-328, 332, 331, 320) so this file doesn't need
 * the GLFW library on the compile path (26.3 builds don't have it). Minecraft 26.3 numbers its keys differently, so 26.x
 * builds translate these with client.KeyNames.
 */
public enum RangeType {
    BEACON("beacon", 0xFF55FFFF, 321, null, null),
    CONDUIT("conduit", 0xFF3C8CFF, 322, new int[]{1, 13, 0}, null),
    SPAWNER("spawner", 0xFFFF5050, 323, null, null),
    RAID("raid", 0xFFFF9933, 324, new int[]{1, 14, 0}, null),
    SCULK("sculk", 0xFF1ED9C8, 325, new int[]{1, 17, 0}, null),
    /** Minecraft 1.21.9 removed spawn chunks. */
    SPAWN_CHUNKS("spawn_chunks", 0xFFFFE14D, 326, null, new int[]{1, 21, 9}),
    /** Trial spawners and vaults (Minecraft 1.21+). */
    TRIAL("trial", 0xFFB06CFF, 327, new int[]{1, 21, 0}, null),
    /** What counts as a village, which is also where a raid can start (1.5.0). */
    VILLAGE("village", 0xFF7CE03C, 328, null, null),
    /** Where mobs can spawn and when they disappear, around a spot the player picks (1.6.0). Numpad *. */
    MOB_SPAWN("mob_spawn", 0xFFFF7AC8, 332, null, null),
    /** The player's own range: any size, around a spot they pick (1.7.0). Numpad /. */
    CUSTOM("custom", 0xFFC8FF00, 331, null, null);

    public final String id;
    public final int defaultColor;
    public final int defaultKey;
    /** First Minecraft version that has this range, or null for every version. */
    private final int[] since;
    /** First Minecraft version that no longer has it, or null. */
    private final int[] until;

    RangeType(String id, int defaultColor, int defaultKey, int[] since, int[] until) {
        this.id = id;
        this.defaultColor = defaultColor;
        this.defaultKey = defaultKey;
        this.since = since;
        this.until = until;
    }

    public String keyName() {
        return "key." + RangeSight.MOD_ID + "." + id;
    }

    public String labelKey() {
        return RangeSight.MOD_ID + ".type." + id;
    }

    /** True if this Minecraft version (e.g. {1, 20, 1} or {26, 3, 0}) has this kind of block. */
    public boolean availableIn(int[] mc) {
        return (since == null || RangeMath.compare(mc, since) >= 0) && (until == null || RangeMath.compare(mc, until) < 0);
    }

    /** The range types this Minecraft version has: only these get a key and a settings row. */
    public static List<RangeType> availableTypes(int[] mc) {
        List<RangeType> out = new ArrayList<>();
        for (RangeType type : values()) {
            if (type.availableIn(mc)) {
                out.add(type);
            }
        }
        return out;
    }

    public static RangeType byId(String id) {
        for (RangeType type : values()) {
            if (type.id.equalsIgnoreCase(id)) {
                return type;
            }
        }
        return null;
    }

    public static final String KEY_CATEGORY = "key.categories." + RangeSight.MOD_ID;
    public static final String KEY_ALL = "key." + RangeSight.MOD_ID + ".all";
    public static final int KEY_ALL_DEFAULT = 320; // numpad 0
    public static final String KEY_SETTINGS = "key." + RangeSight.MOD_ID + ".settings";
    public static final int KEY_SETTINGS_DEFAULT = 330; // numpad . (decimal)
    /** Show or hide the HUD (1.2.0). */
    public static final String KEY_HUD = "key." + RangeSight.MOD_ID + ".hud";
    public static final int KEY_HUD_DEFAULT = 329; // numpad 9
    /** Opens the quick menu (1.8.0). */
    public static final String KEY_QUICK = "key." + RangeSight.MOD_ID + ".quick";
    public static final int KEY_QUICK_DEFAULT = 334; // numpad +
    /** Switches to the next saved set of ranges (1.8.0). */
    public static final String KEY_NEXT_SET = "key." + RangeSight.MOD_ID + ".next_set";
    public static final int KEY_NEXT_SET_DEFAULT = 333; // numpad -
    /** Shows only the range of the block you look at, or hides it while sneaking (1.9.0). */
    public static final String KEY_PICK = "key." + RangeSight.MOD_ID + ".pick";
    public static final int KEY_PICK_DEFAULT = 335; // numpad Enter
    /** Cuts big round ranges at one height (1.11.0). Every numpad key is taken, so the player picks one. */
    public static final String KEY_SLICE = "key." + RangeSight.MOD_ID + ".slice";
    /** Shows slime chunks (1.12.0). No key at first either. */
    public static final String KEY_SLIME = "key." + RangeSight.MOD_ID + ".slime";
    /** Shows which nether portals link (1.13.0). No key at first either. */
    public static final String KEY_PORTALS = "key." + RangeSight.MOD_ID + ".portals";
}
