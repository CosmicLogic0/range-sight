package com.cosmiclogic.rangesight.paper;

import com.cosmiclogic.logiclib.paper.LogicConfigs;
import com.cosmiclogic.logiclib.paper.LogicParticles;
import com.cosmiclogic.logiclib.paper.LogicText;
import com.cosmiclogic.logiclib.paper.LogicVersion;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Range Sight for Paper: /range shows game ranges as particle outlines that only that player sees. */
public final class RangeSightPlugin extends JavaPlugin implements Listener {

    static final String PREFIX = "&8[&bRange Sight&8]";
    private static final String[] WORDS = {"all", "off", "list", "help", "menu", "only", "back", "save", "use", "next", "this", "hide", "unhide", "plan", "slice", "slime", "portal", "settings", "set", "reset", "reload"};

    /** Each player's chosen ranges. Kept when they log out; saved in their file for after a restart. */
    private final Map<UUID, Set<RangeType>> shown = new HashMap<>();
    /** Where each player switched on the mob spawning distances (1.6.0). */
    private final Map<UUID, Spot> spots = new HashMap<>();
    /** Where each player put their own range (1.7.0). */
    private final Map<UUID, Spot> ownSpots = new HashMap<>();
    /** What each player had on before all, off, only or a set, for /range back (1.8.0). */
    private final Map<UUID, Set<RangeType>> before = new HashMap<>();
    /** Blocks each player plans to place (1.10.0), until they log out. */
    private final Map<UUID, List<Preview.Spot>> plans = new HashMap<>();
    private final Map<UUID, Look> looks = new HashMap<>();
    private final QuickMenu menu = new QuickMenu(this);
    private RangeDrawer drawer;
    private PluginSettings settings = new PluginSettings();
    private PrefsStore prefs;
    /** Ticks since each player's outlines were last drawn (their own redraw speed). */
    private final Map<UUID, Integer> sinceDraw = new HashMap<>();
    /** Players who clicked "Reset to defaults" once (the second click resets). */
    private final Set<UUID> resetArmed = new java.util.HashSet<>();
    private boolean warnedActionBar;

    @Override
    public void onEnable() {
        if (!logicLibIsNewEnough()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        drawer = new RangeDrawer(this);
        prefs = new PrefsStore(getDataFolder(), getLogger());
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(menu, this);
        for (Player player : Bukkit.getOnlinePlayers()) {
            ranges(player.getUniqueId()); // after /reload
        }
        // Each player's outlines are redrawn at their own speed (every 20 ticks by default); checked every 10 ticks.
        Bukkit.getScheduler().runTaskTimer(this, this::drawAll, 20L, 10L);
        getLogger().info("Range Sight " + getDescription().getVersion() + " enabled on Minecraft " + LogicVersion.current()
                + " (long-distance particles " + (settings.farParticles && LogicParticles.farSupported() ? "on" : "off") + ")");
    }

    /** Range Sight 1.6.0 needs LogicLib Plugin 0.3.0+ (its particle types and sizes). Says so clearly if not. */
    private boolean logicLibIsNewEnough() {
        Plugin lib = getServer().getPluginManager().getPlugin("LogicLib");
        String have = lib == null ? null : lib.getDescription().getVersion();
        if (have != null && LibVersion.atLeast(have, LibVersion.NEEDED)) {
            return true;
        }
        getLogger().severe("Range Sight needs LogicLib Plugin " + LibVersion.NEEDED + " or newer, but this server has "
                + (have == null ? "no LogicLib" : "LogicLib " + have) + ". Download the latest LogicLib Plugin from "
                + "https://www.curseforge.com/minecraft/bukkit-plugins/logiclib-plugin and restart. Range Sight is turned off until then.");
        return false;
    }

    private void loadSettings() {
        settings = PluginSettings.from(LogicConfigs.load(this));
        for (String problem : settings.problems) {
            getLogger().warning(problem);
        }
        drawer.settings(settings);
        if (prefs != null) {
            prefs.clear(); // re-read with the new limits; values over the limits fall back to the server default
            for (Player player : Bukkit.getOnlinePlayers()) {
                PlayerPrefs p = prefs.get(player.getUniqueId(), settings);
                List<String> changed = p.fitTo(settings.limits, settings.playerDefaults);
                if (!changed.isEmpty()) {
                    prefs.save(player.getUniqueId(), p, settings);
                    LogicText.send(player, PREFIX, "&eThe server's new limits changed your settings: &f" + String.join(", ", changed));
                }
            }
        }
    }

    @Override
    public void onDisable() {
        shown.clear();
        spots.clear();
        ownSpots.clear();
        before.clear();
        for (Player player : Bukkit.getOnlinePlayers()) { // nothing could stop items from being taken out of it anymore
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof QuickMenu.Holder) {
                player.closeInventory();
            }
        }
    }

    /** The player's ranges; the first time since the server started, the ones they had on before. */
    private Set<RangeType> ranges(UUID id) {
        return shown.computeIfAbsent(id, x -> {
            Set<RangeType> on = EnumSet.noneOf(RangeType.class);
            PlayerPrefs p = prefs.get(x, settings);
            on.addAll(p.shown);
            if (p.spot != null) {
                spots.put(x, p.spot);
            }
            if (p.customSpot != null) {
                ownSpots.put(x, p.customSpot);
            }
            return on;
        });
    }

    /** Saves which ranges are on, so they come back after a restart. */
    private void rememberRanges(Player player, PlayerPrefs p, Set<RangeType> types) {
        UUID id = player.getUniqueId();
        if (!types.contains(RangeType.MOB_SPAWN)) {
            spots.remove(id); // the next time it's switched on, a new spot is picked
        } else if (!spots.containsKey(id)) {
            org.bukkit.Location at = player.getLocation();
            spots.put(id, new Spot(player.getWorld().getName(), at.getX(), at.getY(), at.getZ()));
        }
        p.spot = spots.get(id);
        if (!types.contains(RangeType.CUSTOM)) {
            ownSpots.remove(id);
        } else if (!ownSpots.containsKey(id)) {
            org.bukkit.Location at = player.getLocation();
            ownSpots.put(id, Spot.block(player.getWorld().getName(), at.getX(), at.getY(), at.getZ()));
        }
        p.customSpot = ownSpots.get(id);
        p.remember(types);
        prefs.save(id, p, settings);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ranges(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        drawer.forget(id);
        prefs.unload(id);
        sinceDraw.remove(id);
        resetArmed.remove(id);
        before.remove(id);
        plans.remove(id);
        portals.remove(id);
        throughPortal.remove(id);
        looks.remove(id);
    }

    // ---------------------------------------------------------------- nether portals (1.13.0)

    /** The portal each player walked through last, or the place they marked. Not saved. */
    private final java.util.Map<UUID, PortalSpot> portals = new java.util.HashMap<>();
    /** Players who just walked through a portal: how far off it is gets said once they are there. */
    private final Set<UUID> throughPortal = new java.util.HashSet<>();

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void onPortal(org.bukkit.event.player.PlayerPortalEvent event) {
        org.bukkit.Location from = event.getFrom();
        org.bukkit.Location to = event.getTo();
        if (event.getCause() != org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.NETHER_PORTAL || to == null || to.getWorld() == null
                || from.getWorld() == null || !linked(from.getWorld(), to.getWorld())) {
            return;
        }
        UUID id = event.getPlayer().getUniqueId();
        portals.put(id, new PortalSpot(from.getWorld().getName(), to.getWorld().getName(), nether(from.getWorld()), from.getX(), from.getBlockY(), from.getZ()));
        throughPortal.add(id);
    }

    @EventHandler
    public void onOtherWorld(org.bukkit.event.player.PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (!throughPortal.remove(player.getUniqueId())) {
            return;
        }
        PlayerPrefs p = prefs.get(player.getUniqueId(), settings);
        PortalSpot spot = portals.get(player.getUniqueId());
        if (p.portals && settings.limits.portals && spot != null && spot.other.equals(player.getWorld().getName())) {
            org.bukkit.Location at = player.getLocation();
            tell(player, p, spot.arrived(at.getX(), at.getZ()));
        }
    }

    private static boolean nether(org.bukkit.World world) {
        return world.getEnvironment() == org.bukkit.World.Environment.NETHER;
    }

    private static boolean linked(org.bukkit.World a, org.bukkit.World b) {
        return nether(a) != nether(b) && (nether(a) ? b : a).getEnvironment() == org.bukkit.World.Environment.NORMAL;
    }

    /** The portal whose matching spot is in this player's world, or null. */
    private PortalSpot portalHere(Player player, PlayerPrefs p) {
        PortalSpot spot = p.portals && settings.limits.portals ? portals.get(player.getUniqueId()) : null;
        return spot != null && player.getWorld().getName().equals(spot.other) ? spot : null;
    }

    /**
     * /range portal (1.13.0): portal links on or off; "here" marks the place of a portal, "off" and "clear" do what they say.
     * Returns what to tell the player; "&c..." if it didn't work.
     */
    String portal(Player player, PlayerPrefs mine, String how) {
        if (!settings.limits.portals) {
            return "&cThis server doesn't show portal links.";
        }
        String word = how == null ? "" : how.toLowerCase(java.util.Locale.ROOT);
        if (!word.isEmpty() && !word.equals("here") && !word.equals("off") && !word.equals("clear")) {
            return "&cUse &f/range portal&c, &f/range portal here&c, &f/range portal clear &cor &f/range portal off&c.";
        }
        org.bukkit.World world = player.getWorld();
        org.bukkit.Location at = player.getLocation();
        boolean nether = nether(world);
        boolean links = nether || world.getEnvironment() == org.bukkit.World.Environment.NORMAL;
        UUID id = player.getUniqueId();
        if (word.equals("here")) {
            if (!links) {
                return "&cOnly portals in the Overworld and the Nether link to each other.";
            }
            String other = PortalSpot.partner(world.getName(), nether);
            mine.portals = true;
            portals.put(id, new PortalSpot(world.getName(), other == null ? "" : other, nether, at.getX(), at.getBlockY(), at.getZ()));
        } else if (word.equals("clear")) {
            boolean had = portals.remove(id) != null;
            sinceDraw.remove(id);
            return had ? "&7The marked portal is gone." : "&7No portal is marked. &f/range portal here &7marks the place where you stand.";
        } else {
            mine.portals = word.isEmpty() && !mine.portals;
        }
        prefs.save(id, mine, settings);
        sinceDraw.remove(id);
        Effects.click(player, mine.portals, mine);
        if (!mine.portals) {
            return "&7Portal links &coff&7.";
        }
        if (word.equals("here")) {
            PortalSpot spot = portals.get(id);
            return "&7Portal marked. Its match " + (nether ? "in the Overworld" : "in the Nether") + ": X &a" + spot.matchX() + "&7, Y &a" + spot.matchY()
                    + "&7, Z &a" + spot.matchZ() + "&7. The game takes the nearest portal within &a" + spot.reach(RangeDrawer.oldPortals())
                    + " blocks &7of it. Go there and the spot is shown.";
        }
        PortalSpot here = portalHere(player, mine);
        return "&7Portal links &aon&7. " + (!links ? "Only the Overworld and the Nether have them." : "&a" + PortalSpot.coordinates(nether, at.getX(), at.getZ()) + "&7. "
                + (here != null ? "&a" + here.way(at.getX(), at.getZ()) + "&7." : "Walk through a portal, or mark a place with &f/range portal here&7."));
    }

    private void drawAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Set<RangeType> types = shown.get(player.getUniqueId());
            boolean previewing = drawPreview(player, types);
            if (types == null) {
                continue;
            }
            PlayerPrefs p = prefs.get(player.getUniqueId(), settings);
            SlimeSpots slimes = p.slime && mayShowSlimes(player) ? drawer.slimes(player.getWorld()) : null;
            boolean any = !p.picks.types(types, player.getWorld().getName()).isEmpty();
            PortalSpot portal = portalHere(player, p);
            boolean coordinates = p.portals && settings.limits.portals && p.actionbar
                    && player.getWorld().getEnvironment() != org.bukkit.World.Environment.THE_END;
            if (!any && slimes == null && portal == null && !coordinates) {
                continue;
            }
            int since = sinceDraw.getOrDefault(player.getUniqueId(), Integer.MAX_VALUE / 2) + 10;
            if (since < p.refresh) {
                sinceDraw.put(player.getUniqueId(), since);
                continue;
            }
            sinceDraw.put(player.getUniqueId(), 0);
            if (types.contains(RangeType.MOB_SPAWN) && !spots.containsKey(player.getUniqueId())
                    || types.contains(RangeType.CUSTOM) && !ownSpots.containsKey(player.getUniqueId())) {
                rememberRanges(player, p, types); // the saved spot was missing or bad
            }
            Spot spot = spots.get(player.getUniqueId());
            Spot own = ownSpot(player, p);
            if (any) {
                drawer.draw(player, types, p, spot, own);
            }
            if (slimes != null) {
                drawer.drawSlimes(player, slimes, p);
            }
            if (portal != null) {
                drawer.drawPortal(player, portal, p);
            }
            if (p.actionbar && !previewing) {
                String line = any ? drawer.summary(player, types, p, spot, own) : null;
                if (slimes != null) {
                    line = (line == null ? "" : line + "§7  ") + "§a" + drawer.slimeText(player, slimes, p);
                }
                if (coordinates) {
                    org.bukkit.Location at = player.getLocation();
                    line = (line == null ? "" : line + "§7  ") + "§d" + (portal != null ? portal.way(at.getX(), at.getZ())
                            : PortalSpot.coordinates(nether(player.getWorld()), at.getX(), at.getZ()));
                }
                if (line != null && !Effects.actionBar(player, line) && !warnedActionBar) {
                    warnedActionBar = true;
                    getLogger().warning("This server can't show text above the hotbar; the Range Sight summary is off here.");
                }
            }
        }
    }

    /** What was drawn last for the block in a player's hand. */
    private static final class Look {
        Preview.Spot spot;
        long scanned;
        List<RangeDrawer.Source> others = new ArrayList<>();
        int since;
    }

    /**
     * The block in the player's hand where they would place it, and their planned blocks (1.10.0). Costs nothing for
     * players who hold something else. True if the line above the hotbar is about that block.
     */
    private boolean drawPreview(Player player, Set<RangeType> on) {
        UUID id = player.getUniqueId();
        PlayerPrefs p = prefs.get(id, settings);
        Preview.Spot now = p.preview && player.hasPermission("rangesight.use") ? Preview.held(player, p.levels) : null;
        List<Preview.Spot> mine = plans.getOrDefault(id, java.util.Collections.emptyList());
        if (!mine.isEmpty()) {
            Preview.dropBuilt(mine, player.getWorld());
        }
        if (now == null && mine.isEmpty()) {
            looks.remove(id);
            return false;
        }
        Look look = looks.computeIfAbsent(id, x -> new Look());
        boolean moved = now == null ? look.spot != null : !now.at(look.spot);
        long time = System.currentTimeMillis();
        if (now == null || !p.others) {
            look.others = new ArrayList<>();
            look.scanned = 0;
        } else if (look.spot == null || look.spot.type != now.type || time - look.scanned > settings.rescanMs) {
            look.others = drawer.findSources(player.getWorld(), player.getLocation(), false, EnumSet.of(now.type), 0);
            look.scanned = time;
        }
        look.spot = now;
        List<RangeDrawer.Source> around = new ArrayList<>(look.others);
        for (Preview.Spot plan : mine) {
            if (plan.world.equals(player.getWorld().getName()) && !plan.at(now)) {
                around.addAll(plan.sources);
            }
        }
        look.since += 10;
        if (moved || look.since >= p.refresh) {
            look.since = 0;
            List<RangeDrawer.Source> all = new ArrayList<>();
            if (now != null) {
                all.addAll(now.sources); // first, so it is never what the particle limit leaves out
            }
            for (RangeDrawer.Source s : around) {
                if (now == null || on == null || !on.contains(now.type) || !look.others.contains(s)) { // not twice
                    all.add(s);
                }
            }
            drawer.drawPreview(player, all, p);
        }
        if (now != null) {
            Effects.actionBar(player, Effects.legacyColor(p.color(now.type)) + Preview.text(now, around));
        }
        return now != null;
    }

    /** /range plan (1.10.0): keeps the range of the block in the hand where it is now, or takes it away. "&c..." if it didn't work. */
    String plan(Player player, PlayerPrefs mine, boolean clear) {
        List<Preview.Spot> list = plans.computeIfAbsent(player.getUniqueId(), x -> new ArrayList<>());
        if (clear) {
            if (list.isEmpty()) {
                return "&cNo planned blocks. Hold a beacon, look at a spot and type &f/range plan&c.";
            }
            list.clear();
            Effects.click(player, false, mine);
            return "&7Your planned blocks are gone.";
        }
        Preview.Spot spot = Preview.held(player, mine.levels);
        if (spot == null) {
            return "&cHold a beacon, conduit, spawner, sculk or trial block, look at the ground (up to " + Preview.REACH
                    + " blocks away) and type &f/range plan&c.";
        }
        boolean on = Preview.toggle(list, spot);
        Effects.click(player, on, mine);
        String at = "&a" + spot.name() + " (" + spot.range + " blocks) &7at " + spot.x + " " + spot.y + " " + spot.z;
        return on ? "&7Planned: " + at + (list.size() > 1 ? ", " + list.size() + " planned" : "") + ". &f/range plan clear &7takes them away."
                : "&7Not planned anymore: " + at + ".";
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String arg = args.length == 0 ? "" : args[0].toLowerCase();
        if (arg.equals("help") || arg.equals("?")) {
            sendHelp(sender, label);
            return true;
        }
        if (arg.equals("reload")) {
            if (!sender.hasPermission("rangesight.admin")) {
                LogicText.send(sender, PREFIX, "&cYou need the permission &frangesight.admin &cto reload.");
                return true;
            }
            loadSettings();
            LogicText.send(sender, PREFIX, settings.problems.isEmpty() ? "&aSettings reloaded."
                    : "&eSettings reloaded with " + settings.problems.size() + " problem(s); see the server log.");
            return true;
        }
        if (!(sender instanceof Player)) {
            if (arg.equals("selftest")) {
                SelfTest.start(this, drawer, Bukkit.getWorlds().get(0), getLogger());
                return true;
            }
            LogicText.send(sender, PREFIX, "&cOnly players can show ranges. Try &f/" + label + " help&c.");
            return true;
        }
        Player player = (Player) sender;
        Set<RangeType> types = ranges(player.getUniqueId());
        PlayerPrefs mine = prefs.get(player.getUniqueId(), settings);
        if (!arg.equals("reset")) {
            resetArmed.remove(player.getUniqueId());
        }
        if (arg.equals("settings") || arg.equals("options")) {
            SettingsMenu.send(player, mine, settings.limits, false);
            return true;
        }
        if (arg.equals("set") || arg.equals("next") && args.length > 1) { // "/range next" alone = the next saved set
            if (args.length < 3) {
                LogicText.send(player, PREFIX, "&cUse &f/" + label + " set <setting> <value>&c, or &f/" + label
                        + " settings &cfor the clickable menu.");
                return true;
            }
            String why;
            if (arg.equals("next")) {
                int dir = args[2].startsWith("-") ? -1 : 1;
                why = PlayerPrefs.setting(args[1]) == null ? "no setting called '" + args[1] + "'" : null;
                if (why == null) {
                    mine.next(args[1], dir, settings.limits);
                }
            } else {
                why = mine.set(args[1], args[2], settings.limits);
            }
            if (why != null) {
                LogicText.send(player, PREFIX, "&c" + args[1] + ": " + why + ". Nothing changed.");
            } else {
                rememberRanges(player, mine, types); // also right after "remember" is turned on
                sinceDraw.remove(player.getUniqueId()); // redraw right away
                SettingsMenu.send(player, mine, settings.limits, false);
            }
            return true;
        }
        if (arg.equals("reset")) {
            boolean confirmed = args.length > 1 && args[1].equalsIgnoreCase("confirm") && resetArmed.contains(player.getUniqueId());
            if (!confirmed) {
                resetArmed.add(player.getUniqueId());
                SettingsMenu.send(player, mine, settings.limits, true);
                return true;
            }
            resetArmed.remove(player.getUniqueId());
            mine.reset(settings.playerDefaults);
            prefs.save(player.getUniqueId(), mine, settings);
            LogicText.send(player, PREFIX, "&7Your settings are back to the server's defaults.");
            SettingsMenu.send(player, mine, settings.limits, false);
            return true;
        }

        if (arg.equals("menu") || arg.equals("gui")) {
            menu.open(player);
            return true;
        }
        if (arg.equals("this") || arg.equals("hide") || arg.equals("unhide")) {
            String said = pick(player, mine, arg);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said.replace("/range", "/" + label));
            } else {
                tell(player, mine, said.replace("/range", "/" + label));
            }
            return true;
        }
        if (arg.equals("plan")) {
            String said = plan(player, mine, args.length > 1 && args[1].equalsIgnoreCase("clear")).replace("/range", "/" + label);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said);
            } else {
                tell(player, mine, said);
            }
            return true;
        }
        if (arg.equals("slice")) {
            String said = slice(player, types, mine, args.length > 1 ? args[1] : null).replace("/range", "/" + label);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said);
            } else {
                tell(player, mine, said);
            }
            return true;
        }
        if (arg.equals("portal")) {
            String said = portal(player, mine, args.length > 1 ? args[1] : null).replace("/range", "/" + label);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said);
            } else {
                tell(player, mine, said);
            }
            return true;
        }
        if (arg.equals("slime")) {
            String said = slime(player, mine, args.length > 1 ? args[1] : null).replace("/range", "/" + label);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said);
            } else {
                tell(player, mine, said);
            }
            return true;
        }
        if (arg.equals("only") || arg.equals("back") || arg.equals("save") || arg.equals("use") || arg.equals("next")) {
            String said = quick(player, types, mine, arg, args.length > 1 ? args[1] : null);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said.replace("/range", "/" + label));
            } else {
                tell(player, mine, said);
            }
            return true;
        }
        boolean anyOn = !types.isEmpty() || mine.picks.count(false) > 0;
        if (arg.isEmpty() || arg.equals("all") || arg.equals("off")) {
            keepBefore(player, types);
        }

        if (arg.isEmpty() || arg.equals("all")) {
            if (anyOn && arg.isEmpty()) {
                types.clear();
                tell(player, mine, "&7Outlines &coff&7.");
                Effects.click(player, false, mine);
            } else {
                types.addAll(EnumSet.allOf(RangeType.class));
                tell(player, mine, "&7Showing &aall ranges&7. Type &f/" + label + " off &7to hide them, &f/" + label
                        + " settings &7to change how they look, or &f/" + label + " help&7.");
                Effects.click(player, true, mine);
            }
            rememberRanges(player, mine, types);
            sinceDraw.remove(player.getUniqueId());
            return true;
        }
        if (arg.equals("off")) {
            types.clear();
            rememberRanges(player, mine, types);
            tell(player, mine, "&7Outlines &coff&7.");
            Effects.click(player, false, mine);
            return true;
        }
        if (arg.equals("list")) {
            sendList(player, types);
            return true;
        }
        RangeType type = RangeType.byId(arg);
        if (type == null) {
            LogicText.send(player, PREFIX, "&cUnknown range &f" + arg + "&c. Try &f/" + label + " help&c.");
            return true;
        }
        if (type == RangeType.CUSTOM && args.length > 1) { // "/range custom 40 cube": size (and shape), around where you stand now
            String why = mine.set("radius", args[1], settings.limits);
            if (why == null && args.length > 2) {
                why = mine.set("area", args[2], settings.limits);
            }
            if (why == null && args.length > 3) { // "/range custom 40 cylinder 10": and its height
                why = mine.set("height", args[3], settings.limits);
            }
            if (why != null) {
                LogicText.send(player, PREFIX, "&cYour own range: " + why + ".");
                return true;
            }
            types.remove(type);
            ownSpots.remove(player.getUniqueId());
        }
        mine.picks.clearOnly(); // the player wants to see a range again, not just the picked blocks
        if (types.contains(type)) {
            types.remove(type);
            rememberRanges(player, mine, types);
            tell(player, mine, "&7" + type.label + " &coff&7.");
            Effects.click(player, false, mine);
        } else {
            types.add(type);
            rememberRanges(player, mine, types);
            sinceDraw.remove(player.getUniqueId());
            tell(player, mine, "&7" + type.label + " &aon&7.");
            Effects.click(player, true, mine);
            String missing = notOnThisVersion(type);
            if (missing != null) {
                LogicText.send(player, PREFIX, "&e" + missing);
            }
        }
        return true;
    }

    /** /range slice (1.11.0): round ranges cut at one height. Returns what to tell the player; "&c..." if it didn't work. */
    String slice(Player player, Set<RangeType> types, PlayerPrefs mine, String how) {
        String why = null;
        String to = how == null ? mine.slice.equals("off") ? "follow" : "off" : how.toLowerCase(java.util.Locale.ROOT);
        if (to.equals("off") || to.equals("follow")) {
            mine.set("slice", to, settings.limits);
        } else {
            why = mine.set("slicey", to.equals("here") ? String.valueOf(player.getLocation().getBlockY()) : to, settings.limits);
            if (why == null) {
                mine.set("slice", "fixed", settings.limits);
            }
        }
        if (why != null) {
            return "&cUse &f/range slice &con its own, or with &ffollow&c, &fhere&c, &foff &cor a height like &f64&c.";
        }
        prefs.save(player.getUniqueId(), mine, settings);
        sinceDraw.remove(player.getUniqueId());
        boolean on = !mine.slice.equals("off");
        Effects.click(player, on, mine);
        if (!on) {
            return "&7Slice view &coff&7.";
        }
        String size = drawer.sliceText(player, types, mine, spots.get(player.getUniqueId()), ownSpot(player, mine));
        return "&7Slice view &aon&7, " + (mine.slice.equals("fixed") ? "fixed at Y &a" + mine.sliceY + "&7. &f/range slice follow &7lets it follow you"
                : "at your height. &f/range slice here &7keeps it at this one") + "." + (size == null ? "" : " &a" + size + "&7.");
    }

    private boolean mayShowSlimes(Player player) {
        return settings.limits.slimes && player.hasPermission("rangesight.slime");
    }

    /**
     * /range slime (1.12.0): slime chunks on or off; "best" = also the best place for a farm, a number = how many chunks
     * wide that farm is. Returns what to tell the player; "&c..." if it didn't work.
     */
    String slime(Player player, PlayerPrefs mine, String how) {
        if (!settings.limits.slimes) {
            return "&cThis server doesn't show slime chunks."
                    + (player.hasPermission("rangesight.admin") ? " Set &fslime-chunks: true &cunder players in config.yml, then &f/range reload&c." : "");
        }
        if (!mayShowSlimes(player)) {
            return "&cYou need the permission &frangesight.slime &cto see slime chunks.";
        }
        SlimeSpots all = drawer.slimes(player.getWorld());
        boolean best = how != null;
        if (how != null && !how.equalsIgnoreCase("best") && !how.equalsIgnoreCase("off")) {
            if (mine.set("slimefarm", how, settings.limits) != null) {
                return "&cUse &f/range slime&c, &f/range slime best &cor the size of your farm in chunks, like &f/range slime 4&c.";
            }
            mine.slimeBest = false; // switched on below
        }
        if (how != null && how.equalsIgnoreCase("off")) {
            mine.slime = false;
        } else if (best) {
            mine.slimeBest = !(mine.slime && mine.slimeBest);
            mine.slime = true;
        } else {
            mine.slime = !mine.slime;
        }
        prefs.save(player.getUniqueId(), mine, settings);
        sinceDraw.remove(player.getUniqueId());
        boolean on = mine.slime && (!best || mine.slimeBest);
        Effects.click(player, on, mine);
        if (!mine.slime) {
            return "&7Slime chunks &coff&7.";
        }
        if (all == null) {
            return "&7Slime chunks &aon&7, but only the Overworld has them.";
        }
        org.bukkit.Location at = player.getLocation();
        if (!mine.slimeBest || !best) {
            return "&7Slime chunks &aon&7. &a" + all.text(at.getX(), at.getY(), at.getZ()) + "&7. &f/range slime best &7"
                    + (mine.slimeBest ? "hides the best spot." : "finds the best place for a farm.");
        }
        SlimeSpots.Area area = drawer.slimeBest(player, all, mine, true);
        return "&7Best place for a " + area.size + "x" + area.size + " slime farm: &a" + area.slimes + " slime chunks &7around X &a"
                + (int) area.middleX() + "&7, Z &a" + (int) area.middleZ() + "&7. &a" + SlimeSpots.bestText(area, at.getX(), at.getZ()) + "&7.";
    }

    /** The commands that change several ranges at once (1.8.0). Returns what to tell the player; "&c..." if it didn't work. */
    private String quick(Player player, Set<RangeType> types, PlayerPrefs mine, String what, String value) {
        Set<RangeType> to;
        String said;
        switch (what) {
            case "only": {
                RangeType type = value == null ? null : RangeType.byId(value);
                if (type == null) {
                    return "&cUse &f/range only <type>&c, like &f/range only beacon&c.";
                }
                to = EnumSet.of(type);
                said = "&7Only &a" + type.label + "&7. &f/range back &7brings the others back.";
                break;
            }
            case "back":
                to = before.get(player.getUniqueId());
                if (to == null) {
                    return "&cThere is nothing to go back to yet.";
                }
                said = "&7Back to: &a" + names(to) + "&7.";
                break;
            case "save": {
                int i = PlayerPrefs.setNumber(value);
                if (i < 0) {
                    return "&cUse &f/range save <1-" + PlayerPrefs.SETS + ">&c: it saves the ranges that are on now.";
                }
                mine.saveSet(i, types);
                prefs.save(player.getUniqueId(), mine, settings);
                return types.isEmpty() ? "&7Set " + (i + 1) + " is empty now." : "&7Saved in set " + (i + 1) + ": &a" + names(types)
                        + "&7. &f/range use " + (i + 1) + " &7brings them back.";
            }
            default: {
                int i = what.equals("next") ? mine.nextSet(types) : PlayerPrefs.setNumber(value);
                if (i < 0) {
                    return what.equals("next") ? "&cNo saved sets yet. Switch some ranges on and type &f/range save 1&c."
                            : "&cUse &f/range use <1-" + PlayerPrefs.SETS + ">&c.";
                }
                if (mine.sets.get(i).isEmpty()) {
                    return "&cSet " + (i + 1) + " is empty. Switch some ranges on and type &f/range save " + (i + 1) + "&c.";
                }
                to = mine.sets.get(i);
                said = "&7Set " + (i + 1) + ": &a" + names(to) + "&7.";
            }
        }
        Set<RangeType> target = EnumSet.noneOf(RangeType.class);
        target.addAll(to); // a copy: "to" can be the set kept for going back
        keepBefore(player, types);
        types.clear();
        types.addAll(target);
        rememberRanges(player, mine, types);
        sinceDraw.remove(player.getUniqueId());
        Effects.click(player, true, mine);
        return said;
    }

    /**
     * /range this, hide and unhide (1.9.0): only the range of the block the player looks at (also if that range is off),
     * hide it, or every block again. Returns what to tell the player; "&c..." if it didn't work.
     */
    String pick(Player player, PlayerPrefs mine, String what) {
        String world = player.getWorld().getName();
        String said;
        boolean on = true;
        if (what.equals("unhide")) {
            if (!mine.picks.clear()) {
                return "&cNo blocks are picked or hidden. Look at one and type &f/range this &cor &f/range hide&c.";
            }
            said = "&7Every block's range is back.";
        } else {
            Set<RangeType> kinds = EnumSet.noneOf(RangeType.class);
            for (RangeType t : RangeType.values()) {
                if (Picks.isBlock(t)) {
                    kinds.add(t);
                }
            }
            org.bukkit.Location eye = player.getEyeLocation();
            org.bukkit.util.Vector look = eye.getDirection();
            RangeDrawer.Source s = Picks.lookedAt(drawer.findSources(player.getWorld(), eye, false, kinds, -1),
                    eye.getX(), eye.getY(), eye.getZ(), look.getX(), look.getY(), look.getZ());
            if (s == null) {
                return "&cLook at a beacon, conduit, spawner, sculk or trial block (up to " + (int) Picks.REACH
                        + " blocks away) and type &f/range " + what + "&c again.";
            }
            boolean hide = what.equals("hide");
            on = mine.picks.toggle(Picks.key(s, world), hide);
            String name = s.type.label + " (" + Picks.range(s) + " blocks)";
            if (hide) {
                said = on ? "&7Hidden: &a" + name + "&7. &f/range unhide &7brings it back." : "&7Shown again: &a" + name + "&7.";
            } else if (on) {
                int n = mine.picks.count(false);
                said = "&7Only this block: &a" + name + (n > 1 ? "&7, " + n + " picked" : "") + "&7. &f/range unhide &7shows every block again.";
            } else {
                said = "&7Not picked anymore: &a" + name + "&7.";
            }
        }
        prefs.save(player.getUniqueId(), mine, settings);
        sinceDraw.remove(player.getUniqueId());
        Effects.click(player, on, mine);
        return said;
    }

    private void keepBefore(Player player, Set<RangeType> types) {
        prefs.get(player.getUniqueId(), settings).picks.clearOnly(); // whole ranges again, not just the picked blocks
        Set<RangeType> copy = EnumSet.noneOf(RangeType.class);
        copy.addAll(types);
        before.put(player.getUniqueId(), copy);
    }

    private static String names(Set<RangeType> types) {
        List<String> names = new ArrayList<>();
        for (RangeType type : types) {
            names.add(type.label);
        }
        return names.isEmpty() ? "no ranges" : String.join(", ", names);
    }

    void fillMenu(org.bukkit.inventory.Inventory inv, Player player) {
        UUID id = player.getUniqueId();
        QuickMenu.fill(inv, prefs.get(id, settings), ranges(id), before.containsKey(id));
    }

    /** A click in /range menu: does what the same command does, without the chat messages (the menu shows it). */
    void menuClick(Player player, org.bukkit.inventory.Inventory inv, int slot, boolean right) {
        PlayerPrefs mine = prefs.get(player.getUniqueId(), settings);
        String action = QuickMenu.action(slot, right, mine);
        if (action == null) {
            return;
        }
        if (action.equals("close") || action.equals("settings")) {
            // not while the click is still being handled
            Bukkit.getScheduler().runTask(this, () -> {
                player.closeInventory();
                if (action.equals("settings")) {
                    SettingsMenu.send(player, prefs.get(player.getUniqueId(), settings), settings.limits, false);
                }
            });
            return;
        }
        Set<RangeType> types = ranges(player.getUniqueId());
        String[] words = action.split(" ");
        RangeType type = RangeType.byId(words[0]);
        if (type != null || words[0].equals("all") || words[0].equals("off")) {
            boolean on = type != null ? !types.contains(type) : words[0].equals("all");
            if (type != null) {
                mine.picks.clearOnly();
                if (on) {
                    types.add(type);
                } else {
                    types.remove(type);
                }
            } else {
                keepBefore(player, types);
                types.clear();
                if (on) {
                    types.addAll(EnumSet.allOf(RangeType.class));
                }
            }
            rememberRanges(player, mine, types);
            sinceDraw.remove(player.getUniqueId());
            Effects.click(player, on, mine);
        } else if (words[0].equals("this") || words[0].equals("hide") || words[0].equals("unhide")) {
            String said = pick(player, mine, words[0]);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said);
            }
        } else if (words[0].equals("plan")) {
            String said = plan(player, mine, true);
            if (said.startsWith("&c")) {
                LogicText.send(player, PREFIX, said);
            }
        } else if (words[0].equals("slice")) {
            slice(player, types, mine, words.length > 1 ? words[1] : null);
        } else if (words[0].equals("portal")) {
            String said = portal(player, mine, words.length > 1 ? words[1] : null);
            if (said.startsWith("&c") || words.length > 1) { // where it is doesn't fit in the menu
                LogicText.send(player, PREFIX, said);
            }
        } else if (words[0].equals("slime")) {
            String said = slime(player, mine, words.length > 1 ? words[1] : null);
            if (said.startsWith("&c") || words.length > 1 && mine.slimeBest) { // where it is doesn't fit in the menu
                LogicText.send(player, PREFIX, said);
            }
        } else if (words[0].equals("set")) {
            mine.set(words[1], words[2], settings.limits);
            prefs.save(player.getUniqueId(), mine, settings);
        } else {
            quick(player, types, mine, words[0], words.length > 1 ? words[1] : null);
        }
        fillMenu(inv, player);
    }

    /** The middle of the player's own range: their picked spot, or where they are now if it moves with them. */
    private Spot ownSpot(Player player, PlayerPrefs p) {
        if (!p.follow) {
            return ownSpots.get(player.getUniqueId());
        }
        org.bukkit.Location at = player.getLocation();
        return Spot.block(player.getWorld().getName(), at.getX(), at.getY(), at.getZ());
    }

    /** A switch message, unless the player turned messages off. */
    private static void tell(Player player, PlayerPrefs p, String message) {
        if (p.messages) {
            LogicText.send(player, PREFIX, message);
        }
    }

    /** Self-test: put config.yml's settings back after testing bad ones. */
    void reloadForTest() {
        loadSettings();
    }

    /** CI only. */
    PrefsStore prefsStore() {
        return prefs;
    }

    PluginSettings settings() {
        return settings;
    }

    /** A note when a type can't exist on this Minecraft version, or null. */
    static String notOnThisVersion(RangeType type) {
        LogicVersion v = LogicVersion.current();
        switch (type) {
            case SPAWN_CHUNKS:
                return v.isAtLeast(1, 21, 9) ? "This Minecraft version has no spawn chunks (removed in 1.21.9)." : null;
            case TRIAL:
                return v.isAtLeast(1, 21, 0) ? null : "Trial spawners and vaults need Minecraft 1.21 or newer.";
            case SCULK:
                return v.isAtLeast(1, 19, 0) ? null : "Sculk blocks need Minecraft 1.19 or newer.";
            case RAID:
                return v.isAtLeast(1, 14, 0) ? null : "Raids need Minecraft 1.14 or newer.";
            case VILLAGE:
                return v.isAtLeast(1, 14, 0) ? null : "The village range needs Minecraft 1.14 or newer.";
            case CONDUIT:
                return v.isAtLeast(1, 13, 0) ? null : "Conduits need Minecraft 1.13 or newer.";
            default:
                return null;
        }
    }

    private void sendHelp(CommandSender sender, String label) {
        LogicText.send(sender, PREFIX, "&7Shows invisible game ranges as outlines that &fonly you &7see:");
        LogicText.send(sender, " &f/" + label + " &7- every range on, or off if some are on");
        LogicText.send(sender, " &f/" + label + " <type> &7- one range on/off:");
        for (RangeType type : RangeType.values()) {
            String hex = String.format("#%06X", type.color.asRGB());
            LogicText.send(sender, "   &f" + type.id + " &8(" + hex + ") &7" + type.help);
        }
        LogicText.send(sender, " &f/" + label + " all &7/ &f/" + label + " off &7- everything on / off");
        LogicText.send(sender, " &f/" + label + " menu &7- a menu with a button for every range and your saved sets");
        LogicText.send(sender, " &f/" + label + " only <type> &7- just that one, &f/" + label + " back &7- what you had on before");
        LogicText.send(sender, " &f/" + label + " save 1 &7/ &f/" + label + " use 1 &7/ &f/" + label + " next &7- save up to "
                + PlayerPrefs.SETS + " sets of ranges and switch between them");
        LogicText.send(sender, " &f/" + label + " this &7- only the range of the block you look at, &f/" + label + " hide &7- hide that one, &f/"
                + label + " unhide &7- every block again");
        LogicText.send(sender, " &7Hold a beacon, conduit, spawner, sculk or trial block to see its range before you place it. &f/" + label
                + " plan &7- keep it there to compare spots, &f/" + label + " plan clear &7- take them away");
        LogicText.send(sender, " &f/" + label + " slice &7- round ranges cut at your height, exactly along the blocks in range, &f/" + label
                + " slice here &7or &f/" + label + " slice 64 &7- keep it at one height");
        if (settings.limits.portals) {
            LogicText.send(sender, " &f/" + label + " portal &7- where nether portals link, &f/" + label + " portal here &7- mark a portal's place and see its match");
        }
        if (settings.limits.slimes) {
            LogicText.send(sender, " &f/" + label + " slime &7- slime chunks around you, &f/" + label + " slime best &7- the best place for a slime farm, &f/"
                    + label + " slime 4 &7- for a farm of 4x4 chunks");
        }
        LogicText.send(sender, " &f/" + label + " list &7- what you have on");
        LogicText.send(sender, " &f/" + label + " settings &7- your own colors, particles, summary and sounds (clickable)");
        LogicText.send(sender, " &f/" + label + " set <setting> <value> &7- e.g. &f/" + label + " set color.beacon #FF8800&7, &f/"
                + label + " set particle end_rod");
        LogicText.send(sender, " &f/" + label + " reset &7- your settings back to the server's defaults");
        if (sender.hasPermission("rangesight.admin")) {
            LogicText.send(sender, " &f/" + label + " reload &7- reload config.yml (colors, scan distance)");
        }
    }

    private void sendList(Player player, Set<RangeType> types) {
        LogicText.send(player, PREFIX, "&7Range types (&aon&7/&8off&7):");
        for (RangeType type : RangeType.values()) {
            String hex = String.format("#%06X", type.color.asRGB());
            LogicText.send(player, (types.contains(type) ? "&a" : "&8") + " - " + type.id + " &7" + type.label + " &8(" + hex + ")");
        }
        Picks picks = prefs.get(player.getUniqueId(), settings).picks;
        if (!picks.isEmpty()) {
            LogicText.send(player, "&7Picked blocks: &a" + picks.count(false) + " &7shown alone, &a" + picks.count(true) + " &7hidden.");
        }
        int planned = plans.getOrDefault(player.getUniqueId(), java.util.Collections.emptyList()).size();
        if (planned > 0) {
            LogicText.send(player, "&7Planned blocks: &a" + planned + "&7.");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            List<String> keys = new ArrayList<>();
            for (PlayerPrefs.Setting st : PlayerPrefs.SETTINGS) {
                keys.add(st.key);
            }
            for (RangeType type : RangeType.values()) {
                keys.add("color." + type.id);
            }
            for (String k : keys) {
                if (k.startsWith(args[1].toLowerCase())) {
                    out.add(k);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("plan")) {
            if ("clear".startsWith(args[1].toLowerCase())) {
                out.add("clear");
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("slice")) {
            for (String option : new String[]{"follow", "here", "off"}) {
                if (option.startsWith(args[1].toLowerCase())) {
                    out.add(option);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("portal")) {
            for (String option : new String[]{"here", "clear", "off"}) {
                if (option.startsWith(args[1].toLowerCase())) {
                    out.add(option);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("slime")) {
            for (String option : new String[]{"best", "2", "3", "4", "off"}) {
                if (option.startsWith(args[1].toLowerCase())) {
                    out.add(option);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("only")) {
            for (RangeType type : RangeType.values()) {
                if (type.id.startsWith(args[1].toLowerCase())) {
                    out.add(type.id);
                }
            }
            return out;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("save") || args[0].equalsIgnoreCase("use"))) {
            for (int i = 1; i <= PlayerPrefs.SETS; i++) {
                if (String.valueOf(i).startsWith(args[1])) {
                    out.add(String.valueOf(i));
                }
            }
            return out;
        }
        if (args.length > 1 && args.length < 4 && args[0].equalsIgnoreCase(RangeType.CUSTOM.id)) {
            for (String option : args.length == 2 ? new String[]{"8", "16", "32", "64", "128"} : PlayerPrefs.AREAS) {
                if (option.startsWith(args[args.length - 1].toLowerCase())) {
                    out.add(option);
                }
            }
            return out;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            PlayerPrefs.Setting st = PlayerPrefs.setting(args[1]);
            if (st != null && st.kind == PlayerPrefs.Kind.CHOICE) {
                for (String c : st.choices) {
                    if (c.startsWith(args[2].toLowerCase())) {
                        out.add(c);
                    }
                }
            } else if (st != null && st.kind == PlayerPrefs.Kind.BOOL) {
                out.add("on");
                out.add("off");
            }
            return out;
        }
        if (args.length == 1) {
            String start = args[0].toLowerCase();
            List<String> all = new ArrayList<>();
            for (RangeType type : RangeType.values()) {
                all.add(type.id);
            }
            for (String word : WORDS) {
                if ((!word.equals("reload") || sender.hasPermission("rangesight.admin")) && (!word.equals("slime") || settings.limits.slimes)
                        && (!word.equals("portal") || settings.limits.portals)) {
                    all.add(word);
                }
            }
            for (String option : all) {
                if (option.startsWith(start)) {
                    out.add(option);
                }
            }
        }
        return out;
    }
}
