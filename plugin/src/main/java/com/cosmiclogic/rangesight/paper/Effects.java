package com.cosmiclogic.rangesight.paper;

import com.cosmiclogic.logiclib.paper.LogicParticles;
import com.cosmiclogic.logiclib.paper.LogicVersion;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Particles, sounds and the action-bar line for one player, on every Paper version from 1.12.2 to 26.x.
 *
 * <p>Dust at size 1 goes through LogicLib (long-distance particles, visible past 32 blocks). Other particle types and
 * dust sizes are spawned here as normal particles (visible within 32 blocks) until LogicLib can do them too
 * (Library Request LR-018). Temporary: replace with LR-018 when it is ready.
 */
final class Effects {

    private static Method actionBarString;
    private static boolean actionBarLooked;

    private Effects() {
    }

    /** One outline point in the player's chosen style. */
    static void point(Player player, double x, double y, double z, int rgb, PlayerPrefs prefs, boolean far) {
        if (prefs.particle.equals("dust") && (prefs.size == 1.0 || !LogicVersion.current().isAtLeast(1, 13, 0))) {
            LogicParticles.point(player, x, y, z, Color.fromRGB(rgb & 0xFFFFFF), far);
            return;
        }
        try {
            if (prefs.particle.equals("dust")) {
                SizedDust.spawn(player, x, y, z, rgb, (float) prefs.size);
            } else {
                Particle p = resolve(prefs.particle);
                if (p != null) {
                    player.spawnParticle(p, x, y, z, 1, 0, 0, 0, 0);
                }
            }
        } catch (Throwable ignored) {
            // never break drawing over one particle
        }
    }

    /** The server's particle for a Range Sight particle name (names changed in 1.20.5), or null. */
    static Particle resolve(String id) {
        switch (id) {
            case "dust": return find("DUST", "REDSTONE");
            case "end_rod": return find("END_ROD");
            case "flame": return find("FLAME");
            case "happy_villager": return find("HAPPY_VILLAGER", "VILLAGER_HAPPY");
            case "crit": return find("CRIT", "CRIT_MAGIC");
            default: return null;
        }
    }

    private static Particle find(String... names) {
        for (String name : names) {
            for (Particle p : Particle.values()) {
                if (p.name().equals(name)) {
                    return p;
                }
            }
        }
        return null;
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

    /** 1.13+ dust with a size (only loaded there: Particle.DustOptions doesn't exist on 1.12). */
    static final class SizedDust {
        private SizedDust() {
        }

        static void spawn(Player player, double x, double y, double z, int rgb, float size) {
            Particle dust = resolve("dust");
            if (dust != null) {
                player.spawnParticle(dust, x, y, z, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(rgb & 0xFFFFFF), size));
            }
        }
    }
}
