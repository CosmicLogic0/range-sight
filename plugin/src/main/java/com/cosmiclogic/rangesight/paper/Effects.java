package com.cosmiclogic.rangesight.paper;

import com.cosmiclogic.logiclib.paper.LogicParticles;
import com.cosmiclogic.logiclib.paper.LogicVersion;
import org.bukkit.Color;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Particles, sounds and the action-bar line for one player, on every Paper version from 1.12.2 to 26.x.
 * Every particle type and size is drawn by LogicLib, so all of them can be seen from more than 32 blocks away.
 */
final class Effects {

    private static Method actionBarString;
    private static boolean actionBarLooked;

    private Effects() {
    }

    /** One outline point in the player's chosen style. */
    static void point(Player player, double x, double y, double z, int rgb, PlayerPrefs prefs, boolean far) {
        LogicParticles.point(player, prefs.particle, x, y, z, Color.fromRGB(rgb & 0xFFFFFF), prefs.size, far);
    }

    /** The UI click (by sound name, which works on every version). */
    static void click(Player player, boolean on, PlayerPrefs prefs) {
        if (!prefs.sounds || prefs.volume <= 0) {
            return;
        }
        try {
            player.playSound(player.getLocation(), "minecraft:ui.button.click", prefs.volume / 100f * 0.25f, on ? 1.2f : 0.8f);
        } catch (Throwable ignored) {
            // no sound on this version
        }
    }

    /** A line above the hotbar (Paper's sendActionBar, else Spigot's chat API). Returns false if neither exists. */
    static boolean actionBar(Player player, String legacyText) {
        if (!actionBarLooked) {
            actionBarLooked = true;
            try {
                actionBarString = player.getClass().getMethod("sendActionBar", String.class);
            } catch (Throwable ignored) {
                actionBarString = null;
            }
        }
        try {
            if (actionBarString != null) {
                actionBarString.invoke(player, legacyText);
                return true;
            }
            Object spigot = player.getClass().getMethod("spigot").invoke(player);
            Class<?> type = Class.forName("net.md_5.bungee.api.ChatMessageType");
            Class<?> base = Class.forName("net.md_5.bungee.api.chat.BaseComponent");
            Object bar = type.getField("ACTION_BAR").get(null);
            Object parts = Class.forName("net.md_5.bungee.api.chat.TextComponent").getMethod("fromLegacyText", String.class)
                    .invoke(null, legacyText);
            spigot.getClass().getMethod("sendMessage", type, java.lang.reflect.Array.newInstance(base, 0).getClass())
                    .invoke(spigot, bar, parts);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** §x§R§R§G§G§B§B hex color on 1.16+, else the nearest of the 16 chat colors. */
    static String legacyColor(int rgb) {
        if (LogicVersion.current().isAtLeast(1, 16, 0)) {
            StringBuilder sb = new StringBuilder("§x");
            for (char c : String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF).toCharArray()) {
                sb.append('§').append(Character.toLowerCase(c));
            }
            return sb.toString();
        }
        return "§" + nearestCode(rgb);
    }

    static char nearestCode(int rgb) {
        int[] codes = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
                0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
        String names = "0123456789abcdef";
        long best = Long.MAX_VALUE;
        char out = 'f';
        for (int i = 0; i < codes.length; i++) {
            long dr = (rgb >> 16 & 255) - (codes[i] >> 16 & 255);
            long dg = (rgb >> 8 & 255) - (codes[i] >> 8 & 255);
            long db = (rgb & 255) - (codes[i] & 255);
            long d = dr * dr + dg * dg + db * db;
            if (d < best) {
                best = d;
                out = names.charAt(i);
            }
        }
        return out;
    }
}
