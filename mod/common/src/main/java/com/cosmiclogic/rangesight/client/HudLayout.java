package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Lays out the Range Sight HUD (the little panel listing your ranges) without drawing anything, so every Minecraft
 * version draws exactly the same thing with its own drawing calls. All numbers are in "HUD space": the caller
 * scales by {@link #scale(RangeConfig)} before drawing.
 */
public final class HudLayout {

    /** One thing to draw: a filled rectangle (text == null) or a line of text at x, y. */
    public static final class Op {
        public final int x1;
        public final int y1;
        public final int x2;
        public final int y2;
        public final String text;
        public final int argb;

        Op(int x1, int y1, int x2, int y2, String text, int argb) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.text = text;
            this.argb = argb;
        }

        public boolean isText() {
            return text != null;
        }
    }

    public static final String SQUARE = "■";
    private static final int PAD = 3;

    private HudLayout() {
    }

    private static RangeConfig fittedFor;
    private static int fittedFrom;
    private static float fitted;

    /**
     * The HUD's scale as last laid out by {@link #build}: the chosen size, made smaller when the panel would not fit
     * on the screen at that size (a big HUD on a small window). Call it right after build, on the same thread.
     */
    public static float scale(RangeConfig c) {
        if (c == fittedFor && c.hudScale == fittedFrom) {
            return fitted;
        }
        return c.hudScale / 100f;
    }

    /**
     * @param types      the range types this version has, in order
     * @param translate  language key (+ arguments) to text
     * @param width      text width in pixels
     * @param lineHeight font line height
     * @param guiWidth   screen width in GUI pixels (before the HUD's own scale)
     */
    public static List<Op> build(RangeConfig c, RangeStats stats, List<RangeType> types,
                                 Function<Object[], String> translate, ToIntFunction<String> width, int lineHeight,
                                 int guiWidth, int guiHeight) {
        List<Op> out = new ArrayList<>();
        if (c.hudEnabled) {
            out.addAll(panel(c, stats, types, translate, width, lineHeight, guiWidth, guiHeight));
        }
        String preview = c.previewText ? c.preview().text(translate) : null;
        if (preview != null) { // above the hotbar and the game's own messages, in the middle
            if (out.isEmpty()) {
                fittedFor = c;
                fittedFrom = c.hudScale;
                fitted = 1f;
            }
            float s = scale(c);
            out.add(new Op(Math.round((guiWidth / s - width.applyAsInt(preview)) / 2), Math.max(0, Math.round((guiHeight - 72) / s) - lineHeight - 4),
                    0, 0, preview, withAlpha(c.preview().color(), 255)));
        }
        return out;
    }

    /** Something to draw: the panel, or the line about a block that is about to be placed. */
    static boolean visible(RangeConfig c) {
        return c.hudEnabled || c.previewText && c.preview().searching() != null;
    }

    private static List<Op> panel(RangeConfig c, RangeStats stats, List<RangeType> types,
                                  Function<Object[], String> translate, ToIntFunction<String> width, int lineHeight,
                                  int guiWidth, int guiHeight) {
        List<Op> out = new ArrayList<>();
        int alpha = Math.round(255 * c.hudOpacity / 100f);
        int text = withAlpha(c.hudTextColor, alpha);
        int dim = withAlpha(0xFF808080, alpha);
        List<String> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (c.hudCompact) {
            // compact: one row of colored squares with counts; drawn as separate pieces so each keeps its color
            List<Op> pieces = new ArrayList<>();
            int x = 0;
            for (RangeType t : types) {
                boolean on = c.isEnabled(t);
                if (!on && !c.hudOffTypes) {
                    continue;
                }
                String piece = SQUARE + (on ? (stats.inside(t) ? "✔" : String.valueOf(stats.count(t))) : "-") + " ";
                pieces.add(new Op(x, 0, 0, 0, piece, on ? withAlpha(c.color(t), alpha) : dim));
                x += width.applyAsInt(piece);
            }
            if (pieces.isEmpty()) {
                return out;
            }
            return place(c, pieces, x, lineHeight, guiWidth, guiHeight, alpha);
        }
        if (c.hudTitle) {
            lines.add(translate.apply(new Object[]{"rangesight.hud.title"}));
            colors.add(text);
        }
        for (RangeType t : types) {
            boolean on = c.isEnabled(t);
            if (!on && !c.hudOffTypes) {
                continue;
            }
            StringBuilder line = new StringBuilder(SQUARE).append(' ').append(translate.apply(new Object[]{t.labelKey()}));
            if (!on) {
                line.append(": ").append(translate.apply(new Object[]{"options.off"}));
            } else {
                if (c.hudCounts) {
                    line.append(": ").append(stats.count(t));
                }
                if (c.hudNearest) {
                    if (stats.inside(t)) {
                        line.append("  ").append(translate.apply(new Object[]{"rangesight.hud.inside"}));
                    } else if (stats.nearest(t) >= 0) {
                        line.append("  ").append(translate.apply(new Object[]{"rangesight.hud.nearest", (int) Math.round(stats.nearest(t))}));
                    }
                }
            }
            lines.add(line.toString());
            colors.add(on ? withAlpha(c.color(t), alpha) : dim);
        }
        for (boolean hidden : new boolean[]{false, true}) { // picked blocks (1.9.0): why some ranges are missing
            int picked = c.picks().count(hidden);
            if (picked > 0) {
                lines.add(translate.apply(new Object[]{hidden ? "rangesight.hud.hidden" : "rangesight.hud.only", picked}));
                colors.add(text);
            }
        }
        if (c.preview().plans() > 0) {
            lines.add(translate.apply(new Object[]{"rangesight.hud.planned", c.preview().plans()}));
            colors.add(text);
        }
        Object[] slice = c.slice().text(c);
        if (slice != null) {
            lines.add(translate.apply(slice));
            colors.add(text);
        }
        List<Object[]> tools = new ArrayList<>(c.slimes().text(c));
        int slimes = tools.size();
        tools.addAll(c.portals().text(c));
        for (int i = 0; i < tools.size(); i++) {
            Object[] line = tools.get(i);
            Object last = line[line.length - 1];
            if (line.length > 1 && last instanceof String) { // the direction is a word too
                line[line.length - 1] = translate.apply(new Object[]{last});
            }
            lines.add(SQUARE + " " + translate.apply(line));
            colors.add(withAlpha(i < slimes ? c.slimeColor : c.portalsColor, alpha));
        }
        if (lines.isEmpty() || lines.size() == 1 && c.hudTitle) {
            lines.add(translate.apply(new Object[]{"rangesight.hud.none"}));
            colors.add(dim);
        }
        int w = 0;
        for (String l : lines) {
            w = Math.max(w, width.applyAsInt(l));
        }
        List<Op> pieces = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            pieces.add(new Op(0, i * (lineHeight + 1), 0, 0, lines.get(i), colors.get(i)));
        }
        return place(c, pieces, w, lines.size() * (lineHeight + 1) - 1, guiWidth, guiHeight, alpha);
    }

    /** Moves the text pieces into the chosen corner (+ offset) and puts the background behind them. */
    private static List<Op> place(RangeConfig c, List<Op> pieces, int w, int h, int guiWidth, int guiHeight, int alpha) {
        int boxW = w + 2 * PAD;
        int boxH = h + 2 * PAD;
        float s = c.hudScale / 100f;
        float fit = Math.min(guiWidth / (float) boxW, guiHeight / (float) boxH);
        if (s > fit) {
            s = Math.max(0.25f, fit);   // shrink to fit the screen instead of hanging off it
        }
        fittedFor = c;
        fittedFrom = c.hudScale;
        fitted = s;
        int areaW = Math.round(guiWidth / s);
        int areaH = Math.round(guiHeight / s);
        int ox = Math.round(c.hudOffsetX / s);
        int oy = Math.round(c.hudOffsetY / s);
        boolean right = c.hudCorner.endsWith("right");
        boolean bottom = c.hudCorner.startsWith("bottom");
        int left = right ? areaW - ox - boxW : ox;
        int top = bottom ? areaH - oy - boxH : oy;
        // never off screen, whatever the offset
        left = Math.max(0, Math.min(areaW - boxW, left));
        top = Math.max(0, Math.min(areaH - boxH, top));
        List<Op> out = new ArrayList<>();
        if (c.hudBackground) {
            int bgAlpha = Math.round(0x90 * alpha / 255f);
            out.add(new Op(left, top, left + boxW, top + boxH, null, withAlpha(c.hudBackgroundColor, bgAlpha)));
        }
        for (Op p : pieces) {
            out.add(new Op(left + PAD + p.x1, top + PAD + p.y1, 0, 0, p.text, p.argb));
        }
        return out;
    }

    static int withAlpha(int argb, int alpha) {
        return Math.max(4, Math.min(255, alpha)) << 24 | argb & 0xFFFFFF;
    }
}
