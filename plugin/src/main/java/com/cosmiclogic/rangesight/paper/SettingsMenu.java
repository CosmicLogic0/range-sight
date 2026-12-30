package com.cosmiclogic.rangesight.paper;

import com.cosmiclogic.logiclib.paper.LogicVersion;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /range settings: a clickable menu in chat. Every [button] runs a /range command, so the menu works the same as typing
 * the commands, and the menu shows itself again after each change. Sent with the vanilla /tellraw command, which
 * exists on every version; the click format changed in 1.21.5, so both are built.
 */
final class SettingsMenu {

    /** Commands run by clicks start with this (the player's own /range label isn't known to the menu). */
    static final String CMD = "/range ";

    private SettingsMenu() {
    }

    /** One line of the menu: pieces of text, some clickable. */
    static final class Line {
        final List<String> parts = new ArrayList<>();

        Line text(String text, int rgb) {
            parts.add(piece(text, rgb, null, null, null));
            return this;
        }

        Line button(String text, int rgb, String command, String hover) {
            parts.add(piece("[" + text + "]", rgb, command, null, hover));
            return this;
        }

        /** A button that puts a command in the chat box for the player to finish (e.g. a #RRGGBB color). */
        Line suggest(String text, int rgb, String command, String hover) {
            parts.add(piece("[" + text + "]", rgb, null, command, hover));
            return this;
        }

        String json() {
            return "[\"\"," + String.join(",", parts) + "]";
        }
    }

    static List<Line> build(PlayerPrefs p, PlayerPrefs.Limits limits, boolean resetArmed) {
        List<Line> lines = new ArrayList<>();
        final int gray = 0xAAAAAA;
        final int white = 0xFFFFFF;
        final int aqua = 0x55FFFF;
        final int green = 0x55FF55;
        lines.add(new Line().text("Range Sight settings ", aqua).text("(only for you; click to change)", gray));
        Line presets = new Line().text("Colors: ", gray);
        for (String preset : PlayerPrefs.PRESETS) {
            if (preset.equals("custom")) {
                continue;
            }
            boolean on = p.preset.equals(preset);
            presets.button(label(preset), on ? green : white, CMD + "set preset " + preset,
                    on ? "Using this color set" : "Use the " + label(preset) + " colors");
        }
        if (p.preset.equals("custom")) {
            presets.text(" (custom)", green);
        }
        lines.add(presets);
        Line row = new Line();
        int n = 0;
        for (RangeType t : RangeType.values()) {
            int c = p.color(t);
            row.text("■ ", c);
            if (limits.customColors) {
                row.suggest(PlayerPrefs.hex(c), c, CMD + "set color." + t.id + " #", "Type a #RRGGBB color for " + t.label);
            } else {
                row.text(t.id, c);
            }
            row.text(" ", white);
            if (++n % 4 == 0) {
                lines.add(row);
                row = new Line();
            }
        }
        if (n % 4 != 0) {
            lines.add(row);
        }
        for (PlayerPrefs.Setting s : PlayerPrefs.SETTINGS) {
            if (s.key.equals("preset")) {
                continue;
            }
            Line line = new Line().text(name(s.key) + ": ", gray).text(display(p, s) + " ", white);
            if (s.kind == PlayerPrefs.Kind.BOOL) {
                boolean on = p.get(s.key).equals("true");
                line.button(on ? "turn off" : "turn on", on ? 0xFF5555 : green, CMD + "set " + s.key + (on ? " off" : " on"), s.help);
            } else {
                line.button("<", white, CMD + "next " + s.key + " -1", s.help);
                line.text(" ", white);
                line.button(">", white, CMD + "next " + s.key + " 1", s.help);
            }
            lines.add(line);
        }
        lines.add(new Line().button(resetArmed ? "Click again to reset" : "Reset to defaults", resetArmed ? 0xFF5555 : 0xFFAA00,
                CMD + (resetArmed ? "reset confirm" : "reset"), "Puts all your settings back to the server's defaults")
                .text(" ", white).button("Close", gray, CMD + "list", "Show your ranges"));
        return lines;
    }

    /** Sends the menu with /tellraw (no output on the console). */
    static void send(Player player, PlayerPrefs p, PlayerPrefs.Limits limits, boolean resetArmed) {
        for (Line line : build(p, limits, resetArmed)) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tellraw " + player.getName() + " " + line.json());
        }
    }

    static String display(PlayerPrefs p, PlayerPrefs.Setting s) {
        String v = p.get(s.key);
        switch (s.key) {
            case "refresh":
                return v + " ticks";
            case "nearest":
                return v.equals("0") ? "all" : v;
            case "volume":
                return v + "%";
            case "size":
            case "spacing":
                return v;
            default:
                return s.kind == PlayerPrefs.Kind.BOOL ? (v.equals("true") ? "on" : "off") : label(v);
        }
    }

    static String name(String key) {
        switch (key) {
            case "particle": return "Particle";
            case "size": return "Dust size";
            case "spacing": return "Spacing";
            case "refresh": return "Redraw every";
            case "shape": return "Shape";
            case "radius": return "Your own range";
            case "area": return "Your own range is a";
            case "height": return "Its height (0 = same as size)";
            case "middle": return "Its middle is a";
            case "follow": return "It moves with you";
            case "preview": return "Range before placing";
            case "levels": return "Levels of a new beacon";
            case "others": return "With the others nearby";
            case "slice": return "Slice view";
            case "slicey": return "Fixed slice at Y";
            case "layers": return "More slices above and below";
            case "gap": return "Blocks between those";
            case "portals": return "Nether portal links";
            case "portalarea": return "Portal search area";
            case "slime": return "Slime chunks";
            case "slimeradius": return "Chunks around you";
            case "slimebest": return "Best slime farm spot";
            case "slimefarm": return "Chunks wide";
            case "remember": return "Remember after restart";
            case "nearest": return "Nearest of each";
            case "actionbar": return "Summary above hotbar";
            case "compact": return "Short summary";
            case "messages": return "Chat messages";
            case "sounds": return "Sounds";
            case "volume": return "Volume";
            default: return key;
        }
    }

    static String label(String value) {
        switch (value) {
            case "colorblind": return "Color-blind friendly";
            case "high_contrast": return "High contrast";
            case "happy_villager": return "Green sparkles";
            case "end_rod": return "End rod";
            case "ring": return "Ring at your height";
            case "full": return "Full shapes";
            case "circle": return "Flat circle";
            case "blocks": return "Block circle";
            case "cube": return "Box";
            case "follow": return "At your height";
            case "fixed": return "Fixed";
            default: return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
        }
    }

    // ---------------------------------------------------------------- JSON text pieces

    static String piece(String text, int rgb, String run, String suggest, String hover) {
        boolean modern = LogicVersion.current().isAtLeast(1, 21, 5);
        StringBuilder sb = new StringBuilder("{\"text\":").append(quote(text)).append(",\"color\":").append(quote(color(rgb)));
        if (run != null) {
            sb.append(modern ? ",\"click_event\":{\"action\":\"run_command\",\"command\":" : ",\"clickEvent\":{\"action\":\"run_command\",\"value\":")
                    .append(quote(run)).append('}');
        }
        if (suggest != null) {
            sb.append(modern ? ",\"click_event\":{\"action\":\"suggest_command\",\"command\":"
                    : ",\"clickEvent\":{\"action\":\"suggest_command\",\"value\":").append(quote(suggest)).append('}');
        }
        if (hover != null) {
            sb.append(modern ? ",\"hover_event\":{\"action\":\"show_text\",\"value\":" : ",\"hoverEvent\":{\"action\":\"show_text\",\"value\":")
                    .append(quote(hover)).append('}');
        }
        return sb.append('}').toString();
    }

    /** "#RRGGBB" on 1.16+, else the nearest named chat color. */
    static String color(int rgb) {
        if (LogicVersion.current().isAtLeast(1, 16, 0)) {
            return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
        }
        String[] names = {"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray",
                "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white"};
        return names["0123456789abcdef".indexOf(Effects.nearestCode(rgb))];
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c < 0x20 || c > 0x7E) {
                sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.append('"').toString();
    }
}
