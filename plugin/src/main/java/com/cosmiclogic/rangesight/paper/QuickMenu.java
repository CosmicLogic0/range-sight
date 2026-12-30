package com.cosmiclogic.rangesight.paper;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * /range menu (1.8.0): every range as a button in a chest menu, plus the player's four saved sets. Nothing can be
 * taken out of it. Every click does the same as a /range command ({@link #action}).
 */
final class QuickMenu implements Listener {

    static final int SIZE = 45;
    static final int CLOSE = 44;
    static final int PICK = 39;
    static final int EVERY_BLOCK = 41;
    static final int PREVIEW = 40;
    static final int SLICE = 38;
    static final int SLIME = 37;
    static final int PORTALS = 36;
    private static final int[] RANGES = {2, 3, 4, 5, 6, 11, 12, 13, 14, 15};
    private static final int FIRST_SET = 20;

    /** Marks our inventory (so clicks in it are ours). */
    static final class Holder implements InventoryHolder {
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final RangeSightPlugin plugin;

    QuickMenu(RangeSightPlugin plugin) {
        this.plugin = plugin;
    }

    void open(Player player) {
        Holder h = new Holder();
        h.inventory = Bukkit.createInventory(h, SIZE, "Range Sight");
        plugin.fillMenu(h.inventory, player);
        player.openInventory(h.inventory);
    }

    /** Puts every button in the menu. */
    static void fill(Inventory inv, PlayerPrefs p, Set<RangeType> on, boolean canGoBack) {
        inv.clear();
        for (RangeType t : RangeType.values()) {
            if (RangeSightPlugin.notOnThisVersion(t) != null) {
                continue; // this Minecraft version doesn't have it
            }
            boolean is = on.contains(t);
            List<String> lore = wrap(t.help);
            lore.add("");
            lore.add(ChatColor.YELLOW + "Click: " + (is ? "off" : "on"));
            lore.add(ChatColor.YELLOW + "Right-click: only this one");
            inv.setItem(RANGES[t.ordinal()], item(material(t), is, t.label + ": " + (is ? "ON" : "OFF"), lore));
        }
        for (int i = 0; i < PlayerPrefs.SETS; i++) {
            Set<RangeType> in = p.sets.get(i);
            List<String> lore = new ArrayList<>();
            for (RangeType t : in) {
                lore.add(ChatColor.GRAY + "- " + t.label);
            }
            lore.add(in.isEmpty() ? ChatColor.GRAY + "Empty" : ChatColor.YELLOW + "Click: show these ranges");
            lore.add(ChatColor.YELLOW + "Right-click: save the ranges that are on now here");
            inv.setItem(FIRST_SET + i, item(find("BOOK"), !in.isEmpty() && in.equals(on), "Set " + (i + 1), lore));
        }
        inv.setItem(24, item(find("ARROW"), false, "Next set", lines("Goes through your saved sets", "Also: /range next")));
        inv.setItem(29, item(find("LIME_DYE,INK_SACK"), false, "All on", lines("Every range on")));
        inv.setItem(30, item(find("GRAY_DYE,INK_SACK"), false, "All off", lines("Every range off")));
        inv.setItem(31, item(find("CLOCK,WATCH"), false, "Go back", lines(canGoBack ? "The ranges you had on before" : "Nothing to go back to yet")));
        inv.setItem(32, item(find("OAK_SIGN,SIGN"), p.actionbar, "Summary above hotbar: " + (p.actionbar ? "ON" : "OFF"),
                lines("What is near you, and how far")));
        inv.setItem(33, item(find("COMPARATOR,REDSTONE_COMPARATOR"), false, "Settings", lines("Colors, particles and more, in chat")));
        inv.setItem(PICK, item(find("ENDER_EYE,EYE_OF_ENDER"), p.picks.count(false) > 0, "Only the block you look at",
                lines("Shows the range of one block", "Right-click: hide that block", "Also: /range this")));
        inv.setItem(PREVIEW, item(find("BEACON"), p.preview, "Range before placing: " + (p.preview ? "ON" : "OFF"),
                lines("Hold a beacon, conduit, spawner,", "sculk or trial block to see it", "Right-click: remove planned blocks", "Also: /range plan")));
        inv.setItem(SLICE, item(find("GLASS_PANE,THIN_GLASS"), !p.slice.equals("off"), "Slice view: " + (p.slice.equals("off") ? "OFF"
                        : p.slice.equals("fixed") ? "Y " + p.sliceY : "ON"),
                lines("Round ranges cut at your height,", "exactly along the blocks in range", "Right-click: keep it at this height", "Also: /range slice")));
        inv.setItem(SLIME, item(find("SLIME_BLOCK"), p.slime, "Slime chunks: " + (p.slime ? p.slimeBest ? "ON, with the best spot" : "ON" : "OFF"),
                lines("Where slimes spawn below Y 40", "Right-click: the best place for a farm", "Only if this server allows it", "Also: /range slime")));
        inv.setItem(PORTALS, item(find("OBSIDIAN"), p.portals, "Nether portal links: " + (p.portals ? "ON" : "OFF"),
                lines("The matching spot for your portal", "in the other dimension", "Right-click: mark where you stand", "Also: /range portal")));
        inv.setItem(EVERY_BLOCK, item(find("GLASS"), false, "Every block again",
                lines("Shown alone: " + p.picks.count(false) + ", hidden: " + p.picks.count(true))));
        inv.setItem(CLOSE, item(find("BARRIER"), false, "Close", new ArrayList<>()));
    }

    /** What a click does, as the words of a /range command, or null for an empty slot. */
    static String action(int slot, boolean right, PlayerPrefs p) {
        for (RangeType t : RangeType.values()) {
            if (RANGES[t.ordinal()] == slot && RangeSightPlugin.notOnThisVersion(t) == null) {
                return (right ? "only " : "") + t.id;
            }
        }
        if (slot >= FIRST_SET && slot < FIRST_SET + PlayerPrefs.SETS) {
            return (right ? "save " : "use ") + (slot - FIRST_SET + 1);
        }
        switch (slot) {
            case 24: return "next";
            case 29: return "all";
            case 30: return "off";
            case 31: return "back";
            case 32: return "set actionbar " + (p.actionbar ? "off" : "on");
            case 33: return "settings";
            case PICK: return right ? "hide" : "this";
            case SLICE: return right ? "slice " + (p.slice.equals("fixed") ? "follow" : "here") : "slice";
            case PORTALS: return right ? "portal here" : "portal";
            case SLIME: return right ? "slime best" : "slime";
            case PREVIEW: return right ? "plan clear" : "set preview " + (p.preview ? "off" : "on");
            case EVERY_BLOCK: return "unhide";
            case CLOSE: return "close";
            default: return null;
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        event.setCancelled(true); // nothing moves in or out of the menu
        if (event.getWhoClicked() instanceof Player && event.getRawSlot() >= 0 && event.getRawSlot() < SIZE) {
            plugin.menuClick((Player) event.getWhoClicked(), event.getInventory(), event.getRawSlot(), event.isRightClick());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    // ---------------------------------------------------------------- items

    static Material material(RangeType t) {
        switch (t) {
            case BEACON: return find("BEACON");
            case CONDUIT: return find("CONDUIT");
            case SPAWNER: return find("SPAWNER,MOB_SPAWNER");
            case RAID: return find("CROSSBOW");
            case SCULK: return find("SCULK_SENSOR");
            case SPAWN_CHUNKS: return find("GRASS_BLOCK,GRASS");
            case TRIAL: return find("TRIAL_SPAWNER");
            case VILLAGE: return find("BELL");
            case MOB_SPAWN: return find("ROTTEN_FLESH");
            default: return find("SLIME_BALL");
        }
    }

    /** First material name that exists here (modern name first, then the 1.12 one); paper if none does. */
    static Material find(String names) {
        for (String n : names.split(",")) {
            Material m = Material.getMaterial(n);
            if (m != null) {
                return m;
            }
        }
        return Material.PAPER;
    }

    private static List<String> lines(String... text) {
        List<String> out = new ArrayList<>();
        for (String t : text) {
            out.add(ChatColor.GRAY + t);
        }
        return out;
    }

    /** Splits a long sentence into lines of about 40 letters. */
    static List<String> wrap(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + word.length() > 40) {
                out.add(ChatColor.GRAY + line.toString());
                line.setLength(0);
            }
            line.append(line.length() == 0 ? "" : " ").append(word);
        }
        out.add(ChatColor.GRAY + line.toString());
        return out;
    }

    private static ItemStack item(Material type, boolean selected, String name, List<String> lore) {
        ItemStack stack = new ItemStack(type);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.setDisplayName((selected ? ChatColor.GREEN : ChatColor.WHITE) + name);
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        if (selected) {
            Enchantment glint = glint();
            if (glint != null) {
                meta.addEnchant(glint, 1, true);
            }
        }
        stack.setItemMeta(meta);
        return stack;
    }

    /** An enchantment just for the shine (hidden): "unbreaking" on every version. */
    private static Enchantment glint() {
        for (String n : new String[]{"DURABILITY", "UNBREAKING"}) {
            try {
                Enchantment e = Enchantment.getByName(n);
                if (e != null) {
                    return e;
                }
            } catch (Throwable ignored) {
                // renamed on this version
            }
        }
        return null;
    }
}
