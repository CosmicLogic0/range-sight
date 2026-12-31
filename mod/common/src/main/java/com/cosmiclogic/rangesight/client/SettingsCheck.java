package com.cosmiclogic.rangesight.client;

import com.cosmiclogic.rangesight.RangeType;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The 1.2.0 settings test, run inside the real game on every Minecraft version (part of the automatic client test).
 * For every setting it checks that a bad value falls back to the default, that a good value is kept, and that
 * "Reset to defaults" works; then it changes the settings that have a visible effect and checks the effect
 * (outline colors, lines vs particles, particle types and spacing, the HUD in every corner, scan speed, outline
 * limit, messages, sounds, the first-join tip, every settings page and the Reset button). It runs one small step per
 * tick, so the game keeps drawing while it works.
 */
public final class SettingsCheck {

    /** What the test needs from the game (each Minecraft version implements this). */
    public interface Probe {
        RangeConfig config();

        /** Folder for the test's own config files. */
        Path testDir();

        /** Scans right now; returns the drawn outlines. */
        List<RangeShape> rescan();

        RangeStats stats();

        /** How many outlines were found in total by the last scan (before the limit). */
        int foundTotal();

        int scans();

        int lineFrames();

        int lastLineAlpha();

        int ringSegments();

        int particles();

        int sounds();

        int messages();

        int hints();

        int hudFrames();

        List<HudLayout.Op> hudOps();

        int guiWidth();

        int guiHeight();

        /** Switches a range like its key does (message + sound). */
        void pressKey(RangeType type);

        /** Switches to the next saved set like its key does. */
        void pressNextSet();

        /** The key for one block's range, while looking from the player's eyes at this spot. */
        void pick(double x, double y, double z, boolean hide);

        /** The slice key, sneaking or not. */
        void pressSlice(boolean sneaking);

        /** The slime chunks' key, sneaking or not. */
        void pressSlime(boolean sneaking);

        /** The portals' key, sneaking or not. */
        void pressPortals(boolean sneaking);

        /** Builds a lit portal, two wide and three high, with its lowest corner here. */
        int[] buildPortal(boolean nether, int x, int y, int z, boolean alongX);

        /** Takes the portal blocks of such a portal in the Overworld away. */
        void breakPortal(int x, int y, int z, boolean alongX);

        /** The portal block the game itself finds for someone who arrives here; empty if none, null if it can't be asked. */
        int[] gameSaysPortal(boolean inNether, int x, int y, int z);

        /** The block of the player's feet. */
        int[] feet();

        /** What the game itself says about a chunk of this world. */
        boolean gameSaysSlime(int x, int z);

        /** Puts a "beacon" or a "spawner" in the player's hand, or nothing (null). */
        void hold(String block);

        /** Looks straight down or up, updates the preview and scans; returns everything that is drawn. */
        List<RangeShape> preview(boolean down);

        /** Opens the settings screen on a page. */
        void openSettings(String page);

        /** The page of the settings screen that is open, or null. */
        String settingsPage();

        /** Presses the settings screen's button with this tooltip key (e.g. the Reset button), like a click. */
        boolean pressSettingsButton(String tipKey);

        void closeScreen();

        void log(String message);

        void fail(String message);
    }

    /** One step of the test: runs, then waits {@link #wait} ticks before the next one. */
    private interface Step {
        void run(Probe p);
    }

    private final List<Step> steps = new ArrayList<>();
    private final List<Integer> waits = new ArrayList<>();
    private int next;
    private int waiting;
    private boolean failed;
    private int checks;
    private int mark;

    /** Saved values to compare after waiting. */
    private int savedA;
    private int savedB;
    private int[] portal;

    public SettingsCheck() {
        build();
    }

    /** True once every step ran (pass or fail). */
    public boolean done() {
        return next >= steps.size() || failed;
    }

    public boolean passed() {
        return done() && !failed;
    }

    public int checks() {
        return checks;
    }

    /** Called every client tick until {@link #done()}. */
    public void tick(Probe p) {
        if (done()) {
            return;
        }
        if (waiting > 0) {
            waiting--;
            return;
        }
        Step s = steps.get(next);
        int w = waits.get(next);
        next++;
        try {
            s.run(p);
        } catch (Throwable t) {
            fail(p, "step " + next + " threw " + t);
        }
        waiting = w;
    }

    private void check(Probe p, boolean ok, String what) {
        checks++;
        if (!ok) {
            fail(p, what);
        }
    }

    private void fail(Probe p, String why) {
        if (!failed) {
            failed = true;
            p.fail(why);
        }
    }

    private void add(int wait, Step s) {
        steps.add(s);
        waits.add(wait);
    }

    private static RangeConfig.Setting set(String key) {
        return RangeConfig.setting(key);
    }

    private void build() {
        // 1. Every setting: bad value -> warning + default, good value kept, reset -> defaults (real file I/O, this game's Gson).
        add(1, p -> {
            Path dir = p.testDir();
            for (RangeConfig.Setting s : RangeConfig.SETTINGS) {
                String bad;
                switch (s.kind) {
                    case BOOL:
                        bad = "\"maybe\"";
                        break;
                    case INT:
                    case FLOAT:
                        bad = String.valueOf((long) s.max + 1000);
                        break;
                    default:
                        bad = "\"not-a-value\"";
                }
                write(dir, nested(s.key, bad));
                RangeConfig c = new RangeConfig(dir);
                c.load();
                check(p, c.get(s).equals(RangeConfig.defaultValue(s)), s.key + ": bad value did not fall back to the default");
                check(p, c.badValues.contains(s.key), s.key + ": bad value was not reported");
                check(p, c.brokenFileNote == null, s.key + ": one bad value threw the whole file away");
            }
            RangeConfig c = new RangeConfig(dir);
            for (RangeConfig.Setting s : RangeConfig.SETTINGS) {
                String before = c.get(s);
                c.step(s, 1);
                check(p, !before.equals(c.get(s)), s.key + ": a good value was not taken");
                RangeConfig again = new RangeConfig(dir);
                again.load();
                check(p, again.get(s).equals(c.get(s)), s.key + ": a good value was not saved");
            }
            check(p, !c.isAllDefault(), "settings did not change");
            c.resetToDefaults();
            check(p, c.isAllDefault(), "Reset to defaults left a setting changed");
            RangeConfig reloaded = new RangeConfig(dir);
            reloaded.load();
            check(p, reloaded.isAllDefault(), "Reset to defaults was not saved");
            p.log("every setting: bad value -> default, good value kept, reset OK (" + RangeConfig.SETTINGS.size() + " settings)");
        });
        // 1.4.0: every world remembers its own ranges, also after a restart; off = one choice for all worlds.
        add(1, p -> {
            check(p, p.config().world() != null && p.config().world().startsWith("world/") && p.config().world().length() > 6,
                    "the open world has no name: " + p.config().world());
            Path dir = p.testDir();
            write(dir, "{}");
            RangeConfig c = new RangeConfig(dir);
            c.load();
            c.enterWorld("world/A");
            c.setAll(false);
            c.setEnabled(RangeType.BEACON, true);
            c.leaveWorld();
            c.enterWorld("server/b");
            check(p, c.isEnabled(RangeType.BEACON), "a new world should start with the ranges that are on");
            c.setEnabled(RangeType.BEACON, false);
            c.setEnabled(RangeType.SPAWNER, true);
            RangeConfig again = new RangeConfig(dir);
            again.load();
            again.enterWorld("world/A");
            check(p, again.isEnabled(RangeType.BEACON) && !again.isEnabled(RangeType.SPAWNER), "world A did not remember its ranges");
            again.leaveWorld();
            again.enterWorld("server/b");
            check(p, !again.isEnabled(RangeType.BEACON) && again.isEnabled(RangeType.SPAWNER), "server b did not remember its ranges");
            again.set(set("behavior.perWorld"), "false");
            again.leaveWorld();
            again.enterWorld("world/A");
            check(p, again.isEnabled(RangeType.SPAWNER) && !again.isEnabled(RangeType.BEACON), "remember per world = off still switched ranges");
            p.log("ranges remembered per world OK (this world is " + p.config().world().substring(0, 6) + "...)");
        });
        // 2. Live effects on the real config. Start from defaults (ranges stay on).
        add(2, p -> {
            p.config().resetToDefaults();
            p.config().setAll(true);
            p.rescan();
        });
        // 1.6.0: switching the mob spawning range on picks the spot you stand on; off forgets it; it survives a restart.
        add(1, p -> {
            p.pressKey(RangeType.MOB_SPAWN);
            check(p, p.config().spot() == null && mobSpheres(p.rescan()) == 0, "mob spawning distances still shown while off");
            p.pressKey(RangeType.MOB_SPAWN);
            check(p, mobSpheres(p.rescan()) == 3, "mob spawning distances: " + mobSpheres(p.rescan()) + " spheres, expected 3");
            check(p, p.stats().nearest(RangeType.MOB_SPAWN) < 1 && p.stats().inside(RangeType.MOB_SPAWN) && p.stats().count(RangeType.MOB_SPAWN) == 1,
                    "the mob spawning spot is not where the player stands (" + p.stats().nearest(RangeType.MOB_SPAWN) + " away)");
            Path dir = p.testDir();
            write(dir, "{}");
            RangeConfig c = new RangeConfig(dir);
            c.load();
            c.enterWorld("world/A");
            c.setEnabled(RangeType.MOB_SPAWN, true);
            MobSpot.add(c, "a", 1.5, 64, -7.25, new ArrayList<>());
            RangeConfig again = new RangeConfig(dir);
            again.load();
            again.enterWorld("world/A");
            List<RangeShape> found = new ArrayList<>();
            MobSpot.add(again, "a", 500, 90, 500, found);
            check(p, found.size() == 3 && found.get(0).a == 1.5 && found.get(0).c == -7.25, "the mob spawning spot did not come back after a restart");
            found.clear();
            MobSpot.add(again, "b", 500, 90, 500, found);
            check(p, found.isEmpty() && "a".equals(again.spot().dimension), "the mob spawning spot moved to another dimension");
            p.log("mob spawning spot OK (" + p.config().spot() + ")");
        });
        // 1.7.0: the player's own range: around the block they stand on, in the chosen size and shape, kept after a restart.
        add(1, p -> {
            RangeConfig c = p.config();
            p.pressKey(RangeType.CUSTOM);   // off and on again: it was picked when the test began, somewhere else
            check(p, own(p.rescan()) == null, "your own range still shown while off");
            p.pressKey(RangeType.CUSTOM);
            RangeShape s = own(p.rescan());
            check(p, s != null && s.kind == RangeShape.Kind.SPHERE && s.d == 16, "your own range is not a 16-block sphere");
            check(p, p.stats().inside(RangeType.CUSTOM) && p.stats().count(RangeType.CUSTOM) == 1 && p.stats().nearest(RangeType.CUSTOM) < 2,
                    "your own range is not around the player");
            c.set(set("custom.radius"), "40");
            c.set(set("custom.shape"), "circle");
            s = own(p.rescan());
            check(p, s != null && s.kind == RangeShape.Kind.CIRCLE && s.c - s.a == 80 && s.segments.length > 0 && p.stats().inside(RangeType.CUSTOM),
                    "your own range is not a 40-block circle");
            c.set(set("custom.shape"), "cube");
            s = own(p.rescan());
            check(p, s != null && s.kind == RangeShape.Kind.COLUMN && s.c - s.a == 80 && s.maxY - s.minY == 80, "your own range is not a 40-block cube");
            c.set(set("custom.height"), "10");
            s = own(p.rescan());
            check(p, s != null && s.maxY - s.minY == 10 && p.stats().inside(RangeType.CUSTOM), "your own range is not a 10-block high box");
            c.set(set("custom.shape"), "cylinder");
            s = own(p.rescan());
            check(p, s != null && s.kind == RangeShape.Kind.CIRCLE && s.maxY - s.minY == 10 && s.playerRing(s.minY + 1).length > 0
                    && p.stats().inside(RangeType.CUSTOM), "your own range is not a 10-block high cylinder");
            c.set(set("custom.shape"), "blocks");
            c.set(set("custom.radius"), "5");
            s = own(p.rescan());
            check(p, s != null && s.segments.length == BlockCircle.cells(5, false).size() * 24 && s.c - s.a == 11, "your own range is not an 11 blocks wide block circle");
            c.set(set("custom.middle"), "corner");
            s = own(p.rescan());
            check(p, s != null && s.c - s.a == 10 && Math.abs((s.a + s.c) / 2 - Math.rint((s.a + s.c) / 2)) < 0.001, "the middle of your own range is not a corner");
            c.set(set("custom.middle"), "block");
            List<RangeShape> walked = new ArrayList<>();
            c.set(set("custom.follow"), "true");
            MobSpot kept = c.spot(RangeType.CUSTOM);
            MobSpot.add(c, kept.dimension, kept.x + 100, kept.y, kept.z, walked);
            check(p, own(walked) != null && own(walked).c > kept.x + 100 && c.spot(RangeType.CUSTOM) == kept, "your own range did not follow");
            c.set(set("custom.follow"), "false");
            p.pressKey(RangeType.CUSTOM);
            check(p, own(p.rescan()) == null && c.spot(RangeType.CUSTOM) == null, "your own range still shown while off");
            p.pressKey(RangeType.CUSTOM);
            check(p, own(p.rescan()) != null, "your own range did not come back on");
            Path dir = p.testDir();
            write(dir, "{\"customSpots\":{\"world/A\":\"8.5 70 8.5 a\"},\"types\":{\"custom\":{\"enabled\":true}}}");
            RangeConfig again = new RangeConfig(dir);
            again.load();
            again.enterWorld("world/A");
            List<RangeShape> found = new ArrayList<>();
            MobSpot.add(again, "a", 500, 90, 500, found);
            check(p, found.size() == 1 && found.get(0).a == 8.5, "your own range did not stay on its spot after a restart");
            c.resetToDefaults();
            p.log("your own range OK (" + c.spot(RangeType.CUSTOM) + ")");
        });
        // Colors: preset and #RRGGBB reach the outlines.
        add(1, p -> {
            p.config().applyPreset("colorblind");
            check(p, beaconColor(p.rescan()) == RangeConfig.presetColors("colorblind")[RangeType.BEACON.ordinal()],
                    "color-blind preset did not reach the beacon outline");
            check(p, p.config().setColor(RangeType.BEACON, "#FF8800") && beaconColor(p.rescan()) == 0xFFFF8800,
                    "#FF8800 did not reach the beacon outline");
            check(p, !p.config().setColor(RangeType.BEACON, "#XYZ123") && beaconColor(p.rescan()) == 0xFFFF8800,
                    "a bad hex color changed the outline");
            p.config().applyPreset("default");
            check(p, beaconColor(p.rescan()) == RangeType.BEACON.defaultColor, "default preset did not bring the color back");
        });
        // Line opacity and the ring at your height reach the renderer.
        add(10, p -> {
            p.config().set(set("look.lineOpacity"), "40");
            p.config().set(set("look.playerRing"), "false");
            mark = p.lineFrames();
        });
        add(1, p -> {
            check(p, p.lineFrames() > mark, "outlines were not drawn");
            check(p, p.lastLineAlpha() == Math.round(255 * 40 / 100f), "line opacity 40% was not used (alpha " + p.lastLineAlpha() + ")");
            check(p, p.ringSegments() == 0, "the ring at your height was drawn while switched off");
            p.config().set(set("look.lineOpacity"), "100");
            p.config().set(set("look.playerRing"), "true");
        });
        // Particles instead of lines: particles appear, lines stop.
        add(30, p -> {
            p.config().set(set("look.style"), "particles");
            p.config().set(set("particles.lifetime"), "10");
            savedA = p.particles();
            savedB = p.lineFrames();
        });
        add(1, p -> {
            check(p, p.particles() > savedA, "no particles with look = particles");
            mark = p.lineFrames();
        });
        add(10, p -> {
        });
        add(1, p -> check(p, p.lineFrames() == mark, "lines were still drawn with look = particles"));
        // Every particle type spawns.
        for (final String type : RangeConfig.PARTICLE_TYPES) {
            add(15, p -> {
                p.config().set(set("particles.type"), type);
                savedA = p.particles();
            });
            add(1, p -> check(p, p.particles() > savedA, "particle type " + type + " made no particles"));
        }
        // Spacing and the particle limit change how many points an outline gets.
        add(1, p -> {
            RangeConfig c = p.config();
            // only the beacon: a village next to it can have so many outlines that both reach the limit
            List<RangeShape> shapes = new java.util.ArrayList<RangeShape>(p.rescan());
            for (java.util.Iterator<RangeShape> it = shapes.iterator(); it.hasNext(); ) {
                if (it.next().type != RangeType.BEACON) {
                    it.remove();
                }
            }
            c.set(set("particles.spacing"), "0.5");
            c.set(set("particles.max"), "5000");
            int dense = ParticlePoints.make(shapes, c, 64, (x, y, z, argb) -> { });
            c.set(set("particles.spacing"), "8");
            int sparse = ParticlePoints.make(shapes, c, 64, (x, y, z, argb) -> { });
            c.set(set("particles.spacing"), "0.5");
            c.set(set("particles.max"), "100");
            int capped = ParticlePoints.make(shapes, c, 64, (x, y, z, argb) -> { });
            check(p, dense > sparse && sparse > 0, "particle spacing had no effect (" + dense + " vs " + sparse + ")");
            check(p, capped <= 100, "particle limit 100 was not kept (" + capped + ")");
            c.set(set("look.style"), "both");
        });
        add(15, p -> {
            savedA = p.particles();
            savedB = p.lineFrames();
        });
        add(1, p -> {
            check(p, p.particles() > savedA && p.lineFrames() > savedB, "look = both did not draw lines and particles");
            p.config().resetToDefaults();
            savedA = p.particles();
        });
        add(15, p -> check(p, p.particles() == savedA, "particles were still made with look = lines"));
        // HUD: drawn when on, in every corner, compact, background, scale.
        add(40, p -> {   // 2 seconds: with a screen open and software rendering, frames can be slow
            p.config().set(set("hud.enabled"), "true");
            mark = p.hudFrames();
        });
        add(1, p -> {
            check(p, p.hudFrames() > mark, "the HUD was not drawn");
            RangeConfig c = p.config();
            for (String corner : RangeConfig.CORNERS) {
                c.set(set("hud.corner"), corner);
                for (String offset : new String[]{"0", "40", "1000"}) {
                    c.set(set("hud.offsetX"), offset);
                    c.set(set("hud.offsetY"), offset);
                    for (String scale : new String[]{"50", "100", "300"}) {
                        c.set(set("hud.scale"), scale);
                        check(p, inside(p, c), "HUD off screen: " + corner + " offset " + offset + " scale " + scale);
                    }
                }
            }
            c.set(set("hud.scale"), "100");
            c.set(set("hud.offsetX"), "4");
            c.set(set("hud.offsetY"), "4");
            c.set(set("hud.corner"), "top_right");
            List<HudLayout.Op> ops = p.hudOps();
            check(p, !ops.isEmpty() && ops.get(0).x2 > p.guiWidth() - 20, "top_right HUD is not at the right");
            c.set(set("hud.corner"), "bottom_left");
            ops = p.hudOps();
            check(p, !ops.isEmpty() && ops.get(0).y2 > p.guiHeight() - 20, "bottom_left HUD is not at the bottom");
            c.set(set("hud.background"), "false");
            check(p, !hasRect(p.hudOps()), "HUD background still drawn when off");
            c.set(set("hud.background"), "true");
            check(p, hasRect(p.hudOps()), "HUD background not drawn when on");
            int normal = texts(p.hudOps());
            c.set(set("hud.compact"), "true");
            int compact = lines(p.hudOps());
            check(p, compact == 1 && normal > 1, "compact HUD is not one line (" + compact + " vs " + normal + ")");
            c.set(set("hud.compact"), "false");
            c.set(set("hud.showTitle"), "false");
            check(p, texts(p.hudOps()) == normal - 1, "hiding the HUD title did not remove a line");
            c.set(set("hud.opacity"), "50");
            for (HudLayout.Op op : p.hudOps()) {
                check(p, (op.argb >>> 24) <= 128, "HUD opacity 50% not used");
            }
            c.set(set("hud.textColor"), "#FF0000");
            c.set(set("hud.showTitle"), "true");
            check(p, (p.hudOps().get(1).argb & 0xFFFFFF) == 0xFF0000, "HUD text color not used for the title");
            p.config().resetToDefaults();
            check(p, p.hudOps().isEmpty(), "the HUD stayed on after Reset to defaults");
        });
        // Behavior: scan speed, outline limit.
        add(40, p -> {
            p.config().set(set("behavior.updateTicks"), "5");
            savedA = p.scans();
        });
        add(1, p -> {
            int fast = p.scans() - savedA;
            check(p, fast >= 6, "update speed 5 ticks did not scan faster (" + fast + " scans in 40 ticks)");
            p.config().set(set("behavior.updateTicks"), "200");
            savedA = p.scans();
        });
        add(40, p -> {
        });
        add(1, p -> {
            int slow = p.scans() - savedA;
            check(p, slow <= 1, "update speed 200 ticks still scanned often (" + slow + ")");
            p.config().resetToDefaults();
            p.config().set(set("behavior.maxOutlines"), "4");
            List<RangeShape> shapes = p.rescan();
            check(p, shapes.size() <= 4, "outline limit 4 was not kept (" + shapes.size() + ")");
            check(p, p.foundTotal() > 4, "the test world should have more than 4 outlines (" + p.foundTotal() + ")");
            // 1.3.0: only the nearest of each range (the test world has at least 3 spawners next to the player)
            p.config().resetToDefaults();
            // Room for everything nearby: a big trial chamber can fill the default limit and cut off far spawners.
            p.config().set(set("behavior.maxOutlines"), "256");
            int all = spawners(p.rescan());
            int counted = p.stats().count(RangeType.SPAWNER);
            p.config().set(set("behavior.nearestPerType"), "1");
            shapes = p.rescan();
            check(p, all >= 3 && spawners(shapes) == 1, "nearest of each = 1 drew " + spawners(shapes) + " of " + all + " spawners");
            check(p, beaconColor(shapes) != 0, "nearest of each = 1 lost the beacon");
            check(p, p.stats().count(RangeType.SPAWNER) == counted && counted >= all, "the HUD should still count every spawner ("
                    + p.stats().count(RangeType.SPAWNER) + " of " + counted + ", " + all + " drawn)");
            p.config().set(set("behavior.nearestPerType"), "2");
            check(p, spawners(p.rescan()) == 2, "nearest of each = 2 did not draw 2 spawners");
            p.config().set(set("behavior.nearestPerType"), "0");
            check(p, spawners(p.rescan()) == all, "nearest of each = all did not bring them back");
            p.config().set(set("scanChunks"), "1");
            check(p, p.rescan().size() >= 1, "search distance 1 found nothing next to the player");
            p.config().resetToDefaults();
        });
        // Messages and sounds when a range is switched by its key.
        add(2, p -> {
            savedA = p.messages();
            savedB = p.sounds();
            p.pressKey(RangeType.BEACON);
            p.pressKey(RangeType.BEACON);
        });
        add(2, p -> {
            check(p, p.messages() == savedA + 2, "switch messages missing (default on)");
            check(p, p.sounds() == savedB, "a sound played with sounds off (the default)");
            p.config().set(set("behavior.messages"), "false");
            p.config().set(set("sound.enabled"), "true");
            savedA = p.messages();
            savedB = p.sounds();
            p.pressKey(RangeType.BEACON);
            p.pressKey(RangeType.BEACON);
        });
        add(2, p -> {
            check(p, p.messages() == savedA, "a switch message showed with messages off");
            check(p, p.sounds() == savedB + 2, "no switch sound with sounds on");
            p.config().set(set("sound.volume"), "0");
            savedB = p.sounds();
            p.pressKey(RangeType.BEACON);
            p.pressKey(RangeType.BEACON);
        });
        add(2, p -> {
            check(p, p.sounds() == savedB, "a sound played at volume 0");
            p.config().resetToDefaults();
            // first-join tip switched off: not shown even though it wasn't shown yet
            p.config().set(set("behavior.firstJoinTip"), "false");
            p.config().hintShown = false;
            savedA = p.hints();
        });
        add(5, p -> {
        });
        add(1, p -> {
            check(p, p.hints() == savedA, "the first-join tip showed while switched off");
            p.config().hintShown = true;
            p.config().resetToDefaults();
        });
        // 1.8.0: the quick menu: only this range, go back, saved sets and their key, and it opens the full settings.
        add(10, p -> {
            for (int i = 0; i < RangeConfig.SETS; i++) { // whatever was saved before
                p.config().setAll(false);
                p.config().saveSet(i);
            }
            p.config().setAll(true);
            p.openSettings(SettingsRows.QUICK);
        });
        add(2, p -> {
            check(p, SettingsRows.QUICK.equals(p.settingsPage()), "the quick menu did not open");
            check(p, p.pressSettingsButton("rangesight.quick.only.tip"), "the quick menu has no Only button");
            check(p, p.config().isEnabled(RangeType.BEACON) && !p.config().isEnabled(RangeType.SPAWNER), "Only did not leave just the beacon range on");
            check(p, p.pressSettingsButton("rangesight.quick.save.tip"), "the quick menu has no Save button");
        });
        add(3, p -> {
            check(p, SettingsRows.QUICK.equals(p.settingsPage()), "the quick menu closed after Save");
            check(p, p.config().savedSet(0) != null && p.config().savedSet(0).size() == 1, "set 1 was not saved");
            check(p, p.pressSettingsButton("rangesight.quick.back.tip"), "the quick menu has no Go back button");
            check(p, p.config().isEnabled(RangeType.SPAWNER), "Go back did not bring the other ranges back");
            check(p, p.pressSettingsButton("rangesight.quick.set.tip"), "the quick menu has no button for set 1");
            check(p, !p.config().isEnabled(RangeType.SPAWNER), "set 1 did not switch the other ranges off");
            p.config().setAll(true);
            p.config().saveSet(2);
            savedA = p.messages();
            p.pressNextSet();
        });
        add(3, p -> {
            check(p, !p.config().isEnabled(RangeType.SPAWNER) && p.config().isEnabled(RangeType.BEACON), "the next set key did not go to set 1");
            check(p, p.messages() == savedA + 1, "no message for the next set key");
            p.pressNextSet();
            check(p, p.config().isEnabled(RangeType.SPAWNER), "the next set key did not skip empty set 2 and go to set 3");
            check(p, spawners(p.rescan()) == 0 || p.stats().count(RangeType.SPAWNER) > 0, "the quick menu's numbers are wrong");
            check(p, p.pressSettingsButton("rangesight.quick.settings.tip"), "the quick menu has no Settings button");
        });
        add(3, p -> check(p, "ranges".equals(p.settingsPage()), "the quick menu did not open the settings"));
        // 1.9.0: one block's range: only that one, also with its range off, a box around it, hide it, and all of them back.
        add(2, p -> {
            RangeConfig c = p.config();
            c.resetToDefaults();
            c.set(set("behavior.maxOutlines"), "256");
            c.setAll(true);
            c.clearPicks();
            List<RangeShape> all = p.rescan();
            int before = spawners(all);
            RangeShape first = nearestSpawner(all);
            check(p, first != null && before >= 3, "no spawners to pick (" + before + ")");
            savedA = p.messages();
            p.pick(first.a, first.b, first.c, false);
            check(p, p.messages() == savedA + 1, "no message for a picked block");
            List<RangeShape> one = p.rescan();
            check(p, spawners(one) == 1 && beaconColor(one) == 0 && mobSpheres(one) == 0 && nearestSpawner(one).a == first.a
                    && nearestSpawner(one).c == first.c, "only this block shows " + one.size() + " outlines, " + spawners(one) + " spawners");
            int boxed = one.size();
            c.set(set("pick.box"), "false");
            check(p, p.rescan().size() == boxed - 1, "the box around a picked block can't be switched off");
            c.set(set("pick.box"), "true");
            c.set(set("hud.enabled"), "true");
            int withPick = texts(p.hudOps());
            RangeShape beacon = null;
            for (RangeShape s : all) {
                beacon = beacon == null && s.type == RangeType.BEACON ? s : beacon;
            }
            double[] at = BlockPicks.block(beacon);
            p.pick(at[0], at[1], at[2], false);
            check(p, spawners(p.rescan()) == 1 && beaconColor(p.rescan()) != 0, "a second picked block was not added");
            p.pick(at[0], at[1], at[2], false);
            check(p, beaconColor(p.rescan()) == 0, "picking a block again did not take it away");
            p.pick(first.a, first.b, first.c, false);
            check(p, spawners(p.rescan()) == before && c.picks().isEmpty(), "taking the last pick away did not bring every range back");
            check(p, texts(p.hudOps()) == withPick - 1, "the HUD does not say that only picked blocks are shown");
            // a block whose range is off, and too far to pick
            c.setAll(false);
            p.pick(first.a, first.b, first.c, false);
            check(p, spawners(p.rescan()) == 1 && !c.isEnabled(RangeType.SPAWNER), "a block whose range is off can't be picked");
            c.setEnabled(RangeType.BEACON, true);
            check(p, spawners(p.rescan()) == 0 && beaconColor(p.rescan()) != 0, "switching a range on did not end the pick");
            // hidden
            c.setAll(true);
            p.pick(first.a, first.b, first.c, true);
            one = p.rescan();
            check(p, spawners(one) == before - 1 && beaconColor(one) != 0, "the hidden block is still drawn");
            RangeConfig again = new RangeConfig(c.dir());
            again.load();
            again.enterWorld(c.world());
            check(p, again.picks().count(true) == 1 && again.picks().count(false) == 0, "a hidden block was not saved");
            p.openSettings(SettingsRows.QUICK);
        });
        add(2, p -> {
            check(p, p.pressSettingsButton("rangesight.quick.picks.tip"), "the quick menu has no button to show every block");
            check(p, p.config().picks().isEmpty(), "the quick menu did not bring the hidden block back");
            // Somewhere with no beacon, spawner or the like far around the line of sight: the test's beacon may be right above.
            RangeConfig c = p.config();
            c.setEnabled(RangeType.CUSTOM, true);
            c.findEverything = true;
            List<RangeShape> all = p.rescan();
            c.findEverything = false;
            RangeShape me = own(all);
            c.setEnabled(RangeType.CUSTOM, false);
            double[] free = null;
            for (int i = 0; i < 80 && free == null; i++) {
                double up = (i / 16 - 2) * 0.4;
                double turn = i % 16 * Math.PI / 8;
                double[] look = {Math.cos(turn) * Math.sqrt(1 - up * up), up, Math.sin(turn) * Math.sqrt(1 - up * up)};
                free = look;
                for (RangeShape s : all) {
                    double[] at = BlockPicks.block(s);
                    if (at != null && s.kind != RangeShape.Kind.BOX) {
                        double x = at[0] - me.a;
                        double y = at[1] - (me.b + 1.1);   // from the eyes
                        double z = at[2] - me.c;
                        double along = x * look[0] + y * look[1] + z * look[2];
                        // what counts as looked at is 0.9 + 0.035 per block; the rest is for not knowing exactly where the eyes are
                        free = along > -1 && Math.sqrt(Math.max(0, x * x + y * y + z * z - along * along)) < 1.9 + Math.max(0, along) * 0.05 ? null : free;
                    }
                }
            }
            check(p, free != null, "no free line of sight");
            savedA = p.messages();
            savedB = p.hints();
            p.pick(me.a + free[0] * 10000, me.b + free[1] * 10000, me.c + free[2] * 10000, false);
            check(p, p.messages() == savedA && p.hints() == savedB + 1, "nothing to pick: no tip");
            p.config().resetToDefaults();
            p.config().hintShown = true;
        });
        // 1.10.0: a beacon in the hand shows its range before it is placed, how big it will be, and the others; plans stay.
        add(2, p -> {
            RangeConfig c = p.config();
            c.set(set("behavior.maxOutlines"), "256");
            c.set(set("preview.distance"), "128");
            c.set(set("preview.others"), "false");
            c.setAll(false);
            p.hold(null);
            check(p, p.preview(true).isEmpty(), "a preview without a block in the hand");
            p.hold("beacon");
            c.set(set("preview.beacon"), "2");
            List<RangeShape> now = p.preview(true);
            check(p, now.size() == 2 && now.get(0).type == RangeType.BEACON && BlockPicks.range(now.get(0)) == 30,
                    "a beacon in the hand shows " + now.size() + " outlines, range " + (now.isEmpty() ? 0 : BlockPicks.range(now.get(0))));
            c.set(set("preview.beacon"), "auto");
            now = p.preview(true);
            check(p, now.size() == 2 && BlockPicks.range(now.get(0)) >= 20, "the size of a beacon without a pyramid is missing");
            c.set(set("hud.enabled"), "false");
            check(p, texts(p.hudOps()) == 1, "no line about the block in the hand");
            c.set(set("preview.text"), "false");
            check(p, p.hudOps().isEmpty(), "the line can't be switched off");
            c.set(set("preview.text"), "true");
            check(p, p.preview(false).isEmpty() && p.hudOps().isEmpty(), "a preview in the sky");
            // the beacon that is there already is shown too, though its range is off
            c.set(set("preview.others"), "true");
            now = p.preview(true);
            check(p, now.size() > 2 && !c.isEnabled(RangeType.BEACON), "the other beacon is not shown next to the preview");
            check(p, p.preview(false).isEmpty(), "the other beacon stays after the preview");
            c.set(set("preview.others"), "false");
            // plan it, then walk away with empty hands
            p.preview(true);
            savedA = p.messages();
            p.pick(0, -100000, 0, false);
            check(p, c.preview().plans() == 1 && p.messages() == savedA + 1, "the key did not plan the beacon");
            p.hold(null);
            check(p, p.preview(true).size() == 2, "a planned beacon went away");
            p.hold("spawner");
            now = p.preview(true);
            check(p, now.size() == 5 && spawners(now) >= 1, "a spawner in the hand next to a planned beacon shows " + now.size() + " outlines");
            c.set(set("preview.enabled"), "false");
            check(p, p.preview(true).size() == 2, "the preview can't be switched off");
            c.set(set("preview.enabled"), "true");
            p.hold(null);
            p.preview(false);
            p.pick(0, -100000, 0, false);
            check(p, c.preview().plans() == 0 && p.preview(true).isEmpty(), "looking at nothing did not take the plan away");
            c.resetToDefaults();
            c.hintShown = true;
        });
        // 1.11.0: a big sphere cut at the player's height, locked, with more layers, a grid, and its size on the HUD.
        add(2, p -> {
            RangeConfig c = p.config();
            c.setAll(false);
            c.set(set("custom.radius"), "32");
            c.setEnabled(RangeType.CUSTOM, true);
            RangeShape sphere = own(p.preview(false));
            check(p, sphere != null && sphere.kind == RangeShape.Kind.SPHERE, "the slice is on without asking");
            savedA = p.messages();
            p.pressSlice(false);
            List<RangeShape> now = p.preview(false);
            RangeShape cut = own(now);
            check(p, "follow".equals(c.sliceMode) && p.messages() == savedA + 1, "the slice key did nothing");
            check(p, now.size() == 1 && cut.kind == RangeShape.Kind.CIRCLE && cut.minY == cut.maxY && Math.abs(cut.minY - sphere.b) < 2,
                    "the slice is not at the player's height");
            int edge = cut.segments.length;
            c.set(set("hud.enabled"), "true");
            int withSlice = texts(p.hudOps());
            c.set(set("slice.text"), "false");
            check(p, texts(p.hudOps()) == withSlice - 1, "the HUD has no line about the slice");
            c.set(set("slice.text"), "true");
            c.set(set("slice.look"), "grid");
            check(p, own(p.preview(false)).segments.length > edge, "the grid look draws no grid");
            c.set(set("slice.layers"), "2");
            check(p, p.preview(false).size() == 5, "2 more layers on each side: " + p.preview(false).size() + " outlines");
            c.set(set("slice.layers"), "0");
            p.pressSlice(true);
            check(p, "fixed".equals(c.sliceMode) && Math.abs(c.sliceHeight - sphere.b) < 2, "sneaking did not lock the slice here");
            c.set(set("slice.height"), String.valueOf((int) Math.floor(sphere.b) + 20));
            cut = own(p.preview(false));
            check(p, cut != null && cut.minY > sphere.b + 15, "the slice is not at the locked height");
            c.set(set("slice.from"), "40");
            check(p, own(p.preview(false)).kind == RangeShape.Kind.SPHERE, "a range below the chosen size was cut");
            c.set(set("slice.from"), "16");
            p.pressSlice(true);
            check(p, "follow".equals(c.sliceMode), "sneaking again did not let the slice follow");
            p.pressSlice(false);
            check(p, own(p.preview(false)).kind == RangeShape.Kind.SPHERE, "the slice key did not switch it off");
            c.setAll(false);
            c.resetToDefaults();
            c.hintShown = true;
        });
        // 1.12.0: slime chunks: the same ones as the game, around the player, the best place for a farm, the HUD, and the seed.
        add(2, p -> {
            RangeConfig c = p.config();
            c.setAll(false);
            check(p, p.preview(false).isEmpty(), "slime chunks are on without asking");
            savedA = p.messages();
            p.pressSlime(false);
            List<RangeShape> now = p.preview(false);
            check(p, c.slimeShow && p.messages() == savedA + 1, "the slime chunk key did nothing");
            check(p, c.slimes().knowsSeed(), "the seed of this world is not known");
            long seed = c.slimes().seedNow(c);
            int slimes = 0;
            for (int x = -30; x < 30; x++) {
                for (int z = -30; z < 30; z++) {
                    boolean slime = SlimeChunks.slime(seed, x * 7, z * 7);
                    slimes += slime ? 1 : 0;
                    check(p, slime == p.gameSaysSlime(x * 7, z * 7), "the game does not agree about chunk " + x * 7 + " " + z * 7);
                }
            }
            check(p, slimes > 250 && slimes < 470, slimes + " of 3600 chunks are slime chunks");
            c.set(set("slime.radius"), "16");
            now = p.preview(false);
            check(p, now.size() > 60 && now.size() < 160, now.size() + " slime chunks drawn");
            for (RangeShape s : now) {
                check(p, p.gameSaysSlime((int) Math.floor((s.a + s.c) / 32), (int) Math.floor((s.b + s.d) / 32)), "a chunk without slimes is drawn");
            }
            int lines = now.get(0).segments.length;
            c.set(set("slime.look"), "grid");
            check(p, p.preview(false).get(0).segments.length == lines + 36, "the grid look draws no grid");
            c.set(set("slime.look"), "box");
            c.set(set("slime.height"), "top");
            now = p.preview(false);
            check(p, now.get(0).segments.length > lines && Math.abs(now.get(0).minY - 40) < 0.1, "the box look is not below Y 40");
            c.set(set("hud.enabled"), "true");
            int withSlime = texts(p.hudOps());
            int before = now.size();
            p.pressSlime(true);
            now = p.preview(false);
            check(p, c.slimeBest && now.size() == before + 1 && now.get(0).c - now.get(0).a == 48, "sneaking did not mark the best 3x3 chunks");
            check(p, texts(p.hudOps()) == withSlime + 1, "the HUD does not say where the best place is");
            c.set(set("slime.text"), "false"); // the title, and "nothing to show" instead of the first line
            check(p, texts(p.hudOps()) == withSlime, "the HUD's slime chunk lines can't be switched off");
            check(p, !c.setSeed("5"), "a seed can be typed over the one of your own world");
            p.pressSlime(true);
            p.pressSlime(false);
            check(p, !c.slimeShow && !c.slimeBest && p.preview(false).isEmpty(), "the slime chunk key did not switch them off");
            RangeConfig server = new RangeConfig(p.testDir());
            write(p.testDir(), "{\"seeds\":{\"server/a\":\"  \"}}");
            server.load();
            check(p, server.badValues.contains("seeds.server/a"), "an empty seed was not reported");
            server.enterWorld("server/a");
            check(p, server.setSeed("glacier"), "the seed of a server can't be typed");
            RangeConfig again = new RangeConfig(p.testDir());
            again.load();
            again.enterWorld("server/a");
            check(p, "glacier".equals(again.seed()) && again.slimes().seedNow(again) == "glacier".hashCode(), "the seed of a server was not saved");
            c.resetToDefaults();
            c.hintShown = true;
            p.openSettings("slime");
        });
        add(2, p -> {
            check(p, "slime".equals(p.settingsPage()), "the slime chunk page did not open");
            check(p, p.pressSettingsButton("rangesight.setting.slime.show.tip") && p.config().slimeShow, "the slime chunk page has no on/off button");
            p.config().resetToDefaults();
            p.config().hintShown = true;
        });
        // 1.13.0: nether portals: seen, linked like the game does it, planned, on the HUD, forgotten when they are gone, saved.
        add(60, p -> {
            RangeConfig c = p.config();
            c.setAll(false);
            c.portals().forget(c);
            p.closeScreen();   // the settings screen pauses the game, and then nothing gets built
            check(p, p.preview(false).isEmpty(), "portals are drawn without asking");
            int[] f = p.feet();
            portal = p.buildPortal(false, f[0] + 6, f[1] + 1, f[2] - 3, false);
            // One right at the matching spot, one 10 blocks further: the game takes the near one.
            p.buildPortal(true, Portals.match(portal[0] + 0.5, false) + 3, 60, Portals.match(portal[2] + 1, false), true);
            p.buildPortal(true, Portals.match(portal[0] + 0.5, false) - 9, 60, Portals.match(portal[2] + 1, false), true);
        });
        add(50, p -> {
            RangeConfig c = p.config();
            savedA = p.messages();
            p.pressPortals(false);
            check(p, c.portalsShow && p.messages() == savedA + 1, "the portals key did nothing");
        });
        add(80, p -> { // two rounds of looking for them
            RangeConfig c = p.config();
            check(p, c.portals().count(c, false) == 1 && c.portals().count(c, true) == 0, "seen " + c.portals().save());
            Portals.Portal here = c.portals().known(c).get(0);
            check(p, here.x == portal[0] && here.y == portal[1] && here.z == portal[2] && !here.alongX && here.width == 2 && here.height == 3,
                    "the portal at " + portal[0] + " " + portal[1] + " " + portal[2] + " was seen as " + here);
            check(p, c.portals().state(here, c.portals().known(c)) == Portals.NO_PARTNER, "a partner nobody has seen");
            check(p, p.preview(false).size() == 1, "one portal, " + p.preview(false).size() + " outlines");
            // What the player would have seen over there.
            int mx = here.matchX();
            int mz = here.matchZ();
            check(p, c.portals().load(c.world(), "portal nether " + (mx - 9) + " 60 " + mz + " x 2 3")
                    && c.portals().load(c.world(), "portal nether " + (mx + 3) + " 60 " + mz + " x 2 3"), "the Nether's portals can't be remembered");
            Portals.Portal to = c.portals().leadsTo(here, c.portals().known(c));
            check(p, to != null && to.x == mx + 3, "the portal leads to " + to);
            int[] game = p.gameSaysPortal(true, mx, here.y, mz);
            check(p, game == null || game.length == 3 && Math.abs(game[0] - to.x) <= 1 && game[2] == to.z && game[1] >= 60 && game[1] <= 62,
                    "the game leads to " + java.util.Arrays.toString(game) + ", not to " + to);
            game = p.gameSaysPortal(true, mx + 100, here.y, mz);
            check(p, game == null || game.length == 0, "the game looks further than 16 blocks in the Nether");
            p.log("Range Sight client self-test: nether portals " + (game == null ? "link by the rule of 1.12.2" : "link like the game says"));
            check(p, c.portals().state(here, c.portals().known(c)) == Portals.BOTH_WAYS, "the two portals don't link both ways");
            List<RangeShape> now = p.preview(false);
            check(p, now.size() == 6, "two matching spots with their areas, a portal and its line: " + now.size() + " outlines");
            c.set(set("portals.area"), "false");
            c.set(set("portals.links"), "false");
            check(p, p.preview(false).size() == 3, "the areas and lines can't be switched off");
            c.set(set("portals.count"), "1");
            check(p, p.preview(false).size() == 2, "the number of portals has no effect");
            c.set(set("hud.enabled"), "true");
            int all = texts(p.hudOps());
            c.set(set("portals.coords"), "false");
            check(p, texts(p.hudOps()) == all - 1, "the other dimension's coordinates can't be hidden");
            c.set(set("portals.text"), "false");
            check(p, texts(p.hudOps()) < all - 1, "the portal lines can't be hidden");
            p.pressPortals(true);
            check(p, c.portals().plan(c) != null && p.preview(false).size() == 2, "sneaking did not plan a portal");
            RangeConfig again = new RangeConfig(p.testDir());
            write(p.testDir(), "{\"seenPortals\":{\"server/a\":[\"portal nether 1 2 3 x 2 3\",\"portal moon 1 2 3 x 2 3\"],\"server/b\":7}}");
            again.load();
            check(p, again.badValues.contains("seenPortals.server/a") && again.badValues.contains("seenPortals.server/b"), "bad portals were not reported");
            again.enterWorld("server/a");
            RangeConfig third = new RangeConfig(p.testDir());
            third.load();
            third.enterWorld("server/a");
            check(p, third.portals().count(third, true) == 1, "the portals of a server were not saved");
            p.pressPortals(true);
            check(p, c.portals().plan(c) == null, "sneaking again did not remove the plan");
            p.breakPortal(portal[0], portal[1], portal[2], false);
        });
        add(2, p -> {
            RangeConfig c = p.config();
            check(p, c.portals().count(c, false) == 0 && c.portals().count(c, true) == 2, "the broken portal is still known: " + c.portals().save());
            p.pressPortals(false);
            check(p, !c.portalsShow && p.preview(false).isEmpty(), "the portals key did not switch them off");
            c.resetToDefaults();
            c.hintShown = true;
            p.openSettings("portals");
        });
        add(2, p -> {
            RangeConfig c = p.config();
            check(p, "portals".equals(p.settingsPage()), "the portals page did not open");
            check(p, p.pressSettingsButton("rangesight.setting.portals.show.tip") && c.portalsShow, "the portals page has no on/off button");
            check(p, p.pressSettingsButton("rangesight.portals.forget.tip") && c.portals().count(c, true) == 2, "one click forgot the portals");
            check(p, p.pressSettingsButton("rangesight.portals.forget.tip") && c.portals().known(c).isEmpty(), "the second click did not forget the portals");
            c.resetToDefaults();
            c.hintShown = true;
        });
        // Every settings page opens; the Reset button (pressed twice) resets.
        for (final String page : SettingsRows.PAGES) {
            add(10, p -> p.openSettings(page));
            add(1, p -> check(p, page.equals(p.settingsPage()), "settings page " + page + " did not open"));
        }
        add(2, p -> {
            p.config().set(set("hud.scale"), "200");
            p.config().applyPreset("high_contrast");
            check(p, p.pressSettingsButton("rangesight.settings.reset.tip"), "no Reset button");
        });
        add(2, p -> {
            check(p, !p.config().isAllDefault(), "Reset worked after one click (it should ask again first)");
            check(p, p.pressSettingsButton("rangesight.settings.reset.tip"), "no Reset button");
        });
        add(2, p -> {
            check(p, p.config().isAllDefault(), "the Reset button did not reset");
            p.closeScreen();
            p.log("live settings: colors, presets, opacity, ring, lines/particles, particle types, spacing, limit, HUD,"
                    + " scan speed, outline limit, nearest of each, messages, sounds, tip, quick menu, saved sets, picked blocks, previews and plans, slices, slime chunks, nether portals, settings pages, Reset OK");
        });
    }

    private static boolean hasRect(List<HudLayout.Op> ops) {
        for (HudLayout.Op op : ops) {
            if (!op.isText()) {
                return true;
            }
        }
        return false;
    }

    private static int texts(List<HudLayout.Op> ops) {
        int n = 0;
        for (HudLayout.Op op : ops) {
            if (op.isText()) {
                n++;
            }
        }
        return n;
    }

    /** Distinct text rows (compact mode draws one row in pieces). */
    private static int lines(List<HudLayout.Op> ops) {
        java.util.Set<Integer> ys = new java.util.HashSet<>();
        for (HudLayout.Op op : ops) {
            if (op.isText()) {
                ys.add(op.y1);
            }
        }
        return ys.size();
    }

    /** Every piece of the HUD lies inside the screen. */
    private static boolean inside(Probe p, RangeConfig c) {
        List<HudLayout.Op> ops = p.hudOps();
        float s = HudLayout.scale(c);   // after the layout: a HUD too big for the screen is drawn smaller
        for (HudLayout.Op op : ops) {
            int x2 = op.isText() ? op.x1 : op.x2;
            int y2 = op.isText() ? op.y1 : op.y2;
            if (op.x1 * s < -1 || op.y1 * s < -1 || x2 * s > p.guiWidth() + 1 || y2 * s > p.guiHeight() + 1) {
                return false;
            }
        }
        return true;
    }

    private static RangeShape own(List<RangeShape> shapes) {
        for (RangeShape s : shapes) {
            if (s.type == RangeType.CUSTOM) {
                return s;
            }
        }
        return null;
    }

    private static int mobSpheres(List<RangeShape> shapes) {
        int n = 0;
        for (RangeShape s : shapes) {
            if (s.type == RangeType.MOB_SPAWN) {
                n++;
            }
        }
        return n;
    }

    /** Spawners whose range is drawn (their spawn boxes don't count). */
    private static int spawners(List<RangeShape> shapes) {
        int n = 0;
        for (RangeShape s : shapes) {
            if (s.type == RangeType.SPAWNER && s.kind == RangeShape.Kind.SPHERE) {
                n++;
            }
        }
        return n;
    }

    private static RangeShape nearestSpawner(List<RangeShape> shapes) {
        for (RangeShape s : shapes) {
            if (s.type == RangeType.SPAWNER && s.kind == RangeShape.Kind.SPHERE) {
                return s;
            }
        }
        return null;
    }

    private static int beaconColor(List<RangeShape> shapes) {
        for (RangeShape s : shapes) {
            if (s.type == RangeType.BEACON) {
                return s.color;
            }
        }
        return 0;
    }

    private static void write(Path dir, String json) {
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve("rangesight.json"), json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String nested(String key, String value) {
        String[] parts = key.split("\\.");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            sb.append("{\"").append(part).append("\":");
        }
        sb.append(value);
        for (int i = 0; i < parts.length; i++) {
            sb.append('}');
        }
        return sb.toString();
    }
}
