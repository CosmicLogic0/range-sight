package com.cosmiclogic.rangesight.paper;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Console check of the 1.2.0 player settings on a real server (part of "range selftest"): bad values are refused,
 * every setting can be changed and reset, the owner's limits hold, player files survive a save/load and a broken file
 * is kept, drawing follows spacing/shape/colors, every particle type exists on this version, config.yml mistakes fall
 * back to defaults, and the clickable menu is valid for this version's /tellraw.
 */
final class PrefsSelfTest {

    private int checks;
    private final List<String> failures = new ArrayList<>();

    private PrefsSelfTest() {
    }

    static boolean run(RangeDrawer drawer, Logger log) {
        PrefsSelfTest t = new PrefsSelfTest();
        try {
            t.all(drawer, log);
        } catch (Throwable e) {
            t.failures.add("threw " + e);
        }
        if (t.failures.isEmpty()) {
            log.info("Range Sight settings self-test PASS (" + t.checks + " checks)");
            return true;
        }
        log.severe("Range Sight settings self-test FAIL: " + t.failures);
        return false;
    }

    private void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures.add(what);
        }
    }

    private void all(RangeDrawer drawer, Logger log) throws Exception {
        PluginSettings server = drawer.plugin.settings();
        PlayerPrefs.Limits all = PlayerPrefs.allowAll();
        // Defaults = the 1.1.0 look.
        PlayerPrefs d = new PlayerPrefs();
        check(d.particle.equals("dust") && d.size == 1.0 && d.spacing == 0.5 && d.shape.equals("ring") && d.refresh == 20
                && !d.actionbar && d.messages && !d.sounds, "built-in defaults changed");
        // Every setting: bad value refused and nothing changes; a step changes it; reset brings defaults back.
        PlayerPrefs p = new PlayerPrefs();
        for (PlayerPrefs.Setting s : PlayerPrefs.SETTINGS) {
            String before = p.get(s.key);
            String bad = s.kind == PlayerPrefs.Kind.BOOL ? "maybe" : s.kind == PlayerPrefs.Kind.CHOICE ? "nope" : String.valueOf(s.max + 100);
            check(p.set(s.key, bad, all) != null && p.get(s.key).equals(before), s.key + ": bad value was taken");
            check(p.set(s.key, "abc#!", all) != null && p.get(s.key).equals(before), s.key + ": junk was taken");
            p.next(s.key, 1, all);
            check(!p.get(s.key).equals(before), s.key + ": could not be changed");
        }
        for (RangeType type : RangeType.values()) {
            check(p.set("color." + type.id, "#12345G", all) != null, "color." + type.id + ": bad hex taken");
            check(p.set("color." + type.id, "#FF8800", all) == null && p.color(type) == 0xFF8800, "color." + type.id + ": #FF8800 not taken");
        }
        check(p.preset.equals("custom"), "own colors should make the preset custom");
        check(!p.sameAs(d), "settings did not change");
        p.reset(d);
        check(p.sameAs(d), "reset did not bring back the defaults");
        // Presets incl. color-blind.
        check(p.set("preset", "colorblind", all) == null && p.color(RangeType.BEACON) == 0x56B4E9, "color-blind preset");
        check(p.set("preset", "default", all) == null && p.color(RangeType.BEACON) == RangeType.BEACON.color.asRGB(), "default preset");
        // Owner limits.
        PlayerPrefs.Limits tight = PlayerPrefs.allowAll();
        tight.maxSize = 2;
        tight.minSpacing = 1;
        tight.minRefresh = 40;
        tight.particles = new ArrayList<>(Collections.singletonList("dust"));
        tight.fullShapes = false;
        tight.sounds = false;
        tight.customColors = false;
        check(p.set("size", "3", tight) != null, "size over the owner's limit taken");
        check(p.set("spacing", "0.5", tight) != null, "spacing under the owner's limit taken");
        check(p.set("refresh", "20", tight) != null, "refresh under the owner's limit taken");
        check(p.set("particle", "flame", tight) != null, "particle the owner didn't allow taken");
        check(p.set("shape", "full", tight) != null, "full shapes taken while the owner turned them off");
        check(p.set("sounds", "on", tight) != null, "sounds taken while the owner turned them off");
        check(p.set("color.beacon", "#000000", tight) != null, "custom color taken while the owner turned them off");
        check(p.set("preset", "high_contrast", tight) == null, "presets should stay allowed");
        PlayerPrefs over = new PlayerPrefs();
        over.set("size", "4", all);
        over.set("particle", "flame", all);
        over.set("refresh", "10", all);
        List<String> changed = over.fitTo(tight, d);
        check(changed.contains("size") && changed.contains("particle") && changed.contains("refresh") && over.size == 1.0
                && over.particle.equals("dust"), "tightened limits did not fall back to the defaults: " + changed);
        // Player files.
        PrefsStore store = new PrefsStore(drawer.plugin.getDataFolder(), log);
        UUID id = UUID.randomUUID();
        PlayerPrefs saved = server.playerDefaults.copy();
        saved.set("particle", "end_rod", all);
        saved.set("color.spawner", "#00FF00", all);
        saved.set("actionbar", "on", all);
        store.save(id, saved, server);
        File file = store.file(id);
        check(file.isFile(), "player file not written");
        check(store.load(id, server).sameAs(saved), "player file did not load back the same");
        // 1.4.0: the ranges that were on are in the file, come back, and survive a settings reset.
        saved.remember(EnumSet.of(RangeType.BEACON, RangeType.SPAWNER));
        store.save(id, saved, server);
        check(store.load(id, server).shown.equals(EnumSet.of(RangeType.BEACON, RangeType.SPAWNER)), "ranges that were on did not come back");
        PlayerPrefs onlyRanges = server.playerDefaults.copy();
        onlyRanges.remember(EnumSet.of(RangeType.CONDUIT));
        onlyRanges.reset(server.playerDefaults);
        store.save(id, onlyRanges, server);
        check(store.load(id, server).shown.contains(RangeType.CONDUIT) == server.playerDefaults.remember, "a reset forgot which ranges were on");
        saved.set("remember", "off", all);
        saved.remember(EnumSet.of(RangeType.BEACON));
        store.save(id, saved, server);
        check(store.load(id, server).shown.isEmpty(), "ranges were saved with remember = off");
        Files.write(file.toPath(), "particle: [unclosed\n  - : :".getBytes("UTF-8"));
        PlayerPrefs fromBroken = store.load(id, server);
        check(fromBroken.sameAs(server.playerDefaults), "broken player file did not give the defaults");
        File[] kept = file.getParentFile().listFiles((dir, name) -> name.startsWith(id + ".yml.broken-"));
        check(kept != null && kept.length == 1, "broken player file was not kept");
        Files.write(file.toPath(), "particle: rainbow\nsize: 99\ncolor:\n  beacon: '#ABCDEF'\n".getBytes("UTF-8"));
        PlayerPrefs partly = store.load(id, server);
        check(partly.particle.equals(server.playerDefaults.particle) && partly.size == server.playerDefaults.size
                && partly.color(RangeType.BEACON) == 0xABCDEF, "a player file with some bad values lost the good ones");
        store.save(id, server.playerDefaults.copy(), server);
        check(!file.exists(), "a player back on the defaults should have no file");
        if (kept != null) {
            for (File k : kept) {
                k.delete();
            }
        }
        // Drawing follows spacing, shape, colors and the particle limit.
        List<RangeDrawer.Source> sources = new ArrayList<>();
        sources.add(RangeDrawer.Source.sphere(RangeType.SPAWNER, 0, 64, 0, 16, null));
        sources.add(RangeDrawer.Source.square(RangeType.BEACON, -50, -50, 51, 51, 10));
        Set<RangeType> types = EnumSet.allOf(RangeType.class);
        PlayerPrefs look = new PlayerPrefs();
        int normal = count(sources, types, look);
        look.set("spacing", "2", all);
        int sparse = count(sources, types, look);
        look.set("shape", "full", all);
        int full = count(sources, types, look);
        look.set("spacing", "0.25", all);
        int capped = count(sources, types, look);
        check(normal > sparse && sparse > 0, "spacing had no effect (" + normal + " vs " + sparse + ")");
        check(full > sparse, "full shapes drew no more than rings");
        check(capped <= RangeDrawer.MAX_POINTS, "particle limit not kept");
        final List<Integer> colors = new ArrayList<>();
        look.set("color.spawner", "#123456", all);
        RangeDrawer.Pen pen = new RangeDrawer.Pen(null, look, false) {
            @Override
            void point(double x, double y, double z, int rgb) {
                colors.add(rgb);
            }
        };
        RangeDrawer.drawSources(pen, sources.subList(0, 1), types, look, 64);
        check(!colors.isEmpty() && colors.get(0) == 0x123456, "the player's own color was not used");
        // 1.5.0: a village area is drawn as its outline, and whole with full shapes.
        List<RangeDrawer.Source> village = new ArrayList<>();
        village.add(RangeDrawer.Source.area(RangeType.VILLAGE, SectionArea.split(SectionArea.around(
                Collections.singletonList(SectionArea.pack(0, 4, 0))), null).get(0)));
        PlayerPrefs plain = new PlayerPrefs();
        int ring = count(village, types, plain);
        plain.set("shape", "full", all);
        check(ring > 100 && count(village, types, plain) > ring, "village area not drawn (" + ring + ")");
        // 1.6.0: the mob spawning distances are drawn around the picked spot, only in its world, and come back from the file.
        Spot spot = new Spot("some world", 100.5, 64, -20.25);
        List<RangeDrawer.Source> mobs = RangeDrawer.spotSources(spot, "some world");
        check(mobs.size() == 3 && mobs.get(0).radius == 24 && mobs.get(1).radius == 32 && mobs.get(2).radius == 128
                && mobs.get(2).cx == 100.5, "mob spawning distances are wrong: " + mobs);
        check(RangeDrawer.spotSources(spot, "world").isEmpty() && RangeDrawer.spotSources(null, "world").isEmpty(),
                "mob spawning distances shown in another world");
        int mobPoints = count(mobs, types, new PlayerPrefs());
        check(mobPoints > 600 && mobPoints < 1500, "mob spawning distances use " + mobPoints + " particles");
        PlayerPrefs withSpot = server.playerDefaults.copy();
        withSpot.set("remember", "on", all);
        withSpot.remember(EnumSet.of(RangeType.MOB_SPAWN));
        withSpot.spot = spot;
        store.save(id, withSpot, server);
        Spot back = store.load(id, server).spot;
        check(back != null && back.toString().equals(spot.toString()), "the mob spawning spot did not come back: " + back);
        store.save(id, server.playerDefaults.copy(), server);
        // 1.7.0: the player's own range: size, shape, only in its world, the owner's limit, and it comes back from the file.
        PlayerPrefs own = server.playerDefaults.copy();
        Spot mine = Spot.block("some world", -10.2, 64, 5.9);
        check(mine.toString().equals("-10.5 64.0 5.5 some world"), "own range is not on the block: " + mine);
        own.set("radius", "40", all);
        org.bukkit.World anywhere = Bukkit.getWorlds().get(0);
        for (String area : PlayerPrefs.AREAS) {
            own.set("area", area, all);
            List<RangeDrawer.Source> one = RangeDrawer.ownSource(mine, own, "some world");
            check(one.size() == 1 && count(one, types, own) > 100, "own range (" + area + ") is not drawn");
            check(one.get(0).contains(new org.bukkit.Location(anywhere, 29, 64, 5)) && !one.get(0).contains(new org.bukkit.Location(anywhere, 30, 64, 5)),
                    "own range (" + area + ") is not 40 blocks");
            check(one.get(0).contains(new org.bukkit.Location(anywhere, -10, 110, 5)) == (area.equals("circle") || area.equals("blocks")), "own range (" + area + ") has the wrong height");
        }
        check(RangeDrawer.ownSource(mine, own, "world").isEmpty() && RangeDrawer.ownSource(null, own, "world").isEmpty(), "own range shown in another world");
        // height, an even width around a corner, and the blocks of a round build
        own.set("height", "10", all);
        own.set("area", "cylinder", all);
        RangeDrawer.Source tall = RangeDrawer.ownSource(mine, own, "some world").get(0);
        check(tall.minY == 64 && tall.maxY == 74 && tall.contains(new org.bukkit.Location(anywhere, -10, 73, 5))
                && !tall.contains(new org.bukkit.Location(anywhere, -10, 75, 5)), "own cylinder is not 10 blocks high");
        own.set("area", "blocks", all);
        own.set("radius", "5", all);
        own.set("middle", "corner", all);
        RangeDrawer.Source round = RangeDrawer.ownSource(mine, own, "some world").get(0);
        check(round.blocks.size() == BlockCircle.cells(5, true).size() && round.cx == -10 && round.radius == 5, "own block circle is not 10 blocks wide");
        own.set("middle", "block", all);
        own.set("height", "0", all);
        own.set("area", "cube", all);
        own.set("radius", "40", all);
        tight.maxRadius = 32;
        check(own.set("radius", "33", tight) != null && own.set("radius", "32", tight) == null, "the owner's biggest range was not kept");
        own.set("remember", "on", all);
        own.remember(EnumSet.of(RangeType.CUSTOM));
        own.customSpot = mine;
        store.save(id, own, server);
        PlayerPrefs ownBack = store.load(id, server);
        check(ownBack.customSpot != null && ownBack.customSpot.toString().equals(mine.toString()) && ownBack.radius == 32
                && ownBack.area.equals("cube"), "own range did not come back: " + ownBack.customSpot);
        store.save(id, server.playerDefaults.copy(), server);
        // 1.8.0: saved sets survive a reset and the player's file; the menu has a working button for everything here.
        PlayerPrefs quick = server.playerDefaults.copy();
        check(quick.nextSet(EnumSet.noneOf(RangeType.class)) == -1, "next set without any saved set");
        quick.saveSet(1, EnumSet.of(RangeType.BEACON, RangeType.SPAWNER));
        quick.saveSet(3, EnumSet.of(RangeType.CUSTOM));
        check(quick.nextSet(EnumSet.of(RangeType.RAID)) == 1 && quick.nextSet(quick.sets.get(1)) == 3 && quick.nextSet(quick.sets.get(3)) == 1,
                "next set does not go through the saved sets");
        check(PlayerPrefs.setNumber("1") == 0 && PlayerPrefs.setNumber("4") == 3 && PlayerPrefs.setNumber("5") == -1
                && PlayerPrefs.setNumber(null) == -1, "set numbers are wrong");
        quick.reset(server.playerDefaults);
        store.save(id, quick, server);
        PlayerPrefs quickBack = store.load(id, server);
        check(quickBack.sets.equals(quick.sets) && quickBack.sets.get(1).size() == 2, "saved sets did not come back: " + quickBack.sets);
        store.save(id, server.playerDefaults.copy(), server);
        org.bukkit.inventory.Inventory inv = Bukkit.createInventory(null, QuickMenu.SIZE, "Range Sight");
        QuickMenu.fill(inv, quick, EnumSet.of(RangeType.BEACON, RangeType.SPAWNER), true);
        int ranges = 0;
        for (int slot = 0; slot < QuickMenu.SIZE; slot++) {
            org.bukkit.inventory.ItemStack it = inv.getItem(slot);
            String left = QuickMenu.action(slot, false, quick);
            check((it == null) == (left == null), "menu slot " + slot + ": " + it + " does " + left);
            if (it != null) {
                check(it.getType() != org.bukkit.Material.PAPER, "menu slot " + slot + " (" + left + ") has no icon on this version");
                RangeType t = RangeType.byId(left);
                if (t != null) {
                    ranges++;
                    check(("only " + t.id).equals(QuickMenu.action(slot, true, quick)), "right-click in the menu is not Only " + t.id);
                    boolean on = t == RangeType.BEACON || t == RangeType.SPAWNER;
                    check(it.getItemMeta().getDisplayName().endsWith(on ? "ON" : "OFF"), "menu says " + it.getItemMeta().getDisplayName());
                }
            }
        }
        for (RangeType t : RangeType.values()) {
            ranges -= RangeSightPlugin.notOnThisVersion(t) == null ? 1 : 0;
        }
        check(ranges == 0, "the menu does not have every range of this version");
        // 1.9.0: picked blocks: only that one, hidden ones, kept in the file and through a reset, mistakes are skipped.
        PlayerPrefs one = server.playerDefaults.copy();
        List<RangeDrawer.Source> base = new ArrayList<>();
        base.add(RangeDrawer.Source.sphere(RangeType.SPAWNER, 10.5, 64.5, 0.5, 16, null));
        base.add(RangeDrawer.Source.box(RangeType.SPAWNER, 6.5, 63, -3.5, 14.5, 66, 4.5));
        base.add(RangeDrawer.Source.sphere(RangeType.SPAWNER, 10.5, 64.5, 6.5, 16, null));
        base.add(RangeDrawer.Source.square(RangeType.BEACON, -60, -53, 41, 48, 20)); // a beacon at -10 70 -3
        base.add(RangeDrawer.Source.sphere(RangeType.RAID, 0, 64, 0, 96, null));
        RangeDrawer.Source seen = Picks.lookedAt(base, 0.5, 65, 0.5, 1, 0, 0);
        check(seen == base.get(0) && "spawner 10 64 0 some world".equals(Picks.key(seen, "some world")), "looked at the wrong block: " + seen);
        check(Picks.lookedAt(base, 0.5, 65, 0.5, 0, 1, 0) == null, "looked at nothing but picked a block");
        RangeDrawer.Source tower = Picks.lookedAt(base, 0.5, 65, 0.5, -10, 5.5, -3);
        check(tower == base.get(3) && "beacon -10 70 -3 some world".equals(Picks.key(tower, "some world")) && Picks.range(tower) == 50,
                "the beacon was not found where the player looks: " + tower);
        String key = Picks.key(seen, "some world");
        check(one.picks.toggle(key, false) && one.picks.filter(base, "some world").size() == 2, "only this block shows "
                + one.picks.filter(base, "some world"));
        check(one.picks.types(EnumSet.of(RangeType.RAID), "some world").equals(EnumSet.of(RangeType.SPAWNER)), "a picked block's range must not need to be on");
        check(one.picks.filter(base, "world").size() == base.size() && one.picks.types(EnumSet.of(RangeType.RAID), "world").contains(RangeType.RAID),
                "a pick counts in another world");
        check(one.picks.toggle(key, true) && one.picks.filter(base, "some world").size() == 3, "the hidden block is still shown");
        one.picks.toggle(Picks.key(tower, "some world"), true);
        one.picks.clearOnly();
        one.reset(server.playerDefaults);
        store.save(id, one, server);
        check(store.load(id, server).picks.equals(one.picks) && one.picks.count(true) == 2, "hidden blocks did not come back: "
                + store.load(id, server).picks);
        check(!one.picks.toggle(key, true) && one.picks.clear() && one.picks.isEmpty() && !one.picks.clear(), "picks can't be taken away");
        List<String> wrong = new ArrayList<>();
        one.picks.load("only beacon 1 2 3 my world|show beacon 1 2 3 world|hide village 1 2 3 world|hide beacon x 2 3 world", wrong);
        check(one.picks.count(false) == 1 && one.picks.only("my world") && !one.picks.only("world") && wrong.size() == 3, "bad picks: " + one.picks + " " + wrong);
        store.save(id, server.playerDefaults.copy(), server);
        // 1.11.0: round ranges cut at one height, block by block; fixed, with layers, and its size in words.
        PlayerPrefs cut = new PlayerPrefs();
        List<RangeDrawer.Source> ball = new ArrayList<>();
        ball.add(RangeDrawer.Source.square(RangeType.BEACON, -50, -50, 51, 51, 10));
        ball.add(RangeDrawer.Source.sphere(RangeType.SPAWNER, 0.5, 64.5, 0.5, 16, null));
        int smooth = count(ball, types, cut);
        cut.set("slice", "follow", all);
        int blocky = count(ball, types, cut);
        check(blocky != smooth && blocky > 400, "the slice is not drawn (" + smooth + ", " + blocky + ")");
        BlockSlice middle = ball.get(1).at(64);
        check(middle.width == 31 && ("Spawners at Y 64: 31 blocks wide, " + middle.blocks + " blocks").equals(RangeDrawer.sliceText(ball, 64)),
                "the slice's size is wrong: " + RangeDrawer.sliceText(ball, 64));
        check(RangeDrawer.sliceText(ball, 90).endsWith("nothing in range") && RangeDrawer.sliceText(ball.subList(0, 1), 64) == null,
                "a slice above the range: " + RangeDrawer.sliceText(ball, 90));
        cut.set("layers", "2", all);
        check(count(ball, types, cut) > blocky, "no more layers above and below");
        cut.set("layers", "0", all);
        cut.set("slicey", "79", all);
        cut.set("slice", "fixed", all);
        int high = count(ball, types, cut);
        check(high < blocky && RangeDrawer.sliceY(cut, 64) == 79 && cut.set("slicey", "513", all) != null, "the fixed slice is not at its height");
        check("slice follow".equals(QuickMenu.action(QuickMenu.SLICE, true, cut)), "right-click on the slice button");
        store.save(id, cut, server);
        check(store.load(id, server).slice.equals("fixed") && store.load(id, server).sliceY == 79, "the slice did not come back");
        store.save(id, server.playerDefaults.copy(), server);
        // 1.12.0: slime chunks: the same ones as the server, only if the owner allows them, the best place, and the drawing.
        org.bukkit.World overworld = Bukkit.getWorlds().get(0);
        SlimeSpots slimes = drawer.slimes(overworld);
        java.lang.reflect.Method isSlimeChunk = null; // old servers can't say it
        try {
            isSlimeChunk = org.bukkit.Chunk.class.getMethod("isSlimeChunk");
        } catch (NoSuchMethodException e) {
            log.info("Range Sight settings self-test: this server can't say which chunks are slime chunks");
        }
        int same = 0;
        for (org.bukkit.Chunk c : overworld.getLoadedChunks()) {
            same++;
            check(isSlimeChunk == null || (Boolean) isSlimeChunk.invoke(c) == slimes.slime(c.getX(), c.getZ()), "the server does not agree about chunk " + c.getX() + " " + c.getZ());
        }
        check(same >= 20, "only " + same + " chunks to compare slime chunks with");
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            check((drawer.slimes(w) == null) == (w.getEnvironment() != org.bukkit.World.Environment.NORMAL), "slime chunks in " + w.getName());
        }
        YamlConfiguration spigot = new YamlConfiguration();
        check(RangeDrawer.slimeSeed(spigot, "world") == SlimeSpots.GAME, "the game's slime seed is not the default");
        spigot.set("world-settings.default.seed-slime", 5);
        spigot.set("world-settings.other.seed-slime", 6);
        check(RangeDrawer.slimeSeed(spigot, "world") == 5 && RangeDrawer.slimeSeed(spigot, "other") == 6, "spigot.yml's slime seed is not used");
        PlayerPrefs slimy = new PlayerPrefs();
        check(slimy.set("slime", "on", new PlayerPrefs.Limits()) != null && slimy.set("slime", "on", all) == null, "slime chunks without the owner's yes");
        List<SlimeSpots.Area> near = slimes.around(8, 8, 8);
        SlimeSpots.Area farm = slimes.best(8, 8, 3);
        RangeDrawer.Pen slimePen = new RangeDrawer.Pen(null, slimy, false);
        RangeDrawer.drawSlimes(slimePen, near.subList(0, 1), null, 64);
        int oneChunk = slimePen.points;
        RangeDrawer.drawSlimes(slimePen, near.subList(0, 1), farm, 64);
        check(oneChunk > 100 && slimePen.points > 3 * oneChunk && farm.slimes >= 2, "slime chunks use " + oneChunk + " and " + slimePen.points + " particles");
        check("slime".equals(QuickMenu.action(QuickMenu.SLIME, false, slimy)) && "slime best".equals(QuickMenu.action(QuickMenu.SLIME, true, slimy)), "the slime button");
        log.info("Range Sight settings self-test: " + same + " chunks checked against the server's slime chunks");
        // 1.13.0: nether portals: the matching spot, the search area of this version, the worlds that belong together, and the menu.
        org.bukkit.World down = null;
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            down = w.getEnvironment() == org.bukkit.World.Environment.NETHER ? w : down;
        }
        check(down == null || down.getName().equals(PortalSpot.partner(overworld.getName(), false)), "the Nether is called " + (down == null ? "" : down.getName()));
        PortalSpot door = new PortalSpot(overworld.getName(), overworld.getName() + "_nether", false, 801, 70, -80.5);
        check(door.matchX() == 100 && door.matchZ() == -11 && door.reach(RangeDrawer.oldPortals()) == (RangeDrawer.oldPortals() ? 128 : 16), "a portal's match");
        PlayerPrefs portal = new PlayerPrefs();
        all.portals = false;
        check(portal.set("portals", "on", all) != null, "portal links without the owner's yes");
        all.portals = true;
        check(portal.set("portals", "on", all) == null && portal.set("portalarea", "off", all) == null && !portal.portalArea, "the portal settings");
        RangeDrawer.Pen portalPen = new RangeDrawer.Pen(null, portal, false);
        RangeDrawer.drawPortal(portalPen, door, false, false, 100, 70, -11);
        int spotOnly = portalPen.points;
        RangeDrawer.drawPortal(portalPen, door, false, true, 100, 70, -11);
        check(spotOnly > 50 && portalPen.points > 2 * spotOnly + 100, "a portal's match uses " + spotOnly + " and " + portalPen.points + " particles");
        int before = portalPen.points;
        RangeDrawer.drawPortal(portalPen, door, false, true, 5000, 70, -11);
        check(portalPen.points == before, "particles for a match that is far away");
        check("portal".equals(QuickMenu.action(QuickMenu.PORTALS, false, portal)) && "portal here".equals(QuickMenu.action(QuickMenu.PORTALS, true, portal)), "the portal button");
        log.info("Range Sight settings self-test: nether portals OK, the search area is " + door.reach(RangeDrawer.oldPortals()) + " blocks in the Nether");
        // Every particle type exists here.
        for (String type : PlayerPrefs.PARTICLES) {
            check(com.cosmiclogic.logiclib.paper.LogicParticles.hasType(type), "particle " + type + " not found on this server");
        }
        // config.yml mistakes -> warning + default.
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("players.max-size", "huge");
        yaml.set("players.min-spacing", 99);
        yaml.set("players.sounds", "sometimes");
        yaml.set("players.particles", java.util.Arrays.asList("dust", "lava_bubbles"));
        yaml.set("players.defaults.size", 9);
        yaml.set("players.defaults.particle", "end_rod");
        PluginSettings bad = PluginSettings.from(yaml);
        check(bad.limits.maxSize == 2 && bad.limits.minSpacing == 0.5 && bad.limits.sounds, "bad limits did not fall back");
        check(bad.limits.particles.equals(Collections.singletonList("dust")), "unknown particle not skipped: " + bad.limits.particles);
        check(bad.playerDefaults.size == 1.0, "bad default size taken");
        check(bad.playerDefaults.particle.equals("dust"), "a default particle the limits don't allow was taken");
        check(bad.problems.size() >= 6, "config problems not reported (" + bad.problems + ")");
        for (RangeType type : RangeType.values()) {
            type.color = org.bukkit.Color.fromRGB(server.playerDefaults.color(type)); // from(...) above reset the colors
        }
        drawer.plugin.reloadForTest();
        // The clickable menu (every line goes through this version's /tellraw).
        List<SettingsMenu.Line> lines = SettingsMenu.build(server.playerDefaults, server.limits, true);
        for (SettingsMenu.Line line : lines) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tellraw @a " + line.json());
        }
        log.info("Self-test: settings menu sent with /tellraw (" + lines.size() + " lines)");
        check(lines.size() >= 12, "menu too short");
    }

    private static int count(List<RangeDrawer.Source> sources, Set<RangeType> types, PlayerPrefs prefs) {
        RangeDrawer.Pen pen = new RangeDrawer.Pen(null, prefs, false);
        RangeDrawer.drawSources(pen, sources, types, prefs, 64);
        return pen.points;
    }
}
