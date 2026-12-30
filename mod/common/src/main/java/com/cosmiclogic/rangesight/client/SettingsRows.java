package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeSight;
import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * What the settings screen shows, without any screen code, so every Minecraft version (each with its own button
 * classes, 1.12.2 to 26.3) builds the same screen. Seven pages (Ranges, Colors, Look, HUD, Behavior, Extras, Slice) chosen with tabs
 * at the top; Preview, Reset to defaults and Done at the bottom. Coordinates are relative to the screen's center
 * and the top of the page's content.
 *
 * <p>Text comes through a translate function (each version has its own language class).
 */
public final class SettingsRows {

    public static final int ROW = 22;
    public static final String[] PAGES = {"ranges", "colors", "look", "hud", "behavior", "extras", "slice"};

    /** Button, or a text box (for #RRGGBB colors). */
    public enum Kind { BUTTON, FIELD }

    /** One widget: where it goes, what it says, what it does. */
    public static final class Spec {
        public final Kind kind;
        public final int x;
        public final int row;
        public final int width;
        private final Supplier<String> label;
        /** Text color (0xRRGGBB) or -1 for the normal color. */
        private final IntSupplier color;
        public final String tip;
        public final Runnable press;
        /** Text boxes only: called with the new text; returns false if it isn't a valid value (nothing changes). */
        public final Function<String, Boolean> edit;
        /** False for a button that can't be used right now. */
        public final boolean active;
        /** Added to the end of the tooltip, or null (which ranges are in a saved set). */
        String extraTip;
        /** Text boxes only: the most letters. */
        public int max = 7;

        Spec(Kind kind, int x, int row, int width, Supplier<String> label, IntSupplier color, String tip,
             Runnable press, Function<String, Boolean> edit, boolean active) {
            this.kind = kind;
            this.x = x;
            this.row = row;
            this.width = width;
            this.label = label;
            this.color = color;
            this.tip = tip;
            this.press = press;
            this.edit = edit;
            this.active = active;
        }

        public String label() {
            return label.get();
        }

        public int color() {
            return color.getAsInt();
        }
    }

    /** What the screen needs from its version: language, and the actions behind the bottom buttons. */
    public interface Host {
        String tr(String key, Object... args);

        /** Rebuilds the screen on another page. */
        void showPage(String page);

        /** Hides the screen for a few seconds so you can see the world (and HUD) with the new settings. */
        void preview();

        boolean canPreview();

        void close();

        /** What was found nearby by the last look around. */
        RangeStats stats();
    }

    /** The quick menu (1.8.0): the most used buttons on one page, without the tabs. */
    public static final String QUICK = "quick";

    /** The title above a page. */
    public static String titleKey(String page) {
        return RangeSight.MOD_ID + (page.equals(QUICK) ? ".quick.title" : ".settings.title");
    }

    /** The pages behind the last tab (1.12.0): a second row of buttons switches between them. */
    public static final String[] TOOLS = {"slice", "slime", "portals"};

    static boolean isTool(String page) {
        for (String tool : TOOLS) {
            if (tool.equals(page)) {
                return true;
            }
        }
        return false;
    }

    private static boolean resetArmed;
    private static boolean forgetArmed;

    private SettingsRows() {
    }

    public static String title(Host h) {
        return h.tr(RangeSight.MOD_ID + ".settings.title");
    }

    /** Content rows of the tallest page, so the screen layout doesn't jump between pages. */
    public static int rows() {
        return 7;
    }

    public static List<Spec> build(final RangeConfig c, int[] mc, final String page, final Host h) {
        List<Spec> out = new ArrayList<>();
        final String id = RangeSight.MOD_ID;
        if (page.equals(QUICK)) {
            quick(out, c, mc, h);
            return out;
        }
        // tabs (row -1)
        for (int i = 0; i < PAGES.length; i++) {
            final String p = PAGES[i];
            final boolean here = p.equals(page) || isTool(p) && isTool(page);
            final String name = id + ".page." + (isTool(p) ? "tools" : p);
            out.add(new Spec(Kind.BUTTON, -205 + i * 59, -1, 56, () -> (here ? "[" : "") + h.tr(name) + (here ? "]" : ""), () -> -1,
                    name + ".tip", () -> h.showPage(p), null, !here));
        }
        for (int i = 0; isTool(page) && i < TOOLS.length; i++) {
            final String p = TOOLS[i];
            int w = (410 - (TOOLS.length - 1) * 5) / TOOLS.length;
            out.add(new Spec(Kind.BUTTON, -205 + i * (w + 5), 0, w, () -> (p.equals(page) ? "[" : "") + h.tr(id + ".page." + p)
                    + (p.equals(page) ? "]" : ""), () -> -1, id + ".page." + p + ".tip", () -> h.showPage(p), null, !p.equals(page)));
        }
        switch (page) {
            case "colors":
                colors(out, c, mc, h);
                break;
            case "look":
                generic(out, c, RangeConfig.PAGE_LOOK, h);
                break;
            case "hud":
                generic(out, c, RangeConfig.PAGE_HUD, h);
                colorField(out, c, RangeConfig.setting("hud.textColor"), 6, 0, h);
                colorField(out, c, RangeConfig.setting("hud.backgroundColor"), 6, 1, h);
                break;
            case "behavior":
                generic(out, c, RangeConfig.PAGE_BEHAVIOR, h); // 9 settings: 5 rows
                colorField(out, c, RangeConfig.setting("colors.messages"), 5, 0, h);
                colorField(out, c, RangeConfig.setting("colors.messageOn"), 5, 1, h);
                colorField(out, c, RangeConfig.setting("colors.messageOff"), 6, 0, h);
                break;
            case "extras":
                generic(out, c, RangeConfig.PAGE_EXTRAS, h);
                break;
            case "slice":
                generic(out, c, RangeConfig.PAGE_SLICE, 1, h);
                out.add(new Spec(Kind.BUTTON, -205, 6, 410, () -> h.tr(id + ".slice.key"), () -> -1, id + ".slice.key.tip", () -> { }, null, false));
                break;
            case "slime":
                generic(out, c, RangeConfig.PAGE_SLIME, 1, h); // 8 settings: 4 rows
                colorField(out, c, RangeConfig.setting("slime.color"), 5, 0, h);
                out.add(new Spec(Kind.BUTTON, 5, 5, 80, () -> h.tr(id + ".slime.seed"), () -> c.slimes().seedNow(c) == null ? 0xFFAA00 : -1,
                        id + ".slime.seed.tip", () -> { }, null, false));
                Spec seed = new Spec(Kind.FIELD, 87, 5, 118, () -> c.slimes().knowsSeed() ? String.valueOf(c.slimes().seedNow(c)) : c.seed(), () -> -1,
                        id + ".slime.seed.tip", null, c::setSeed, true);
                seed.max = SlimeChunks.MAX_SEED;
                out.add(seed);
                out.add(new Spec(Kind.BUTTON, -205, 6, 410, () -> h.tr(id + ".slice.key"), () -> -1, id + ".slime.key.tip", () -> { }, null, false));
                break;
            case "portals":
                generic(out, c, RangeConfig.PAGE_PORTALS, 1, h); // 6 settings: 3 rows
                colorField(out, c, RangeConfig.setting("portals.color"), 4, 0, h);
                out.add(new Spec(Kind.BUTTON, 5, 4, 200, () -> h.tr(id + ".portals.known", c.portals().count(c, false), c.portals().count(c, true)),
                        () -> -1, id + ".portals.known.tip", () -> { }, null, false));
                out.add(new Spec(Kind.BUTTON, -205, 5, 200, () -> h.tr(id + (c.portals().plan(c) == null ? ".portals.plan.none" : ".portals.plan.remove")),
                        () -> -1, id + ".portals.plan.tip", () -> c.portals().dropPlan(c), null, c.portals().plan(c) != null));
                out.add(new Spec(Kind.BUTTON, 5, 5, 200, () -> h.tr(id + (forgetArmed ? ".settings.reset.confirm" : ".portals.forget")),
                        () -> forgetArmed ? 0xFF5555 : -1, id + ".portals.forget.tip", () -> {
                            if (forgetArmed) {
                                c.portals().forget(c);
                            }
                            forgetArmed = !forgetArmed;
                        }, null, true));
                out.add(new Spec(Kind.BUTTON, -205, 6, 410, () -> h.tr(id + ".slice.key"), () -> -1, id + ".portals.key.tip", () -> { }, null, false));
                break;
            default:
                ranges(out, c, mc, h);
        }
        // bottom row
        int bottom = rows();
        out.add(new Spec(Kind.BUTTON, -205, bottom, 132, () -> h.tr(id + ".settings.preview"), () -> -1,
                id + ".settings.preview.tip", h::preview, null, h.canPreview()));
        out.add(new Spec(Kind.BUTTON, -69, bottom, 136, () -> h.tr(resetArmed ? id + ".settings.reset.confirm" : id + ".settings.reset"),
                () -> resetArmed ? 0xFF5555 : -1, id + ".settings.reset.tip", () -> {
                    if (resetArmed) {
                        c.resetToDefaults();
                        resetArmed = false;
                    } else {
                        resetArmed = true;
                    }
                }, null, true));
        out.add(new Spec(Kind.BUTTON, 71, bottom, 134, () -> h.tr("gui.done"), () -> -1, null, h::close, null, true));
        return out;
    }

    /** Any other button cancels a half-done reset. */
    public static void pressed(Spec spec) {
        if (!(RangeSight.MOD_ID + ".settings.reset.tip").equals(spec.tip)) {
            resetArmed = false;
        }
        if (!(RangeSight.MOD_ID + ".portals.forget.tip").equals(spec.tip)) {
            forgetArmed = false;
        }
    }

    private static void ranges(List<Spec> out, final RangeConfig c, int[] mc, final Host h) {
        final String id = RangeSight.MOD_ID;
        List<RangeType> types = RangeType.availableTypes(mc);
        for (int i = 0; i < types.size(); i++) {
            final RangeType type = types.get(i);
            int col = i % 2 == 0 ? -205 : 5;
            int row = i / 2;
            out.add(new Spec(Kind.BUTTON, col, row, 150,
                    () -> h.tr(id + (c.isEnabled(type) ? ".settings.on" : ".settings.off"), h.tr(type.labelKey())),
                    () -> c.isEnabled(type) ? -1 : 0xA0A0A0, id + ".help." + type.id,
                    () -> c.setEnabled(type, !c.isEnabled(type)), null, true));
            out.add(new Spec(Kind.BUTTON, col + 152, row, 48, () -> "■■■", () -> c.color(type) & 0xFFFFFF,
                    id + ".settings.color.tip", () -> c.nextColor(type), null, true));
        }
        int row = (types.size() + 1) / 2;
        out.add(new Spec(Kind.BUTTON, -205, row, 98, () -> h.tr(id + ".settings.all_on"), () -> -1, null, () -> c.setAll(true), null, true));
        out.add(new Spec(Kind.BUTTON, -103, row, 98, () -> h.tr(id + ".settings.all_off"), () -> -1, null, () -> c.setAll(false), null, true));
        out.add(new Spec(Kind.BUTTON, 5, row, 200, () -> h.tr(id + ".settings.keys.short"), () -> -1, id + ".settings.keys", () -> { }, null, false));
    }

    private static void quick(List<Spec> out, final RangeConfig c, final int[] mc, final Host h) {
        final String id = RangeSight.MOD_ID;
        final List<RangeType> types = RangeType.availableTypes(mc);
        for (int i = 0; i < types.size(); i++) {
            final RangeType type = types.get(i);
            int col = i % 2 == 0 ? -205 : 5;
            out.add(new Spec(Kind.BUTTON, col, i / 2, 160, () -> {
                        int found = c.isEnabled(type) && counts(type) ? h.stats().count(type) : -1;
                        return h.tr(id + (c.isEnabled(type) ? ".settings.on" : ".settings.off"), h.tr(type.labelKey()))
                                + (found < 0 ? "" : " (" + found + ")");
                    }, () -> c.isEnabled(type) ? c.color(type) & 0xFFFFFF : 0xA0A0A0, id + ".help." + type.id,
                    () -> c.setEnabled(type, !c.isEnabled(type)), null, true));
            out.add(new Spec(Kind.BUTTON, col + 162, i / 2, 38, () -> h.tr(id + ".quick.only"), () -> -1, id + ".quick.only.tip",
                    () -> c.only(type), null, true));
        }
        if (!c.picks().isEmpty() || c.preview().plans() > 0) { // above the ranges, where the full settings have their page buttons
            out.add(new Spec(Kind.BUTTON, -205, -1, 410, () -> c.picks().isEmpty() ? c.preview().plans() > 0
                    ? h.tr(id + ".quick.plans", c.preview().plans()) : h.tr(id + ".quick.picks.none")
                    : h.tr(id + ".quick.picks", c.picks().count(false), c.picks().count(true)), () -> c.picks().isEmpty() && c.preview().plans() == 0 ? 0xA0A0A0 : -1,
                    id + ".quick.picks.tip", c::clearPicks, null, true));
        }
        int row = 5;
        final RangeConfig.Setting hud = RangeConfig.setting("hud.enabled");
        out.add(new Spec(Kind.BUTTON, -205, row, 100, () -> h.tr(id + ".settings.all_on"), () -> -1, id + ".quick.all_on.tip",
                () -> c.setAll(true), null, true));
        out.add(new Spec(Kind.BUTTON, -102, row, 100, () -> h.tr(id + ".settings.all_off"), () -> -1, id + ".quick.all_off.tip",
                () -> c.setAll(false), null, true));
        out.add(new Spec(Kind.BUTTON, 2, row, 100, () -> h.tr(id + ".quick.back"), () -> c.canGoBack() ? -1 : 0xA0A0A0,
                id + ".quick.back.tip", c::goBack, null, true));
        out.add(new Spec(Kind.BUTTON, 105, row, 100, () -> h.tr(hud.labelKey(), value(c, hud, h)),
                () -> c.hudEnabled ? -1 : 0xA0A0A0, hud.labelKey() + ".tip", () -> c.step(hud, 1), null, true));
        row++;
        for (int i = 0; i < RangeConfig.SETS; i++) {
            final int n = i;
            int x = -205 + i * 103 + (i > 1 ? 1 : 0);
            Spec use = new Spec(Kind.BUTTON, x, row, 60, () -> h.tr(id + ".quick.set", n + 1, inSet(c, n, types)),
                    () -> c.savedSet(n) == null ? 0xA0A0A0 : -1, id + ".quick.set.tip", () -> c.useSet(n), null, true);
            use.extraTip = setNames(c, n, types, h);
            out.add(use);
            out.add(new Spec(Kind.BUTTON, x + 61, row, 39, () -> h.tr(id + ".quick.save"), () -> -1, id + ".quick.save.tip", () -> {
                c.saveSet(n);
                h.showPage(QUICK); // the set's tooltip says what is in it now
            }, null, true));
        }
        row++;
        final RangeConfig.Setting style = RangeConfig.setting("look.style");
        final RangeConfig.Setting distance = RangeConfig.setting("scanChunks");
        out.add(new Spec(Kind.BUTTON, -205, row, 100, () -> value(c, style, h), () -> -1,
                style.labelKey() + ".tip", () -> c.step(style, 1), null, true));
        out.add(new Spec(Kind.BUTTON, -102, row, 100, () -> h.tr(id + ".quick.distance", c.scanChunks), () -> -1,
                distance.labelKey() + ".tip", c::nextScanChunks, null, true));
        out.add(new Spec(Kind.BUTTON, 2, row, 100, () -> h.tr(id + ".quick.settings"), () -> -1, id + ".quick.settings.tip",
                () -> h.showPage("ranges"), null, true));
        out.add(new Spec(Kind.BUTTON, 105, row, 100, () -> h.tr("gui.done"), () -> -1, null, h::close, null, true));
    }

    /** Ranges that belong to something in the world: how many were found is worth showing. */
    private static boolean counts(RangeType type) {
        return type != RangeType.SPAWN_CHUNKS && type != RangeType.MOB_SPAWN && type != RangeType.CUSTOM;
    }

    /** How many ranges of this Minecraft version are in a saved set. */
    static int inSet(RangeConfig c, int set, List<RangeType> types) {
        int n = 0;
        for (RangeType type : types) {
            n += c.savedSet(set) != null && c.savedSet(set).contains(type) ? 1 : 0;
        }
        return n;
    }

    private static String setNames(RangeConfig c, int set, List<RangeType> types, Host h) {
        List<String> names = new ArrayList<>();
        for (RangeType type : types) {
            if (c.savedSet(set) != null && c.savedSet(set).contains(type)) {
                names.add(h.tr(type.labelKey()));
            }
        }
        return names.isEmpty() ? null : String.join(", ", names);
    }

    private static void colors(List<Spec> out, final RangeConfig c, int[] mc, final Host h) {
        final String id = RangeSight.MOD_ID;
        final RangeConfig.Setting preset = RangeConfig.setting("colors.preset");
        out.add(new Spec(Kind.BUTTON, -205, 0, 410, () -> h.tr(preset.labelKey(), value(c, preset, h)), () -> -1,
                preset.labelKey() + ".tip", () -> c.step(preset, 1), null, true));
        List<RangeType> types = RangeType.availableTypes(mc);
        int i = 0;
        for (final RangeType type : types) {
            int col = i % 2 == 0 ? -205 : 5;
            int row = 1 + i / 2;
            out.add(new Spec(Kind.BUTTON, col, row, 120, () -> "■ " + h.tr(type.labelKey()), () -> c.color(type) & 0xFFFFFF,
                    id + ".settings.color.tip", () -> c.nextColor(type), null, true));
            out.add(new Spec(Kind.FIELD, col + 122, row, 78, () -> RangeConfig.hex(c.color(type)), () -> -1,
                    id + ".settings.hex.tip", null, text -> c.setColor(type, text), true));
            i++;
        }
        for (String key : new String[]{"colors.sculkDarkness", "colors.spawnerBox"}) {
            colorField(out, c, RangeConfig.setting(key), 1 + i / 2, i % 2, h);
            i++;
        }
    }

    /** A color setting: its name (in its color; click = next color) and a #RRGGBB box. */
    private static void colorField(List<Spec> out, final RangeConfig c, final RangeConfig.Setting s, int row, int column, final Host h) {
        int col = column == 0 ? -205 : 5;
        out.add(new Spec(Kind.BUTTON, col, row, 120, () -> "■ " + h.tr(s.labelKey() + ".name"), () -> {
                    Integer rgb = RangeConfig.parseColorOrNull(c.get(s));
                    return rgb == null ? -1 : rgb & 0xFFFFFF;
                }, s.labelKey() + ".tip", () -> c.step(s, 1), null, true));
        out.add(new Spec(Kind.FIELD, col + 122, row, 78, () -> c.get(s), () -> -1, RangeSight.MOD_ID + ".settings.hex.tip", null,
                text -> {
                    boolean ok = c.set(s, text);
                    if (ok) {
                        c.save();
                    }
                    return ok;
                }, true));
    }

    /** Every non-color setting of a page: on/off settings as one button, numbers and choices as - [value] +. */
    private static void generic(List<Spec> out, final RangeConfig c, String page, final Host h) {
        generic(out, c, page, 0, h);
    }

    private static void generic(List<Spec> out, final RangeConfig c, String page, int firstRow, final Host h) {
        int i = 0;
        for (final RangeConfig.Setting s : RangeConfig.SETTINGS) {
            if (!s.page.equals(page) || s.kind == RangeConfig.Kind.COLOR || s.kind == RangeConfig.Kind.COLOR_AUTO) {
                continue;
            }
            int col = i % 2 == 0 ? -205 : 5;
            int row = firstRow + i / 2;
            String tip = s.labelKey() + ".tip";
            if (s.kind == RangeConfig.Kind.BOOL) {
                out.add(new Spec(Kind.BUTTON, col, row, 200, () -> h.tr(s.labelKey(), value(c, s, h)),
                        () -> Boolean.parseBoolean(c.get(s)) ? -1 : 0xA0A0A0, tip, () -> c.step(s, 1), null, true));
            } else if (s.kind == RangeConfig.Kind.INT && s.step == 1 && s.max > 100) { // many values: type it
                out.add(new Spec(Kind.BUTTON, col, row, 150, () -> h.tr(s.labelKey(), value(c, s, h)), () -> -1, tip,
                        () -> c.step(s, 1), null, true));
                out.add(new Spec(Kind.FIELD, col + 152, row, 48, () -> c.get(s), () -> -1, tip, null, text -> {
                    boolean ok = c.set(s, text);
                    if (ok) {
                        c.save();
                    }
                    return ok;
                }, true));
            } else {
                out.add(new Spec(Kind.BUTTON, col, row, 20, () -> "-", () -> -1, tip, () -> c.step(s, -1), null, true));
                out.add(new Spec(Kind.BUTTON, col + 22, row, 156, () -> h.tr(s.labelKey(), value(c, s, h)), () -> -1, tip,
                        () -> c.step(s, 1), null, true));
                out.add(new Spec(Kind.BUTTON, col + 180, row, 20, () -> "+", () -> -1, tip, () -> c.step(s, 1), null, true));
            }
            i++;
        }
    }

    /** A setting's value as shown on its button. */
    static String value(RangeConfig c, RangeConfig.Setting s, Host h) {
        String v = c.get(s);
        switch (s.kind) {
            case BOOL:
                return h.tr(Boolean.parseBoolean(v) ? "options.on" : "options.off");
            case CHOICE:
                return h.tr(RangeSight.MOD_ID + ".choice." + v);
            default:
                if (s.key.equals("custom.height") && v.equals("0")) {
                    return h.tr(RangeSight.MOD_ID + ".choice.same");
                }
                return s.key.equals("behavior.nearestPerType") && v.equals("0") ? h.tr(RangeSight.MOD_ID + ".choice.all") : v;
        }
    }

    /** Tooltip text for a widget, or null. */
    public static String tip(Spec spec, Host h) {
        return spec.tip == null ? null : h.tr(spec.tip) + (spec.extraTip == null ? "" : " " + spec.extraTip);
    }

    // ---------------------------------------------------------------- preview (screen hidden for a moment)

    private static Object previewScreen;
    private static int previewTicks;

    /** Remembers the screen to bring back and how long to wait. */
    public static void startPreview(Object screen, int ticks) {
        previewScreen = screen;
        previewTicks = ticks;
    }

    /** Called every client tick; returns the screen to reopen when the preview ends (else null). */
    public static Object tickPreview() {
        if (previewTicks <= 0) {
            return null;
        }
        if (--previewTicks > 0) {
            return null;
        }
        Object s = previewScreen;
        previewScreen = null;
        return s;
    }

    public static boolean previewing() {
        return previewTicks > 0;
    }
}
