package com.cosmiclogic.rangesight.paper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One player's own Range Sight settings (1.2.0): colors, how outlines are drawn, the action-bar summary and sounds.
 * Plain Java (no server calls) so it can be unit-tested. Every value goes through {@link #set}, which checks it against
 * the setting's own limits and the server owner's {@link Limits}; a bad value changes nothing.
 */
final class PlayerPrefs {

    /** Kinds of settings. */
    enum Kind { BOOL, INT, DECIMAL, CHOICE, COLOR }

    /** One setting: the key players type in /range set, its kind and limits. */
    static final class Setting {
        final String key;
        final Kind kind;
        final double min;
        final double max;
        final double step;
        final String[] choices;
        final String help;

        Setting(String key, Kind kind, double min, double max, double step, String help, String... choices) {
            this.key = key;
            this.kind = kind;
            this.min = min;
            this.max = max;
            this.step = step;
            this.help = help;
            this.choices = choices;
        }
    }

    static final String[] PRESETS = {"default", "colorblind", "high_contrast", "custom"};
    static final String[] PARTICLES = {"dust", "end_rod", "flame", "happy_villager", "crit"};
    static final String[] SHAPES = {"ring", "full"};
    static final String[] AREAS = {"sphere", "circle", "blocks", "cylinder", "cube"};
    static final String[] MIDDLES = {"block", "corner"};
    static final String[] SLICES = {"off", "follow", "fixed"};
    static final String[] LEVELS = {"auto", "1", "2", "3", "4"};

    static final List<Setting> SETTINGS = Collections.unmodifiableList(Arrays.asList(
            new Setting("preset", Kind.CHOICE, 0, 0, 0, "color set: default, colorblind (Okabe-Ito), high_contrast, custom", PRESETS),
            new Setting("particle", Kind.CHOICE, 0, 0, 0, "which particle draws the outlines (only dust takes the range colors)", PARTICLES),
            new Setting("size", Kind.DECIMAL, 0.5, 4, 0.25, "size of dust particles"),
            new Setting("spacing", Kind.DECIMAL, 0.25, 4, 0.25, "blocks between two particles (bigger = fewer particles)"),
            new Setting("refresh", Kind.INT, 10, 100, 10, "redraw every this many ticks (20 = 1 second); particles fade in about a second"),
            new Setting("shape", Kind.CHOICE, 0, 0, 0, "ring = only where the range meets your height, full = whole spheres", SHAPES),
            new Setting("nearest", Kind.INT, 0, 20, 1, "only the closest this many of each range, like 1 = the nearest beacon and the nearest spawner (0 = all)"),
            new Setting("radius", Kind.INT, 1, 256, 1, "size of your own range (/range custom), in blocks from the middle to the edge"),
            new Setting("area", Kind.CHOICE, 0, 0, 0, "shape of your own range: sphere, circle (flat), blocks (which blocks to place for a round build), cylinder or cube", AREAS),
            new Setting("height", Kind.INT, 0, 384, 1, "how many blocks up your own cylinder or cube goes (0 = as far up and down as to the sides)"),
            new Setting("middle", Kind.CHOICE, 0, 0, 0, "middle of your own range: a block (odd widths) or the corner between four blocks (even widths)", MIDDLES),
            new Setting("follow", Kind.BOOL, 0, 0, 0, "your own range moves with you instead of staying on its spot"),
            new Setting("preview", Kind.BOOL, 0, 0, 0, "hold a beacon, conduit, spawner, sculk or trial block to see its range where you would place it"),
            new Setting("levels", Kind.CHOICE, 0, 0, 0, "pyramid levels of a beacon you haven't placed yet: auto (what is under that spot, or 4 if nothing is), or 1 to 4", LEVELS),
            new Setting("others", Kind.BOOL, 0, 0, 0, "while you hold such a block, also show the ranges of that kind that are there already"),
            new Setting("slice", Kind.CHOICE, 0, 0, 0, "round ranges cut at one height, exactly along the blocks in range there: off, follow (your height) or fixed (at slicey)", SLICES),
            new Setting("slicey", Kind.INT, -512, 512, 1, "the height of a fixed slice (the blocks your feet would be in)"),
            new Setting("layers", Kind.INT, 0, 3, 1, "more slices above and below in a darker color, this many on each side"),
            new Setting("gap", Kind.INT, 1, 32, 1, "how many blocks apart those extra slices are"),
            new Setting("slime", Kind.BOOL, 0, 0, 0, "outlines of the slime chunks around you (if this server allows it)"),
            new Setting("slimeradius", Kind.INT, 1, 8, 1, "how many chunks around you slime chunks are shown"),
            new Setting("slimebest", Kind.BOOL, 0, 0, 0, "also mark the best place for a slime farm nearby"),
            new Setting("slimefarm", Kind.INT, 1, 8, 1, "how many chunks wide and long that farm will be"),
            new Setting("portals", Kind.BOOL, 0, 0, 0, "where nether portals link: the matching spot in the other dimension"),
            new Setting("portalarea", Kind.BOOL, 0, 0, 0, "the edge of the area around that spot where the game looks for a portal"),
            new Setting("remember", Kind.BOOL, 0, 0, 0, "bring your ranges back after a server restart"),
            new Setting("actionbar", Kind.BOOL, 0, 0, 0, "a summary of nearby ranges above your hotbar"),
            new Setting("compact", Kind.BOOL, 0, 0, 0, "shorter summary: only counts"),
            new Setting("messages", Kind.BOOL, 0, 0, 0, "chat messages when you switch a range"),
            new Setting("sounds", Kind.BOOL, 0, 0, 0, "a click when you switch a range"),
            new Setting("volume", Kind.INT, 0, 100, 10, "click volume in percent")));

    /** What the server owner allows (config.yml "players:" section). */
    static final class Limits {
        boolean customColors = true;
        List<String> particles = new ArrayList<>(Arrays.asList(PARTICLES));
        double maxSize = 2;
        double minSpacing = 0.5;
        int minRefresh = 20;
        /** Biggest range players may make themselves (1.7.0). */
        int maxRadius = 256;
        boolean fullShapes = true;
        boolean sounds = true;
        /** Slime chunks give a bit of the world's seed away, so the owner has to turn them on (1.12.0). */
        boolean slimes = false;
        /** Nether portal links (1.13.0). */
        boolean portals = true;
        /** Defaults for players who haven't changed anything (also checked against the limits). */
        final Map<String, String> defaults = new LinkedHashMap<>();
    }

    // values (defaults = how Range Sight Plugin 1.1.0 looked)
    String preset = "default";
    String particle = "dust";
    double size = 1.0;
    double spacing = 0.5;
    int refresh = 20;
    String shape = "ring";
    /** Only the nearest this many of each range; 0 = all (1.3.0). */
    int nearest = 0;
    /** The player's own range (1.7.0). */
    int radius = 16;
    String area = "sphere";
    int height = 0;
    String middle = "block";
    boolean follow = false;
    /** The range of the block in the player's hand, before it is placed (1.10.0). */
    boolean preview = true;
    String levels = "auto";
    boolean others = true;
    /** Round ranges cut at one height, block by block (1.11.0). */
    String slice = "off";
    int sliceY = 64;
    int layers = 0;
    int gap = 8;
    /** Slime chunks (1.12.0). */
    boolean slime = false;
    int slimeRadius = 4;
    boolean slimeBest = false;
    int slimeFarm = 3;
    /** Nether portal links (1.13.0). */
    boolean portals = false;
    boolean portalArea = true;
    /** Ranges that were on come back after a restart (1.4.0). */
    boolean remember = true;
    /** The ranges that were on, saved in the player's file while {@link #remember} is on. */
    final java.util.Set<RangeType> shown = java.util.EnumSet.noneOf(RangeType.class);
    /** The spot of the mob spawning distances, saved while they are on and {@link #remember} is on (1.6.0). */
    Spot spot;
    /** The spot of the player's own range, saved the same way (1.7.0). */
    Spot customSpot;
    /** How many sets of ranges a player can save (1.8.0). */
    static final int SETS = 4;
    /** The player's saved sets of ranges; an empty one has nothing saved. */
    final List<java.util.Set<RangeType>> sets = new ArrayList<>();
    /** Single blocks picked by looking at them (1.9.0). */
    final Picks picks = new Picks();
    boolean actionbar = false;
    boolean compact = false;
    boolean messages = true;
    boolean sounds = false;
    int volume = 100;
    /** Each range's color as 0xRRGGBB. */
    final int[] colors = new int[RangeType.values().length];

    PlayerPrefs() {
        for (int i = 0; i < SETS; i++) {
            sets.add(java.util.EnumSet.noneOf(RangeType.class));
        }
        presetColors("default", colors);
    }

    /** Built-in defaults, then the owner's defaults from config.yml (bad ones are reported and skipped). */
    static PlayerPrefs defaults(Limits limits, List<String> problems) {
        PlayerPrefs p = new PlayerPrefs();
        for (Map.Entry<String, String> e : limits.defaults.entrySet()) {
            String why = p.set(e.getKey(), e.getValue(), limits);
            if (why != null) {
                problems.add("players.defaults." + e.getKey() + ": " + why + "; using " + p.get(e.getKey()));
            }
        }
        return p;
    }

    static Setting setting(String key) {
        for (Setting s : SETTINGS) {
            if (s.key.equalsIgnoreCase(key)) {
                return s;
            }
        }
        return null;
    }

    /** Current value as text (also "color.<type>" keys). */
    String get(String key) {
        RangeType type = colorKey(key);
        if (type != null) {
            return hex(colors[type.ordinal()]);
        }
        switch (key.toLowerCase(Locale.ROOT)) {
            case "preset": return preset;
            case "particle": return particle;
            case "size": return trim(size);
            case "spacing": return trim(spacing);
            case "refresh": return String.valueOf(refresh);
            case "shape": return shape;
            case "nearest": return String.valueOf(nearest);
            case "radius": return String.valueOf(radius);
            case "area": return area;
            case "height": return String.valueOf(height);
            case "middle": return middle;
            case "follow": return String.valueOf(follow);
            case "preview": return String.valueOf(preview);
            case "levels": return levels;
            case "others": return String.valueOf(others);
            case "slice": return slice;
            case "slicey": return String.valueOf(sliceY);
            case "layers": return String.valueOf(layers);
            case "gap": return String.valueOf(gap);
            case "slime": return String.valueOf(slime);
            case "slimeradius": return String.valueOf(slimeRadius);
            case "slimebest": return String.valueOf(slimeBest);
            case "slimefarm": return String.valueOf(slimeFarm);
            case "portals": return String.valueOf(portals);
            case "portalarea": return String.valueOf(portalArea);
            case "remember": return String.valueOf(remember);
            case "actionbar": return String.valueOf(actionbar);
            case "compact": return String.valueOf(compact);
            case "messages": return String.valueOf(messages);
            case "sounds": return String.valueOf(sounds);
            case "volume": return String.valueOf(volume);
            default: return null;
        }
    }

    /**
     * Sets a value from text. Returns null if it was taken, else why not (and nothing changes). Values beyond the
     * owner's limits are refused, not silently changed, so the player knows.
     */
    String set(String key, String text, Limits limits) {
        if (key == null || text == null) {
            return "missing value";
        }
        String t = text.trim().toLowerCase(Locale.ROOT);
        RangeType type = colorKey(key);
        if (type != null) {
            if (!limits.customColors) {
                return "the server owner turned off custom colors";
            }
            Integer c = parseHex(t);
            if (c == null) {
                return "'" + text + "' is not a #RRGGBB color";
            }
            colors[type.ordinal()] = c;
            preset = matchingPreset();
            return null;
        }
        Setting s = setting(key);
        if (s == null) {
            return "no setting called '" + key + "'";
        }
        Object value;
        switch (s.kind) {
            case BOOL:
                if (!t.equals("true") && !t.equals("false") && !t.equals("on") && !t.equals("off")) {
                    return "use on or off";
                }
                value = t.equals("true") || t.equals("on");
                break;
            case INT:
            case DECIMAL: {
                double d;
                try {
                    d = Double.parseDouble(t);
                } catch (NumberFormatException e) {
                    return "'" + text + "' is not a number";
                }
                if (Double.isNaN(d) || d < s.min || d > s.max || (s.kind == Kind.INT && d != Math.rint(d))) {
                    return "use " + (s.kind == Kind.INT ? "a whole number " : "a number ") + "from " + trim(s.min) + " to " + trim(s.max);
                }
                value = d;
                break;
            }
            case CHOICE:
                if (!Arrays.asList(s.choices).contains(t)) {
                    return "use one of: " + String.join(", ", s.choices);
                }
                value = t;
                break;
            default:
                return "can't set this";
        }
        String limit = checkLimits(s.key, value, limits);
        if (limit != null) {
            return limit;
        }
        switch (s.key) {
            case "preset":
                // Presets are always allowed (even with custom colors off); "custom" keeps the current colors.
                preset = (String) value;
                presetColors(preset, colors);
                break;
            case "particle": particle = (String) value; break;
            case "size": size = (Double) value; break;
            case "spacing": spacing = (Double) value; break;
            case "refresh": refresh = (int) Math.round((Double) value); break;
            case "shape": shape = (String) value; break;
            case "nearest": nearest = (int) Math.round((Double) value); break;
            case "radius": radius = (int) Math.round((Double) value); break;
            case "area": area = (String) value; break;
            case "height": height = (int) Math.round((Double) value); break;
            case "middle": middle = (String) value; break;
            case "follow": follow = (Boolean) value; break;
            case "preview": preview = (Boolean) value; break;
            case "levels": levels = (String) value; break;
            case "others": others = (Boolean) value; break;
            case "slice": slice = (String) value; break;
            case "slicey": sliceY = (int) Math.round((Double) value); break;
            case "layers": layers = (int) Math.round((Double) value); break;
            case "gap": gap = (int) Math.round((Double) value); break;
            case "slime": slime = (Boolean) value; break;
            case "portals": portals = (Boolean) value; break;
            case "portalarea": portalArea = (Boolean) value; break;
            case "slimeradius": slimeRadius = (int) Math.round((Double) value); break;
            case "slimebest": slimeBest = (Boolean) value; break;
            case "slimefarm": slimeFarm = (int) Math.round((Double) value); break;
            case "remember":
                remember = (Boolean) value;
                if (!remember) {
                    shown.clear();
                }
                break;
            case "actionbar": actionbar = (Boolean) value; break;
            case "compact": compact = (Boolean) value; break;
            case "messages": messages = (Boolean) value; break;
            case "sounds": sounds = (Boolean) value; break;
            case "volume": volume = (int) Math.round((Double) value); break;
            default: return "can't set this";
        }
        return null;
    }

    private static String checkLimits(String key, Object value, Limits limits) {
        switch (key) {
            case "particle":
                return limits.particles.contains(value) ? null : "the server owner allows only: " + String.join(", ", limits.particles);
            case "size":
                return (Double) value <= limits.maxSize ? null : "the server owner allows up to " + trim(limits.maxSize);
            case "spacing":
                return (Double) value >= limits.minSpacing ? null : "the server owner allows at least " + trim(limits.minSpacing);
            case "refresh":
                return (Double) value >= limits.minRefresh ? null : "the server owner allows at least " + limits.minRefresh;
            case "radius":
                return (Double) value <= limits.maxRadius ? null : "the server owner allows up to " + limits.maxRadius;
            case "shape":
                return limits.fullShapes || !"full".equals(value) ? null : "the server owner turned off full shapes";
            case "sounds":
                return limits.sounds || !Boolean.TRUE.equals(value) ? null : "the server owner turned off sounds";
            case "portals":
                return limits.portals || !Boolean.TRUE.equals(value) ? null : "this server doesn't show portal links";
            case "slime":
                return limits.slimes || !Boolean.TRUE.equals(value) ? null : "this server doesn't show slime chunks";
            default:
                return null;
        }
    }

    /**
     * After the owner tightens the limits (/range reload), values a player chose earlier may be over them: those go
     * back to the server's default for that setting. Returns the keys that were changed.
     */
    List<String> fitTo(Limits limits, PlayerPrefs serverDefaults) {
        List<String> changed = new ArrayList<>();
        for (Setting s : SETTINGS) {
            String v = get(s.key);
            PlayerPrefs probe = copy();
            if (probe.set(s.key, v, limits) != null) {
                set(s.key, serverDefaults.get(s.key), allowAll());
                changed.add(s.key);
            }
        }
        if (!limits.customColors && preset.equals("custom")) {
            presetColors(serverDefaults.preset.equals("custom") ? "default" : serverDefaults.preset, colors);
            preset = matchingPreset();
            changed.add("colors");
        }
        return changed;
    }

    /** One step to the next value (for the clickable settings menu). Returns the new value as text. */
    String next(String key, int direction, Limits limits) {
        Setting s = setting(key);
        if (s == null) {
            return null;
        }
        String now = get(s.key);
        List<String> options = new ArrayList<>();
        switch (s.kind) {
            case BOOL:
                options.add("false");
                options.add("true");
                break;
            case CHOICE:
                options.addAll(Arrays.asList(s.choices));
                break;
            default:
                for (double v = s.min; v <= s.max + 1e-9; v += s.step) {
                    options.add(s.kind == Kind.INT ? String.valueOf((int) Math.round(v)) : trim(v));
                }
        }
        if (s.key.equals("radius") || s.key.equals("height") || s.key.equals("slicey")) { // 256 clicks would be too many: stop at every 8th (and at 1)
            options.removeIf(o -> !(o.equals("1") && s.key.equals("radius")) && !o.equals(now) && Integer.parseInt(o) % 8 != 0);
        }
        int i = options.indexOf(now);
        for (int tries = 0; tries < options.size(); tries++) {
            i = Math.floorMod(i + direction, options.size());
            if (set(s.key, options.get(i), limits) == null) {
                break; // skip values the owner doesn't allow
            }
        }
        return get(s.key);
    }

    /** Settings back to the server's defaults. Which ranges are on is kept. */
    void reset(PlayerPrefs serverDefaults) {
        java.util.Set<RangeType> on = java.util.EnumSet.noneOf(RangeType.class);
        on.addAll(shown);
        Spot at = spot;
        Spot own = customSpot;
        List<java.util.Set<RangeType>> kept = new ArrayList<>(sets);
        Picks picked = new Picks();
        picked.copyFrom(picks);
        copyFrom(serverDefaults);
        picks.copyFrom(picked);
        for (int i = 0; i < SETS; i++) {
            saveSet(i, kept.get(i));
        }
        spot = at;
        customSpot = own;
        remember(on);
    }

    /** Saves these ranges as a set (0 to 3). Nothing in it = an empty set. */
    void saveSet(int i, java.util.Set<RangeType> on) {
        java.util.Set<RangeType> copy = java.util.EnumSet.noneOf(RangeType.class);
        copy.addAll(on);
        sets.set(i, copy);
    }

    /** The next saved set after the one that is on now (the first saved one if none is), or -1 if nothing is saved. */
    int nextSet(java.util.Set<RangeType> on) {
        int now = on.isEmpty() ? -1 : sets.indexOf(on);
        for (int step = 1; step <= SETS; step++) {
            int i = Math.floorMod(now + step, SETS);
            if (!sets.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /** "1" to "4" as 0 to 3, or -1. */
    static int setNumber(String text) {
        return text != null && text.matches("[1-" + SETS + "]") ? text.charAt(0) - '1' : -1;
    }

    private static String ids(java.util.Set<RangeType> types) {
        StringBuilder out = new StringBuilder();
        for (RangeType t : types) {
            out.append(out.length() == 0 ? "" : ",").append(t.id);
        }
        return out.toString();
    }

    /** Which ranges are on now, to bring them back after a restart (nothing if the player turned that off). */
    void remember(java.util.Set<RangeType> on) {
        java.util.Set<RangeType> copy = java.util.EnumSet.noneOf(RangeType.class);
        copy.addAll(on);
        shown.clear();
        if (remember) {
            shown.addAll(copy);
        }
    }

    boolean sameAs(PlayerPrefs other) {
        if (!Arrays.equals(colors, other.colors) || !shown.equals(other.shown) || !sets.equals(other.sets) || !picks.equals(other.picks)) {
            return false;
        }
        for (Setting s : SETTINGS) {
            if (!get(s.key).equals(other.get(s.key))) {
                return false;
            }
        }
        return true;
    }

    PlayerPrefs copy() {
        PlayerPrefs p = new PlayerPrefs();
        p.copyFrom(this);
        return p;
    }

    private void copyFrom(PlayerPrefs o) {
        preset = o.preset;
        particle = o.particle;
        size = o.size;
        spacing = o.spacing;
        refresh = o.refresh;
        shape = o.shape;
        nearest = o.nearest;
        radius = o.radius;
        area = o.area;
        height = o.height;
        middle = o.middle;
        follow = o.follow;
        preview = o.preview;
        levels = o.levels;
        others = o.others;
        slice = o.slice;
        sliceY = o.sliceY;
        layers = o.layers;
        gap = o.gap;
        slime = o.slime;
        slimeRadius = o.slimeRadius;
        slimeBest = o.slimeBest;
        slimeFarm = o.slimeFarm;
        portals = o.portals;
        portalArea = o.portalArea;
        remember = o.remember;
        shown.clear();
        shown.addAll(o.shown);
        for (int i = 0; i < SETS; i++) {
            saveSet(i, o.sets.get(i));
        }
        picks.copyFrom(o.picks);
        spot = o.spot;
        customSpot = o.customSpot;
        actionbar = o.actionbar;
        compact = o.compact;
        messages = o.messages;
        sounds = o.sounds;
        volume = o.volume;
        System.arraycopy(o.colors, 0, colors, 0, colors.length);
    }

    /** Everything as text, for saving (setting keys and color.<type>). */
    Map<String, String> toMap() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Setting s : SETTINGS) {
            out.put(s.key, get(s.key));
        }
        for (RangeType t : RangeType.values()) {
            out.put("color." + t.id, hex(colors[t.ordinal()]));
        }
        for (int i = 0; i < SETS; i++) {
            if (!sets.get(i).isEmpty()) {
                out.put("set-" + (i + 1), ids(sets.get(i)));
            }
        }
        if (!picks.isEmpty()) {
            out.put("picked", picks.toString());
        }
        if (!shown.isEmpty()) {
            out.put("shown", ids(shown));
            if (spot != null && shown.contains(RangeType.MOB_SPAWN)) {
                out.put("spot", spot.toString());
            }
            if (customSpot != null && shown.contains(RangeType.CUSTOM)) {
                out.put("custom-spot", customSpot.toString());
            }
        }
        return out;
    }

    /**
     * Loads saved values; each bad one keeps the default and is reported. Colors are loaded before the preset so a
     * saved "custom" keeps its colors.
     */
    List<String> fromMap(Map<String, String> saved, Limits limits) {
        List<String> problems = new ArrayList<>();
        for (RangeType t : RangeType.values()) {
            String v = saved.get("color." + t.id);
            if (v != null) {
                Integer c = parseHex(v);
                if (c == null) {
                    problems.add("color." + t.id + ": '" + v + "' is not a #RRGGBB color");
                } else if (limits.customColors) {
                    colors[t.ordinal()] = c;
                }
            }
        }
        for (Setting s : SETTINGS) {
            String v = saved.get(s.key);
            if (v == null || (s.key.equals("preset") && v.equals("custom"))) {
                continue;
            }
            String why = set(s.key, v, limits);
            if (why != null) {
                problems.add(s.key + ": " + why);
            }
        }
        String at = saved.get("spot");
        spot = at == null ? null : Spot.parse(at);
        if (at != null && spot == null) {
            problems.add("spot: '" + at + "' is not a place");
        }
        String own = saved.get("custom-spot");
        customSpot = own == null ? null : Spot.parse(own);
        if (own != null && customSpot == null) {
            problems.add("custom-spot: '" + own + "' is not a place");
        }
        picks.load(saved.get("picked"), problems);
        shown.clear();
        if (remember) {
            shown.addAll(types("shown", saved.get("shown"), problems));
        }
        for (int i = 0; i < SETS; i++) {
            saveSet(i, types("set-" + (i + 1), saved.get("set-" + (i + 1)), problems));
        }
        preset = matchingPreset();
        return problems;
    }

    private static java.util.Set<RangeType> types(String key, String text, List<String> problems) {
        java.util.Set<RangeType> out = java.util.EnumSet.noneOf(RangeType.class);
        for (String id : text == null ? new String[0] : text.split("[,\\s]+")) {
            RangeType t = RangeType.byId(id);
            if (t != null) {
                out.add(t);
            } else if (!id.isEmpty()) {
                problems.add(key + ": no range called '" + id + "'");
            }
        }
        return out;
    }

    int color(RangeType type) {
        return colors[type.ordinal()];
    }

    private String matchingPreset() {
        int[] c = new int[colors.length];
        for (String p : PRESETS) {
            if (p.equals("custom")) {
                continue;
            }
            presetColors(p, c);
            if (Arrays.equals(c, colors)) {
                return p;
            }
        }
        return "custom";
    }

    /** Fills {@code out} with a preset's colors ("custom" leaves it as it is). Same sets as the mod. */
    static void presetColors(String preset, int[] out) {
        int[] c;
        switch (preset) {
            case "colorblind":
                c = new int[]{0x56B4E9, 0x0072B2, 0xD55E00, 0xE69F00, 0x009E73, 0xF0E442, 0xCC79A7, 0xDDDDDD, 0x999999, 0xFFFFFF};
                break;
            case "high_contrast":
                c = new int[]{0x00FFFF, 0xFFFFFF, 0xFF0000, 0xFF8000, 0x00FF00, 0xFFFF00, 0xFF00FF, 0x4060FF, 0xFF9EC8, 0xB0FFB0};
                break;
            case "default":
                c = new int[RangeType.values().length];
                for (RangeType t : RangeType.values()) {
                    c[t.ordinal()] = t.color.asRGB();
                }
                break;
            default:
                return;
        }
        System.arraycopy(c, 0, out, 0, out.length);
    }

    static Limits allowAll() {
        Limits l = new Limits();
        l.maxSize = 4;
        l.slimes = true;
        l.minSpacing = 0.25;
        l.minRefresh = 10;
        return l;
    }

    private static RangeType colorKey(String key) {
        String k = key.toLowerCase(Locale.ROOT);
        return k.startsWith("color.") ? RangeType.byId(k.substring(6)) : null;
    }

    static Integer parseHex(String text) {
        String hex = text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (!hex.matches("[0-9a-fA-F]{6}")) {
            return null;
        }
        return Integer.parseInt(hex, 16);
    }

    static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    static String trim(double d) {
        if (d == Math.rint(d)) {
            return String.valueOf((long) d);
        }
        String s = String.format(Locale.ROOT, "%.2f", d);
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }
}
