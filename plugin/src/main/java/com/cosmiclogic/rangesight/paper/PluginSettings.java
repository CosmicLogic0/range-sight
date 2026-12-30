package com.cosmiclogic.rangesight.paper;

import org.bukkit.Color;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;

/** Values from config.yml, clamped to safe ranges. Problems are collected so /range reload can show them. */
final class PluginSettings {

    int scanChunks = 4;
    int maxOutlines = 12;
    long rescanMs = 3000;
    boolean farParticles = true;
    /** What players may change in their own settings (/range settings), and the defaults for new players. */
    final PlayerPrefs.Limits limits = new PlayerPrefs.Limits();
    PlayerPrefs playerDefaults = new PlayerPrefs();
    final List<String> problems = new ArrayList<>();

    static PluginSettings from(FileConfiguration config) {
        PluginSettings s = new PluginSettings();
        s.scanChunks = clamp(config.getInt("scan-chunks", 4), 1, 8);
        s.maxOutlines = clamp(config.getInt("max-outlines", 12), 1, 40);
        s.rescanMs = clamp(config.getInt("rescan-seconds", 3), 1, 60) * 1000L;
        s.farParticles = config.getBoolean("far-particles", true);
        for (RangeType type : RangeType.values()) {
            String text = config.getString("colors." + type.id, null);
            Color color = RangeType.parseColor(text);
            if (text != null && color == null) {
                s.problems.add("colors." + type.id + ": '" + text + "' is not a #RRGGBB color, using the default");
            }
            type.color = color != null ? color : Color.fromRGB(type.defaultRgb);
        }
        // players: section (1.2.0). Missing keys = the 1.1.0 behavior; bad values = a warning + the default.
        PlayerPrefs.Limits l = s.limits;
        l.customColors = bool(config, "players.custom-colors", true, s.problems);
        l.fullShapes = bool(config, "players.full-shapes", true, s.problems);
        l.sounds = bool(config, "players.sounds", true, s.problems);
        l.portals = bool(config, "players.portal-links", true, s.problems);
        l.slimes = bool(config, "players.slime-chunks", false, s.problems);
        l.maxSize = number(config, "players.max-size", 2, 0.5, 4, s.problems);
        l.minSpacing = number(config, "players.min-spacing", 0.5, 0.25, 4, s.problems);
        l.minRefresh = (int) number(config, "players.min-refresh-ticks", 20, 10, 100, s.problems);
        l.maxRadius = (int) number(config, "players.max-radius", 256, 1, 256, s.problems);
        if (config.isList("players.particles")) {
            List<String> allowed = new ArrayList<>();
            for (String p : config.getStringList("players.particles")) {
                String id = p.trim().toLowerCase(java.util.Locale.ROOT);
                if (java.util.Arrays.asList(PlayerPrefs.PARTICLES).contains(id)) {
                    allowed.add(id);
                } else {
                    s.problems.add("players.particles: '" + p + "' is not a particle Range Sight knows (" + String.join(", ",
                            PlayerPrefs.PARTICLES) + "), skipped");
                }
            }
            if (!allowed.contains("dust")) {
                allowed.add(0, "dust"); // dust is the classic look and always allowed
            }
            l.particles = allowed;
        } else if (config.contains("players.particles")) {
            s.problems.add("players.particles: should be a list like [dust, end_rod]; allowing all");
        }
        if (config.isConfigurationSection("players.defaults")) {
            for (String key : config.getConfigurationSection("players.defaults").getKeys(false)) {
                l.defaults.put(key, String.valueOf(config.get("players.defaults." + key)));
            }
        }
        s.playerDefaults = PlayerPrefs.defaults(l, s.problems);
        return s;
    }

    private static boolean bool(FileConfiguration config, String key, boolean def, List<String> problems) {
        if (!config.contains(key)) {
            return def;
        }
        if (!config.isBoolean(key)) {
            problems.add(key + ": '" + config.get(key) + "' should be true or false; using " + def);
            return def;
        }
        return config.getBoolean(key);
    }

    private static double number(FileConfiguration config, String key, double def, double min, double max, List<String> problems) {
        if (!config.contains(key)) {
            return def;
        }
        Object v = config.get(key);
        if (!(v instanceof Number) || ((Number) v).doubleValue() < min || ((Number) v).doubleValue() > max) {
            problems.add(key + ": '" + v + "' should be a number from " + PlayerPrefs.trim(min) + " to " + PlayerPrefs.trim(max)
                    + "; using " + PlayerPrefs.trim(def));
            return def;
        }
        return ((Number) v).doubleValue();
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
