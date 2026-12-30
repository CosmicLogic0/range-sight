package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeSight;
import com.cosmiclogic.rangesight.RangeType;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * config/rangesight.json. Every setting is listed once in {@link #SETTINGS} (key, kind, limits), and loading, saving,
 * checking, the settings screen, "Reset to defaults" and the automatic tests all go through that list.
 *
 * <p>Rules: missing keys get their defaults (so new options appear by themselves and old files keep working); a bad
 * value is reported (log + one chat note) and the default is used for that one setting; a file that isn't JSON at all
 * is kept as {@code rangesight.json.broken-<date>} and every setting starts from its default.
 */
public final class RangeConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Kinds of settings, for checking values and for the settings screen. */
    public enum Kind { BOOL, INT, FLOAT, CHOICE, COLOR, COLOR_AUTO }

    /** One setting: its JSON key (dots = nested objects), the Java field behind it, and its limits. */
    public static final class Setting {
        public final String key;
        public final Kind kind;
        public final double min;
        public final double max;
        public final double step;
        public final String[] choices;
        final String field;
        /** Screen page the setting is shown on. */
        public final String page;

        Setting(String page, String key, String field, Kind kind, double min, double max, double step, String... choices) {
            this.page = page;
            this.key = key;
            this.field = field;
            this.kind = kind;
            this.min = min;
            this.max = max;
            this.step = step;
            this.choices = choices;
        }

        /** Language key of the setting's name; its tooltip is the same key + ".tip". */
        public String labelKey() {
            return RangeSight.MOD_ID + ".setting." + key;
        }
    }

    public static final String PAGE_LOOK = "look";
    public static final String PAGE_HUD = "hud";
    public static final String PAGE_BEHAVIOR = "behavior";
    public static final String PAGE_COLORS = "colors";
    public static final String PAGE_EXTRAS = "extras";
    public static final String PAGE_SLICE = "slice";
    public static final String PAGE_SLIME = "slime";
    public static final String PAGE_PORTALS = "portals";

    /** "Auto" for an optional color (follow the range's own color). */
    public static final int AUTO = 0;

    public static final String[] STYLES = {"lines", "particles", "both"};
    public static final String[] PARTICLE_TYPES = {"dust", "end_rod", "flame", "happy_villager", "crit"};
    public static final String[] CORNERS = {"top_left", "top_right", "bottom_left", "bottom_right"};
    public static final String[] CUSTOM_SHAPES = {"sphere", "circle", "blocks", "cylinder", "cube"};
    public static final String[] CUSTOM_MIDDLES = {"block", "corner"};
    public static final String[] PRESETS = {"default", "colorblind", "high_contrast", "custom"};

    /** Every setting except the per-range on/off and colors (those live under "types"). */
    public static final List<Setting> SETTINGS = Collections.unmodifiableList(java.util.Arrays.asList(
            // Look
            new Setting(PAGE_LOOK, "look.style", "style", Kind.CHOICE, 0, 0, 0, STYLES),
            new Setting(PAGE_LOOK, "lineWidth", "lineWidth", Kind.FLOAT, 1, 10, 1),
            new Setting(PAGE_LOOK, "look.lineOpacity", "lineOpacity", Kind.INT, 10, 100, 10),
            new Setting(PAGE_LOOK, "look.playerRing", "playerRing", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_LOOK, "particles.type", "particleType", Kind.CHOICE, 0, 0, 0, PARTICLE_TYPES),
            new Setting(PAGE_LOOK, "particles.size", "particleSize", Kind.FLOAT, 0.25, 4, 0.25),
            new Setting(PAGE_LOOK, "particles.spacing", "particleSpacing", Kind.FLOAT, 0.5, 8, 0.5),
            new Setting(PAGE_LOOK, "particles.lifetime", "particleLifetime", Kind.INT, 5, 200, 5),
            new Setting(PAGE_LOOK, "particles.max", "particleMax", Kind.INT, 100, 5000, 100),
            // Colors that aren't a range's own color
            new Setting(PAGE_COLORS, "colors.preset", "colorPreset", Kind.CHOICE, 0, 0, 0, PRESETS),
            new Setting(PAGE_COLORS, "colors.sculkDarkness", "darknessColor", Kind.COLOR_AUTO, 0, 0, 0),
            new Setting(PAGE_COLORS, "colors.spawnerBox", "spawnBoxColor", Kind.COLOR_AUTO, 0, 0, 0),
            new Setting(PAGE_COLORS, "colors.messages", "messageColor", Kind.COLOR, 0, 0, 0),
            new Setting(PAGE_COLORS, "colors.messageOn", "messageOnColor", Kind.COLOR, 0, 0, 0),
            new Setting(PAGE_COLORS, "colors.messageOff", "messageOffColor", Kind.COLOR, 0, 0, 0),
            new Setting(PAGE_COLORS, "hud.textColor", "hudTextColor", Kind.COLOR, 0, 0, 0),
            new Setting(PAGE_COLORS, "hud.backgroundColor", "hudBackgroundColor", Kind.COLOR, 0, 0, 0),
            // HUD
            new Setting(PAGE_HUD, "hud.enabled", "hudEnabled", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_HUD, "hud.corner", "hudCorner", Kind.CHOICE, 0, 0, 0, CORNERS),
            new Setting(PAGE_HUD, "hud.offsetX", "hudOffsetX", Kind.INT, 0, 1000, 4),
            new Setting(PAGE_HUD, "hud.offsetY", "hudOffsetY", Kind.INT, 0, 1000, 4),
            new Setting(PAGE_HUD, "hud.scale", "hudScale", Kind.INT, 50, 300, 25),
            new Setting(PAGE_HUD, "hud.opacity", "hudOpacity", Kind.INT, 10, 100, 10),
            new Setting(PAGE_HUD, "hud.background", "hudBackground", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_HUD, "hud.showTitle", "hudTitle", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_HUD, "hud.showCounts", "hudCounts", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_HUD, "hud.showNearest", "hudNearest", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_HUD, "hud.showOff", "hudOffTypes", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_HUD, "hud.compact", "hudCompact", Kind.BOOL, 0, 0, 0),
            // Behavior
            new Setting(PAGE_BEHAVIOR, "scanChunks", "scanChunks", Kind.INT, 1, 16, 1),
            new Setting(PAGE_BEHAVIOR, "behavior.updateTicks", "updateTicks", Kind.INT, 5, 200, 5),
            new Setting(PAGE_BEHAVIOR, "behavior.maxOutlines", "maxOutlines", Kind.INT, 4, 256, 4),
            new Setting(PAGE_BEHAVIOR, "behavior.nearestPerType", "nearestPerType", Kind.INT, 0, 20, 1),
            new Setting(PAGE_BEHAVIOR, "behavior.perWorld", "perWorld", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_BEHAVIOR, "behavior.messages", "messages", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_BEHAVIOR, "behavior.firstJoinTip", "tip", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_BEHAVIOR, "sound.enabled", "sounds", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_BEHAVIOR, "sound.volume", "soundVolume", Kind.INT, 0, 100, 10),
            // Extras
            new Setting(PAGE_EXTRAS, "custom.radius", "customRadius", Kind.INT, 1, 256, 1),
            new Setting(PAGE_EXTRAS, "custom.shape", "customShape", Kind.CHOICE, 0, 0, 0, CUSTOM_SHAPES),
            new Setting(PAGE_EXTRAS, "custom.height", "customHeight", Kind.INT, 0, 384, 1),
            new Setting(PAGE_EXTRAS, "custom.middle", "customMiddle", Kind.CHOICE, 0, 0, 0, CUSTOM_MIDDLES),
            new Setting(PAGE_EXTRAS, "custom.follow", "customFollow", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_EXTRAS, "pick.distance", "pickDistance", Kind.INT, 8, 128, 8),
            new Setting(PAGE_EXTRAS, "pick.box", "pickBox", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_EXTRAS, "preview.enabled", "previewEnabled", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_EXTRAS, "preview.beacon", "previewBeacon", Kind.CHOICE, 0, 0, 0, PlacePreview.BEACON_SIZES),
            new Setting(PAGE_EXTRAS, "preview.distance", "previewDistance", Kind.INT, 8, 128, 8),
            new Setting(PAGE_EXTRAS, "preview.others", "previewOthers", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_EXTRAS, "preview.text", "previewText", Kind.BOOL, 0, 0, 0),
            // Slice
            new Setting(PAGE_SLICE, "slice.mode", "sliceMode", Kind.CHOICE, 0, 0, 0, Slice.MODES),
            new Setting(PAGE_SLICE, "slice.height", "sliceHeight", Kind.INT, -512, 512, 1),
            new Setting(PAGE_SLICE, "slice.from", "sliceFrom", Kind.INT, 8, 128, 8),
            new Setting(PAGE_SLICE, "slice.look", "sliceLook", Kind.CHOICE, 0, 0, 0, Slice.LOOKS),
            new Setting(PAGE_SLICE, "slice.layers", "sliceLayers", Kind.INT, 0, 3, 1),
            new Setting(PAGE_SLICE, "slice.gap", "sliceGap", Kind.INT, 1, 32, 1),
            new Setting(PAGE_SLICE, "slice.text", "sliceText", Kind.BOOL, 0, 0, 0),
            // Slime chunks
            new Setting(PAGE_SLIME, "slime.show", "slimeShow", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_SLIME, "slime.look", "slimeLook", Kind.CHOICE, 0, 0, 0, SlimeChunks.LOOKS),
            new Setting(PAGE_SLIME, "slime.height", "slimeHeight", Kind.CHOICE, 0, 0, 0, SlimeChunks.HEIGHTS),
            new Setting(PAGE_SLIME, "slime.radius", "slimeRadius", Kind.INT, 1, 16, 1),
            new Setting(PAGE_SLIME, "slime.best", "slimeBest", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_SLIME, "slime.farm", "slimeFarm", Kind.INT, 1, 8, 1),
            new Setting(PAGE_SLIME, "slime.search", "slimeSearch", Kind.INT, 8, 64, 8),
            new Setting(PAGE_SLIME, "slime.text", "slimeText", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_SLIME, "slime.color", "slimeColor", Kind.COLOR, 0, 0, 0),
            // Nether portals
            new Setting(PAGE_PORTALS, "portals.show", "portalsShow", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_PORTALS, "portals.count", "portalsCount", Kind.INT, 1, 10, 1),
            new Setting(PAGE_PORTALS, "portals.area", "portalsArea", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_PORTALS, "portals.links", "portalsLinks", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_PORTALS, "portals.text", "portalsText", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_PORTALS, "portals.coords", "portalsCoords", Kind.BOOL, 0, 0, 0),
            new Setting(PAGE_PORTALS, "portals.color", "portalsColor", Kind.COLOR, 0, 0, 0)));

    // ---- Look (defaults = how Range Sight looked before these settings existed)
    public String style = "lines";
    /** Line width in pixels. */
    public float lineWidth = 2.0f;
    public int lineOpacity = 100;
    /** The extra ring at the player's height around spheres and columns. */
    public boolean playerRing = true;
    public String particleType = "dust";
    public float particleSize = 1.0f;
    public float particleSpacing = 1.5f;
    /** How long each particle stays, in ticks (a new set is drawn when they fade). */
    public int particleLifetime = 20;
    /** Most particles per set (protects slow computers). */
    public int particleMax = 1500;
    // ---- Colors
    public String colorPreset = "default";
    public int darknessColor = AUTO;
    public int spawnBoxColor = AUTO;
    /** The "Beacon range: ON" message above the hotbar: name, ON and OFF colors. */
    public int messageColor = 0xFF55FFFF;
    public int messageOnColor = 0xFF55FF55;
    public int messageOffColor = 0xFFFF5555;
    public int hudTextColor = 0xFFFFFFFF;
    public int hudBackgroundColor = 0xFF000000;
    // ---- HUD (off by default: Range Sight had no HUD before)
    public boolean hudEnabled = false;
    public String hudCorner = "top_left";
    public int hudOffsetX = 4;
    public int hudOffsetY = 4;
    public int hudScale = 100;
    public int hudOpacity = 100;
    public boolean hudBackground = true;
    public boolean hudTitle = true;
    public boolean hudCounts = true;
    public boolean hudNearest = true;
    public boolean hudOffTypes = false;
    public boolean hudCompact = false;
    // ---- Behavior
    /** How far to look for range blocks, in chunks. */
    public int scanChunks = 6;
    /** How often to look for range blocks again, in ticks. */
    public int updateTicks = 20;
    /** Most outlines drawn at once (the nearest ones). */
    public int maxOutlines = 48;
    /** Only the nearest this many of each range are drawn, e.g. 1 = the closest beacon, the closest spawner... 0 = all (1.3.0). */
    public int nearestPerType = 0;
    /** Every world and server remembers which ranges were on there (1.4.0). Off = one choice for all of them, like before. */
    public boolean perWorld = true;
    /** Message above the hotbar when a range is switched. */
    public boolean messages = true;
    /** The one-time "how to use" chat tip. */
    public boolean tip = true;
    public boolean sounds = false;
    public int soundVolume = 100;
    // ---- Extras
    /** The player's own range (1.7.0): blocks from the spot to the edge, and what it looks like. */
    public int customRadius = 16;
    public String customShape = "sphere";
    /** Cylinders and boxes: blocks up from the ground; 0 = as far up and down as to the sides. */
    public int customHeight = 0;
    /** The middle is a block (odd widths) or the corner between four blocks (even widths). */
    public String customMiddle = "block";
    /** The range moves along with the player instead of staying on its spot. */
    public boolean customFollow = false;
    /** How far away a block can be to pick it by looking at it, in blocks (1.9.0). */
    public int pickDistance = 64;
    /** Draws a box around the blocks that are shown alone, so you can see which ones they are. */
    public boolean pickBox = true;
    /** Shows the range of a block in the player's hand where they would place it (1.10.0). */
    public boolean previewEnabled = true;
    /** Pyramid levels of a beacon that isn't placed yet: "auto", or 1 to 4. */
    public String previewBeacon = "auto";
    /** How far away that spot can be, in blocks. */
    public int previewDistance = 32;
    /** Also shows the ranges of this kind that are there already, even if they are off. */
    public boolean previewOthers = true;
    /** A line above the hotbar with its size and what it overlaps. */
    public boolean previewText = true;
    // ---- Slice (1.11.0): big round ranges cut at one height
    /** off, follow (the player's height) or fixed. */
    public String sliceMode = "off";
    public int sliceHeight = 64;
    /** Round ranges this big and bigger are cut. */
    public int sliceFrom = 16;
    public String sliceLook = "edge";
    /** More cuts above and below, this many on each side, {@link #sliceGap} blocks apart. */
    public int sliceLayers = 0;
    public int sliceGap = 8;
    /** The HUD's line with the size at this height. */
    public boolean sliceText = true;
    // ---- Slime chunks (1.12.0)
    public boolean slimeShow = false;
    /** outline, grid, or box (from the bottom of the world up to Y 40). */
    public String slimeLook = "outline";
    /** Drawn at the player's height, or at Y 40 where slimes start to spawn. */
    public String slimeHeight = "follow";
    /** Slime chunks this many chunks around the player are drawn. */
    public int slimeRadius = 6;
    /** Marks the square of {@link #slimeFarm} x slimeFarm chunks with the most slime chunks, at most {@link #slimeSearch} chunks away. */
    public boolean slimeBest = false;
    public int slimeFarm = 3;
    public int slimeSearch = 24;
    /** The HUD's lines: in a slime chunk or not, the way to the nearest one and to the best place. */
    public boolean slimeText = true;
    public int slimeColor = 0xFF5CFF5C;
    // ---- Nether portals (1.13.0)
    public boolean portalsShow = false;
    /** The nearest portals that are drawn, of each dimension. */
    public int portalsCount = 3;
    /** The square around a portal's matching spot where the game looks for the other one. */
    public boolean portalsArea = true;
    /** A line from a portal to the matching spot of the one it leads to. */
    public boolean portalsLinks = true;
    /** The HUD's lines: where a portal leads, and the way to the matching spot. */
    public boolean portalsText = true;
    /** The player's own place in the other dimension's coordinates, on the HUD. */
    public boolean portalsCoords = true;
    public int portalsColor = 0xFFB45CFF;

    /** Automatic test only (CI): config/rangesight-selftest.txt exists (or old "selfTest": true). Never saved. */
    public boolean selfTest;
    /** The one-time "how to use" chat message has been shown. */
    public boolean hintShown;
    /** Set when the file had a mistake and was kept as a .broken copy (shown once in chat). */
    public String brokenFileNote;
    /** Settings that had a bad value on the last load (shown once in chat, then cleared). */
    public final List<String> badValues = new ArrayList<>();

    private final Path file;
    private final Set<RangeType> enabled = EnumSet.noneOf(RangeType.class);
    private final Map<RangeType, Integer> colors = new EnumMap<>(RangeType.class);
    private static Map<String, String> defaults;
    /** Most worlds and servers remembered; the ones not visited for the longest time are dropped first. */
    static final int MAX_WORLDS = 200;
    /** The seeds the player typed for servers (1.12.0), as they typed them. */
    private final Map<String, String> seeds = new LinkedHashMap<>();
    private final SlimeChunks slimes = new SlimeChunks();
    /** The nether portals seen in every world (1.13.0). */
    private final Portals portals = new Portals();
    /** Which ranges were on in each world, last visited at the end. */
    private final Map<String, Set<RangeType>> worlds = new LinkedHashMap<>();
    /** The spots of the mob spawning range (1.6.0) and the player's own range (1.7.0) in each world, while they are on there. */
    private final Map<RangeType, Map<String, MobSpot>> spots = new EnumMap<>(RangeType.class);
    /** The ranges drawn around a spot, and where their spots are in the file. */
    private static final Map<RangeType, String> SPOT_KEYS = new EnumMap<>(RangeType.class);

    static {
        SPOT_KEYS.put(RangeType.MOB_SPAWN, "spots");
        SPOT_KEYS.put(RangeType.CUSTOM, "customSpots");
    }

    /** The blocks picked by looking at them in each world (1.9.0). */
    private final Map<String, BlockPicks> picks = new LinkedHashMap<>();
    /** Only while a block is being picked: look for every kind, also the ones that are switched off. */
    boolean findEverything;
    /** The block the player is about to place, and planned ones (1.10.0). Not saved. */
    private final PlacePreview preview = new PlacePreview();
    private final Slice slice = new Slice();

    /** The world the player is in right now, or null. */
    private String world;

    /** How many sets of ranges can be saved (1.8.0). */
    public static final int SETS = 4;
    /** The saved sets; null = nothing saved there. */
    private final List<Set<RangeType>> sets = new ArrayList<>(java.util.Collections.nCopies(SETS, (Set<RangeType>) null));
    /** What was on before the last button that changed everything at once (all, only this, a set), or null. */
    private Set<RangeType> before;
    private int lastSet = -1;

    public RangeConfig(Path configDir) {
        this.file = configDir.resolve(RangeSight.MOD_ID + ".json");
        for (RangeType type : RangeType.values()) {
            colors.put(type, type.defaultColor);
        }
        for (RangeType type : SPOT_KEYS.keySet()) {
            spots.put(type, new LinkedHashMap<>());
        }
        if (defaults == null) {
            Map<String, String> d = new LinkedHashMap<>();
            for (Setting s : SETTINGS) {
                d.put(s.key, get(s));
            }
            defaults = d;
        }
    }

    /** The folder the config file is in. */
    public Path dir() {
        return file.getParent();
    }

    // ------------------------------------------------------------------ ranges on/off and colors

    /**
     * The player joined a world or server: switches on the ranges they had on there last time. A place they haven't
     * been to since 1.4.0 starts with the ranges that are on now.
     */
    public void enterWorld(String key) {
        world = key;
        if (perWorld) {
            Set<RangeType> saved = worlds.get(key);
            if (saved != null) {
                enabled.clear();
                enabled.addAll(saved);
            }
        }
        save();
    }

    public void leaveWorld() {
        preview.clear();
        slimes.clear();
        portals.clear();
        world = null;
    }

    /** The world given to {@link #enterWorld}, or null. */
    public String world() {
        return world;
    }

    private void rememberWorld() {
        if (!perWorld || world == null) {
            return;
        }
        worlds.remove(world); // to the end
        Set<RangeType> on = EnumSet.noneOf(RangeType.class);
        on.addAll(enabled);
        worlds.put(world, on);
        while (worlds.size() > MAX_WORLDS) {
            worlds.remove(worlds.keySet().iterator().next());
        }
    }

    public boolean isEnabled(RangeType type) {
        return enabled.contains(type);
    }

    public boolean anyEnabled() {
        return !enabled.isEmpty();
    }

    /** The blocks picked in this world. */
    public BlockPicks picks() {
        return world == null ? new BlockPicks() : picks.computeIfAbsent(world, w -> new BlockPicks());
    }

    Slice slice() {
        return slice;
    }

    SlimeChunks slimes() {
        return slimes;
    }

    Portals portals() {
        return portals;
    }

    /** The seed typed for this world or server, or "". */
    String seed() {
        return world == null || !seeds.containsKey(world) ? "" : seeds.get(world);
    }

    /** Remembers the seed of this server; nothing forgets it. False if there is no server or it's too long. */
    boolean setSeed(String text) {
        String t = text == null ? "" : text.trim();
        if (world == null || slimes.knowsSeed() || t.length() > SlimeChunks.MAX_SEED) {
            return false;
        }
        seeds.remove(world); // to the end
        if (!t.isEmpty()) {
            seeds.put(world, t);
        }
        while (seeds.size() > MAX_WORLDS) {
            seeds.remove(seeds.keySet().iterator().next());
        }
        save();
        return true;
    }

    PlacePreview preview() {
        return preview;
    }

    /** Shown, or only for now because the player is about to place one of these. */
    boolean shows(RangeType type) {
        return isEnabled(type) || previewOthers && preview.wants(type);
    }

    /** Has to be looked for: switched on, or one of its blocks is picked. */
    boolean finds(RangeType type) {
        return shows(type) || findEverything && BlockPicks.isBlock(type) || picks().needs(type);
    }

    /** Anything to look for at all. */
    boolean findsAny() {
        return anyEnabled() || findEverything || picks().count(false) > 0 || previewOthers && !preview.isEmpty();
    }

    /** A pick with nothing there takes everything away, also the planned blocks. */
    BlockPicks.Result picked(BlockPicks.Result r) {
        boolean planned = (r.nothing() || r.cleared) && preview.clearPlans();
        save();
        return planned ? new BlockPicks.Result(null, 0, r.hide, true, true) : r;
    }

    /** Every block's range again, also the hidden ones. */
    public void clearPicks() {
        picks().clear();
        preview.clearPlans();
        save();
    }

    public void setEnabled(RangeType type, boolean on) {
        picks().clearOnly(); // the player wants to see a range again, not just the picked blocks
        if (spots.containsKey(type) && on != isEnabled(type)) {
            spots.get(type).remove(world); // switched off: forget the spot; switched on: the next look picks a new one
        }
        if (on) {
            enabled.add(type);
        } else {
            enabled.remove(type);
        }
        save();
    }

    /** The ranges saved in a set (0 to 3), or null if there is nothing in it. */
    public Set<RangeType> savedSet(int i) {
        return sets.get(i);
    }

    /** Saves the ranges that are on now in a set. With nothing on, the set is emptied. */
    public void saveSet(int i) {
        sets.set(i, enabled.isEmpty() ? null : copy(enabled));
        lastSet = enabled.isEmpty() ? lastSet : i;
        save();
    }

    /** Switches to a saved set: its ranges on, every other one off. False if nothing is saved there. */
    public boolean useSet(int i) {
        if (sets.get(i) == null) {
            return false;
        }
        lastSet = i;
        change(sets.get(i));
        return true;
    }

    /** Switches to the next saved set and returns its number (0 to 3), or -1 if none is saved. */
    public int nextSet() {
        for (int step = 1; step <= SETS; step++) {
            int i = Math.floorMod(lastSet + step, SETS);
            if (useSet(i)) {
                return i;
            }
        }
        return -1;
    }

    /** Only this range on, every other one off. */
    public void only(RangeType type) {
        change(EnumSet.of(type));
    }

    /** True if there is something to go back to. */
    public boolean canGoBack() {
        return before != null;
    }

    /** Back to the ranges that were on before all, only this or a set. Again: forward. */
    public void goBack() {
        if (before != null) {
            change(before);
        }
    }

    private void change(Set<RangeType> to) {
        picks().clearOnly();
        Set<RangeType> target = copy(to);
        if (target.equals(enabled)) {
            return;
        }
        before = copy(enabled);
        for (RangeType type : spots.keySet()) {
            if (target.contains(type) != isEnabled(type)) {
                spots.get(type).remove(world);
            }
        }
        enabled.clear();
        enabled.addAll(target);
        save();
    }

    private static Set<RangeType> copy(Set<RangeType> of) {
        Set<RangeType> out = EnumSet.noneOf(RangeType.class);
        out.addAll(of);
        return out;
    }

    public void setAll(boolean on) {
        picks().clearOnly();
        if (enabled.size() != (on ? RangeType.values().length : 0)) {
            before = copy(enabled);
        }
        for (RangeType type : spots.keySet()) {
            if (on != isEnabled(type)) {
                spots.get(type).remove(world);
            }
        }
        enabled.clear();
        if (on) {
            enabled.addAll(EnumSet.allOf(RangeType.class));
        }
        save();
    }

    /** The spot of the mob spawning range in this world, or null if none was picked. */
    public MobSpot spot() {
        return spot(RangeType.MOB_SPAWN);
    }

    /** The spot this range is drawn around in this world, or null. */
    public MobSpot spot(RangeType type) {
        return spots.get(type).get(world);
    }

    /** Picks the spot this range is drawn around in this world (kept until the range is switched off). */
    public void setSpot(RangeType type, MobSpot spot) {
        if (world == null) {
            return;
        }
        Map<String, MobSpot> all = spots.get(type);
        all.remove(world); // to the end
        all.put(world, spot);
        while (all.size() > MAX_WORLDS) {
            all.remove(all.keySet().iterator().next());
        }
        save();
    }

    public int color(RangeType type) {
        return colors.get(type);
    }

    /** Sets a range's color from text like {@code #FF8800}. Returns false (and changes nothing) for a bad value. */
    public boolean setColor(RangeType type, String hex) {
        Integer c = parseColorOrNull(hex);
        if (c == null) {
            return false;
        }
        colors.put(type, c);
        colorPreset = matchingPreset();
        save();
        return true;
    }

    /** The color used for a shrieker's 40-block Darkness ring. */
    public int darknessColor() {
        return darknessColor != AUTO ? darknessColor : darker(color(RangeType.SCULK));
    }

    /** The color used for a spawner's spawn box. */
    public int spawnBoxColor() {
        return spawnBoxColor != AUTO ? spawnBoxColor : color(RangeType.SPAWNER);
    }

    static int darker(int argb) {
        int r = (argb >> 16 & 0xFF) * 3 / 5;
        int g = (argb >> 8 & 0xFF) * 3 / 5;
        int b = (argb & 0xFF) * 3 / 5;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Colors the settings screen steps through: every type's default, then a few extra easy-to-see ones. */
    static final int[] PALETTE = {
            0xFF55FFFF, 0xFF3C8CFF, 0xFFFF5050, 0xFFFF9933, 0xFF1ED9C8, 0xFFFFE14D, 0xFFB06CFF, 0xFF7CE03C, 0xFFFF7AC8, 0xFFC8FF00,
            0xFFFFFFFF, 0xFFFF55FF, 0xFF55FF55, 0xFF8888FF, 0xFFAA0000};

    /** Steps the type's color to the next one in {@link #PALETTE} (a custom color goes back to the first). */
    public void nextColor(RangeType type) {
        colors.put(type, nextInPalette(colors.get(type)));
        colorPreset = matchingPreset();
        save();
    }

    static int nextInPalette(int now) {
        now |= 0xFF000000;
        int next = PALETTE[0];
        for (int i = 0; i < PALETTE.length; i++) {
            if (PALETTE[i] == now) {
                next = PALETTE[(i + 1) % PALETTE.length];
            }
        }
        return next;
    }

    // ------------------------------------------------------------------ color presets

    /** Range colors of a preset, in {@link RangeType} order, or null for "custom". */
    public static int[] presetColors(String preset) {
        switch (preset) {
            case "default": {
                int[] out = new int[RangeType.values().length];
                for (RangeType t : RangeType.values()) {
                    out[t.ordinal()] = t.defaultColor;
                }
                return out;
            }
            case "colorblind":
                // Okabe-Ito palette: told apart with every common kind of color blindness.
                return new int[]{0xFF56B4E9, 0xFF0072B2, 0xFFD55E00, 0xFFE69F00, 0xFF009E73, 0xFFF0E442, 0xFFCC79A7, 0xFFDDDDDD, 0xFF999999, 0xFFFFFFFF};
            case "high_contrast":
                return new int[]{0xFF00FFFF, 0xFFFFFFFF, 0xFFFF0000, 0xFFFF8000, 0xFF00FF00, 0xFFFFFF00, 0xFFFF00FF, 0xFF4060FF, 0xFFFF9EC8, 0xFFB0FFB0};
            default:
                return null;
        }
    }

    /** Switches every range to a preset's colors ("custom" keeps the current ones). */
    public void applyPreset(String preset) {
        int[] c = presetColors(preset);
        if (c != null) {
            for (RangeType t : RangeType.values()) {
                colors.put(t, c[t.ordinal()]);
            }
        }
        colorPreset = indexOf(PRESETS, preset) >= 0 ? preset : "custom";
        save();
    }

    private String matchingPreset() {
        for (String p : PRESETS) {
            int[] c = presetColors(p);
            if (c == null) {
                continue;
            }
            boolean same = true;
            for (RangeType t : RangeType.values()) {
                same &= colors.get(t) == c[t.ordinal()];
            }
            if (same) {
                return p;
            }
        }
        return "custom";
    }

    // ------------------------------------------------------------------ generic settings

    public static Setting setting(String key) {
        for (Setting s : SETTINGS) {
            if (s.key.equals(key)) {
                return s;
            }
        }
        throw new IllegalArgumentException("no setting " + key);
    }

    /** The default value of a setting, as text. */
    public static String defaultValue(Setting s) {
        return defaults.get(s.key);
    }

    /** The current value of a setting, as text (colors as #RRGGBB or "auto"). */
    public String get(Setting s) {
        try {
            Field f = RangeConfig.class.getField(s.field);
            Object v = f.get(this);
            switch (s.kind) {
                case COLOR:
                    return hex((Integer) v);
                case COLOR_AUTO:
                    return (Integer) v == AUTO ? "auto" : hex((Integer) v);
                case FLOAT:
                    return trim((Float) v);
                default:
                    return String.valueOf(v);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Sets a setting from text. A bad or out-of-range value changes nothing and returns false (callers warn and keep
     * the default). Doesn't save; {@link #save()} does.
     */
    public boolean set(Setting s, String text) {
        if (text == null) {
            return false;
        }
        String t = text.trim();
        Object value;
        try {
            switch (s.kind) {
                case BOOL:
                    if (!t.equalsIgnoreCase("true") && !t.equalsIgnoreCase("false")) {
                        return false;
                    }
                    value = Boolean.parseBoolean(t);
                    break;
                case INT: {
                    double d = Double.parseDouble(t);
                    if (d != Math.rint(d) || d < s.min || d > s.max) {
                        return false;
                    }
                    value = (int) d;
                    break;
                }
                case FLOAT: {
                    float f = Float.parseFloat(t);
                    if (Float.isNaN(f) || f < s.min || f > s.max) {
                        return false;
                    }
                    value = f;
                    break;
                }
                case CHOICE: {
                    int i = indexOf(s.choices, t.toLowerCase(Locale.ROOT));
                    if (i < 0) {
                        return false;
                    }
                    value = s.choices[i];
                    break;
                }
                case COLOR_AUTO:
                    if (t.equalsIgnoreCase("auto")) {
                        value = AUTO;
                        break;
                    }
                    // fall through
                case COLOR: {
                    Integer c = parseColorOrNull(t);
                    if (c == null) {
                        return false;
                    }
                    value = c;
                    break;
                }
                default:
                    return false;
            }
            RangeConfig.class.getField(s.field).set(this, value);
            if (s.key.equals("colors.preset")) {
                int[] c = presetColors((String) value);
                if (c != null) {
                    for (RangeType type : RangeType.values()) {
                        colors.put(type, c[type.ordinal()]);
                    }
                }
            }
            return true;
        } catch (NumberFormatException | ReflectiveOperationException e) {
            return false;
        }
    }

    /** One step up (+1) or down (-1): numbers by their step, choices and colors to the next one, on/off flips. */
    public void step(Setting s, int direction) {
        String now = get(s);
        switch (s.kind) {
            case BOOL:
                set(s, String.valueOf(!Boolean.parseBoolean(now)));
                break;
            case CHOICE: {
                int i = indexOf(s.choices, now);
                set(s, s.choices[Math.floorMod(i + direction, s.choices.length)]);
                break;
            }
            case COLOR:
            case COLOR_AUTO: {
                // "auto" (optional colors only), then every palette color, then back
                List<String> options = new ArrayList<>();
                if (s.kind == Kind.COLOR_AUTO) {
                    options.add("auto");
                }
                for (int c : PALETTE) {
                    options.add(hex(c));
                }
                int i = options.indexOf(now);
                int next = i < 0 ? (direction > 0 ? 0 : -1) : i + direction;
                set(s, options.get(Math.floorMod(next, options.size())));
                break;
            }
            default: {
                double v = Double.parseDouble(now) + direction * s.step;
                // wrap around at the ends, so one button can reach every value
                if (v > s.max + 1e-9) {
                    v = s.min;
                } else if (v < s.min - 1e-9) {
                    v = s.max;
                }
                v = Math.round(v / s.step) * s.step;
                v = Math.max(s.min, Math.min(s.max, v));
                set(s, s.kind == Kind.INT ? String.valueOf((int) Math.round(v)) : trim((float) v));
            }
        }
        save();
    }

    /** Resets every setting and color to its default. Which ranges are switched on stays as it is. */
    public void resetToDefaults() {
        for (Setting s : SETTINGS) {
            set(s, defaults.get(s.key));
        }
        for (RangeType type : RangeType.values()) {
            colors.put(type, type.defaultColor);
        }
        save();
    }

    /** True if every setting and color has its default value. */
    public boolean isAllDefault() {
        for (Setting s : SETTINGS) {
            if (!get(s).equals(defaults.get(s.key))) {
                return false;
            }
        }
        for (RangeType type : RangeType.values()) {
            if (colors.get(type) != type.defaultColor) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ old stepper helpers (kept for 1.1.0 callers)

    /** Line width 1 to 5, then back to 1. */
    public void nextLineWidth() {
        int w = Math.round(lineWidth);
        lineWidth = w >= 5 ? 1f : w + 1f;
        save();
    }

    /** Search distance in chunks: 2, 4, 6, 8, 12, 16, then back to 2. */
    public void nextScanChunks() {
        int[] steps = {2, 4, 6, 8, 12, 16};
        int next = steps[0];
        for (int step : steps) {
            if (step > scanChunks) {
                next = step;
                break;
            }
        }
        scanChunks = next;
        save();
    }

    // ------------------------------------------------------------------ file

    @SuppressWarnings("deprecation") // new JsonParser().parse(...) also works with the old Gson in 1.16.5
    public void load() {
        selfTest = Files.exists(file.resolveSibling(RangeSight.MOD_ID + "-selftest.txt"));
        badValues.clear();
        if (Files.exists(file)) {
            JsonObject root;
            try {
                root = new JsonParser().parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                // Never throw the player's file away: keep it next to the new one so they can fix it.
                keepBrokenFile(e);
                save();
                return;
            }
            if (root.has("selfTest") && isTrue(root.get("selfTest"))) {
                selfTest = true;
            }
            if (root.has("hintShown")) {
                hintShown = isTrue(root.get("hintShown"));
            }
            for (Setting s : SETTINGS) {
                JsonElement e = find(root, s.key);
                if (e == null) {
                    continue;
                }
                String text = e.isJsonPrimitive() ? e.getAsString() : e.toString();
                if (!set(s, text)) {
                    bad(s.key, text, defaults.get(s.key));
                }
            }
            JsonElement typesElement = root.get("types");
            JsonObject types = typesElement != null && typesElement.isJsonObject() ? typesElement.getAsJsonObject() : new JsonObject();
            for (RangeType type : RangeType.values()) {
                JsonElement te = types.get(type.id);
                if (te == null || !te.isJsonObject()) {
                    continue;
                }
                JsonObject t = te.getAsJsonObject();
                if (t.has("enabled")) {
                    JsonElement en = t.get("enabled");
                    if (en.isJsonPrimitive() && (en.getAsString().equalsIgnoreCase("true") || en.getAsString().equalsIgnoreCase("false"))) {
                        if (en.getAsString().equalsIgnoreCase("true")) {
                            enabled.add(type);
                        }
                    } else {
                        bad("types." + type.id + ".enabled", en.toString(), "false");
                    }
                }
                if (t.has("color")) {
                    JsonElement c = t.get("color");
                    Integer parsed = c.isJsonPrimitive() ? parseColorOrNull(c.getAsString()) : null;
                    if (parsed != null) {
                        colors.put(type, parsed);
                    } else {
                        bad("types." + type.id + ".color", c.toString(), hex(type.defaultColor));
                    }
                }
            }
            // A range this file doesn't know yet (from before an update) gets its color from the chosen preset.
            int[] preset = presetColors(colorPreset);
            for (RangeType type : RangeType.values()) {
                if (preset != null && find(root, "colors.preset") != null && types.get(type.id) == null) {
                    colors.put(type, preset[type.ordinal()]);
                }
            }
            JsonElement places = root.get("worlds");
            if (places != null && places.isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : places.getAsJsonObject().entrySet()) {
                    if (!e.getValue().isJsonArray()) {
                        bad("worlds." + e.getKey(), e.getValue().toString(), "the ranges that are on now");
                        continue;
                    }
                    Set<RangeType> on = EnumSet.noneOf(RangeType.class);
                    for (JsonElement id : e.getValue().getAsJsonArray()) {
                        RangeType type = id.isJsonPrimitive() ? RangeType.byId(id.getAsString()) : null;
                        if (type != null) { // a range from a newer version is skipped
                            on.add(type);
                        }
                    }
                    worlds.put(e.getKey(), on);
                }
            }
            JsonElement saved = root.get("sets");
            if (saved != null && saved.isJsonArray()) {
                for (int i = 0; i < Math.min(SETS, saved.getAsJsonArray().size()); i++) {
                    JsonElement e = saved.getAsJsonArray().get(i);
                    if (!e.isJsonArray()) {
                        bad("sets", e.toString(), "an empty set");
                        continue;
                    }
                    Set<RangeType> in = EnumSet.noneOf(RangeType.class);
                    for (JsonElement id : e.getAsJsonArray()) {
                        RangeType type = id.isJsonPrimitive() ? RangeType.byId(id.getAsString()) : null;
                        if (type != null) {
                            in.add(type);
                        }
                    }
                    sets.set(i, in.isEmpty() ? null : in);
                }
            } else if (saved != null) {
                bad("sets", saved.toString(), "empty sets");
            }
            for (Map.Entry<RangeType, String> key : SPOT_KEYS.entrySet()) {
                JsonElement picked = root.get(key.getValue());
                if (picked == null || !picked.isJsonObject()) {
                    continue;
                }
                for (Map.Entry<String, JsonElement> e : picked.getAsJsonObject().entrySet()) {
                    MobSpot spot = e.getValue().isJsonPrimitive() ? MobSpot.parse(e.getValue().getAsString()) : null;
                    if (spot == null) {
                        bad(key.getValue() + "." + e.getKey(), e.getValue().toString(), "where you stand");
                    } else {
                        spots.get(key.getKey()).put(e.getKey(), spot);
                    }
                }
            }
            JsonElement typed = root.get("seeds");
            if (typed != null && typed.isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : typed.getAsJsonObject().entrySet()) {
                    String seed = e.getValue().isJsonPrimitive() ? e.getValue().getAsString().trim() : "";
                    if (seed.isEmpty() || seed.length() > SlimeChunks.MAX_SEED) {
                        bad("seeds." + e.getKey(), e.getValue().toString(), "no seed");
                    } else {
                        seeds.put(e.getKey(), seed);
                    }
                }
            } else if (typed != null) {
                bad("seeds", typed.toString(), "no seeds");
            }
            JsonElement seen = root.get("seenPortals");
            if (seen != null && seen.isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : seen.getAsJsonObject().entrySet()) {
                    if (!e.getValue().isJsonArray()) {
                        bad("seenPortals." + e.getKey(), e.getValue().toString(), "no portals");
                        continue;
                    }
                    for (JsonElement portal : e.getValue().getAsJsonArray()) {
                        if (!portal.isJsonPrimitive() || !portals.load(e.getKey(), portal.getAsString())) {
                            bad("seenPortals." + e.getKey(), portal.toString(), "not a portal");
                        }
                    }
                }
            } else if (seen != null) {
                bad("seenPortals", seen.toString(), "no portals");
            }
            JsonElement blocks = root.get("picked");
            if (blocks != null && blocks.isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : blocks.getAsJsonObject().entrySet()) {
                    BlockPicks in = new BlockPicks();
                    if (!e.getValue().isJsonArray()) {
                        bad("picked." + e.getKey(), e.getValue().toString(), "no picked blocks");
                        continue;
                    }
                    for (JsonElement pick : e.getValue().getAsJsonArray()) {
                        if (!pick.isJsonPrimitive() || !in.load(pick.getAsString())) {
                            bad("picked." + e.getKey(), pick.toString(), "not picked");
                        }
                    }
                    picks.put(e.getKey(), in);
                }
            }
            // A file from before presets: name the preset its colors match (or "custom").
            if (find(root, "colors.preset") == null) {
                colorPreset = matchingPreset();
            }
        }
        save();
    }

    private void bad(String key, String value, String def) {
        badValues.add(key);
        RangeSight.LOG.warn("Range Sight: config/{} has a bad value for \"{}\": {}. Using the default ({}) for that setting.",
                file.getFileName(), key, value, def);
    }

    private static boolean isTrue(JsonElement e) {
        return e.isJsonPrimitive() && e.getAsString().equalsIgnoreCase("true");
    }

    private static JsonElement find(JsonObject root, String key) {
        String[] parts = key.split("\\.");
        JsonElement at = root;
        for (String part : parts) {
            if (at == null || !at.isJsonObject()) {
                return null;
            }
            at = at.getAsJsonObject().get(part);
        }
        return at;
    }

    private void keepBrokenFile(Exception problem) {
        enabled.clear();
        for (RangeType type : RangeType.values()) {
            colors.put(type, type.defaultColor);
        }
        Path backup = file.resolveSibling(file.getFileName() + ".broken-"
                + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new java.util.Date()));
        try {
            Files.move(file, backup);
            brokenFileNote = backup.getFileName().toString();
            RangeSight.LOG.warn("Range Sight: config/{} has a mistake ({}). Using the default settings; your file was kept as config/{}",
                    file.getFileName(), problem.getMessage(), backup.getFileName());
        } catch (IOException e) {
            RangeSight.LOG.warn("Range Sight: config/{} has a mistake ({}) and could not be set aside ({}); using defaults",
                    file.getFileName(), problem.getMessage(), e.toString());
        }
    }

    public void save() {
        rememberWorld();
        JsonObject root = new JsonObject();
        root.addProperty("hintShown", hintShown);
        for (Setting s : SETTINGS) {
            String v = get(s);
            JsonPrimitive p;
            switch (s.kind) {
                case BOOL:
                    p = new JsonPrimitive(Boolean.parseBoolean(v));
                    break;
                case INT:
                    p = new JsonPrimitive(Integer.parseInt(v));
                    break;
                case FLOAT:
                    p = new JsonPrimitive(Float.parseFloat(v));
                    break;
                default:
                    p = new JsonPrimitive(v);
            }
            put(root, s.key, p);
        }
        JsonObject types = new JsonObject();
        for (RangeType type : RangeType.values()) {
            JsonObject t = new JsonObject();
            t.addProperty("enabled", enabled.contains(type));
            t.addProperty("color", hex(colors.get(type)));
            types.add(type.id, t);
        }
        root.add("types", types);
        JsonObject places = new JsonObject();
        for (Map.Entry<String, Set<RangeType>> e : worlds.entrySet()) {
            com.google.gson.JsonArray on = new com.google.gson.JsonArray();
            for (RangeType type : e.getValue()) {
                on.add(new JsonPrimitive(type.id));
            }
            places.add(e.getKey(), on);
        }
        root.add("worlds", places);
        com.google.gson.JsonArray saved = new com.google.gson.JsonArray();
        for (Set<RangeType> set : sets) {
            com.google.gson.JsonArray in = new com.google.gson.JsonArray();
            if (set != null) {
                for (RangeType type : set) {
                    in.add(new JsonPrimitive(type.id));
                }
            }
            saved.add(in);
        }
        root.add("sets", saved);
        JsonObject blocks = new JsonObject();
        for (Map.Entry<String, BlockPicks> e : picks.entrySet()) {
            com.google.gson.JsonArray in = new com.google.gson.JsonArray();
            for (String pick : e.getValue().save()) {
                in.add(new JsonPrimitive(pick));
            }
            if (!e.getValue().isEmpty()) {
                blocks.add(e.getKey(), in);
            }
        }
        root.add("picked", blocks);
        JsonObject typed = new JsonObject();
        for (Map.Entry<String, String> e : seeds.entrySet()) {
            typed.addProperty(e.getKey(), e.getValue());
        }
        root.add("seeds", typed);
        JsonObject seen = new JsonObject();
        for (Map.Entry<String, List<String>> e : portals.save().entrySet()) {
            com.google.gson.JsonArray in = new com.google.gson.JsonArray();
            for (String portal : e.getValue()) {
                in.add(new JsonPrimitive(portal));
            }
            seen.add(e.getKey(), in);
        }
        root.add("seenPortals", seen);
        for (Map.Entry<RangeType, String> key : SPOT_KEYS.entrySet()) {
            JsonObject picked = new JsonObject();
            for (Map.Entry<String, MobSpot> e : spots.get(key.getKey()).entrySet()) {
                picked.addProperty(e.getKey(), e.getValue().toString());
            }
            root.add(key.getValue(), picked);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            RangeSight.LOG.warn("Could not save {}: {}", file, e.toString());
        }
    }

    private static void put(JsonObject root, String key, JsonElement value) {
        String[] parts = key.split("\\.");
        JsonObject at = root;
        for (int i = 0; i < parts.length - 1; i++) {
            JsonElement next = at.get(parts[i]);
            if (next == null || !next.isJsonObject()) {
                next = new JsonObject();
                at.add(parts[i], next);
            }
            at = next.getAsJsonObject();
        }
        at.add(parts[parts.length - 1], value);
    }

    // ------------------------------------------------------------------ helpers

    public static String hex(int argb) {
        return String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
    }

    static int parseColor(String text, int fallback) {
        Integer c = parseColorOrNull(text);
        return c == null ? fallback : c;
    }

    /** {@code #RRGGBB} or {@code RRGGBB} (also 3-digit {@code #RGB}); null if it isn't a color. */
    public static Integer parseColorOrNull(String text) {
        if (text == null) {
            return null;
        }
        String hex = text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() == 3) {
            hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2);
        }
        if (hex.length() != 6) {
            return null;
        }
        for (int i = 0; i < 6; i++) {
            if (Character.digit(hex.charAt(i), 16) < 0) {
                return null;
            }
        }
        return 0xFF000000 | Integer.parseInt(hex, 16);
    }

    static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return -1;
    }

    private static String trim(float f) {
        String s = String.valueOf(f);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
