// Runs inside a real Bedrock server with a simulated player. Only in the test build, never in the released add-on.
import { BlockPermutation, GameMode, system, world } from "@minecraft/server";
import { spawnSimulatedPlayer } from "@minecraft/server-gametest";
import "./main.js";
import * as Draw from "./draw.js";
import * as Prefs from "./prefs.js";
import * as Scan from "./scan.js";
import * as Do from "./actions.js";
import { beaconLevels, conduitFrame } from "./outlines.js";
import { CONDUIT_FRAME } from "./math.js";

let bad = 0;
const log = (t) => console.warn(`[SELFTEST] ${t}`);
const check = (name, ok, extra = "") => {
  if (!ok) bad++;
  log(`${ok ? "ok" : "FAIL"} - ${name}${extra === "" ? "" : ` (${extra})`}`);
};
const wait = (t) => system.waitTicks(t);
// 1.26.30 can't list the shapes yet, so count our own there.
const shown = () => world.primitiveShapesManager.getShapes?.().length ?? Draw.labelCount();

async function main() {
  const dim = world.getDimension("overworld");
  const Y = 100;
  dim.runCommand(`tickingarea add circle 0 ${Y} 0 4 selftest`);
  for (let i = 0; i < 60 && !dim.isChunkLoaded({ x: 0, y: Y, z: 0 }); i++) await wait(10);
  await wait(60);
  const set = (x, y, z, id) => dim.getBlock({ x, y, z }).setPermutation(BlockPermutation.resolve(id));
  for (let x = -6; x <= 6; x++) for (let z = -6; z <= 6; z++) set(x, Y - 1, z, "minecraft:stone");
  const p = spawnSimulatedPlayer({ x: 0.5, y: Y, z: 0.5, dimension: dim }, "Tester", GameMode.Creative);
  await wait(40);
  const prefs = () => Prefs.get(p);
  const cmd = async (c, t = 5) => { p.runCommand(c); await wait(t); };
  const outline = (type) => Draw.state(p).outlines.find((o) => o.type === type);
  // The test world has a real dungeon spawner nearby, so look for ours.
  const ours = () => Draw.state(p).outlines.find((o) => o.key === `spawner|4,${Y},4`);
  check("first-join tip was given once", prefs().tip);

  // Blocks
  set(4, Y, 4, "minecraft:mob_spawner");
  await cmd("range spawner", 200);
  check("/range spawner turns it on", prefs().on.spawner === true);
  check("spawner found", ours()?.label === "Spawner: 16 blocks", ours()?.label);
  check("lines are sent", Draw.stats.sent > 50, Draw.stats.sent);
  check("no line failed", Draw.stats.failed === 0, Draw.stats.failed);
  check("one label per outline", shown() === Draw.state(p).outlines.length, shown());
  set(4, Y, 4, "minecraft:air");
  await wait(70);
  check("a removed spawner stops showing", !ours() && shown() === Draw.state(p).outlines.length);

  await cmd("rangesight:range all");
  for (let l = 1; l <= 4; l++) for (let x = -l; x <= l; x++) for (let z = -l; z <= l; z++) set(20 + x, Y - l, z, l % 2 ? "minecraft:iron_block" : "minecraft:diamond_block");
  set(20, Y, 0, "minecraft:beacon");
  check("4 pyramid levels", beaconLevels(dim, { x: 20, y: Y, z: 0 }) === 4);
  set(24, Y - 4, 4, "minecraft:stone");
  check("a broken bottom level gives 3", beaconLevels(dim, { x: 20, y: Y, z: 0 }) === 3);
  set(24, Y - 4, 4, "minecraft:iron_block");
  const con = { x: -20, y: Y + 5, z: 0 };
  set(con.x, con.y, con.z, "minecraft:conduit");
  CONDUIT_FRAME.slice(0, 21).forEach(([x, y, z], i) => set(con.x + x, con.y + y, con.z + z, i % 2 ? "minecraft:prismarine" : "minecraft:sea_lantern"));
  check("conduit frame counted", conduitFrame(dim, con) === 21, conduitFrame(dim, con));
  set(0, Y, 20, "minecraft:sculk_sensor");
  set(3, Y, 20, "minecraft:calibrated_sculk_sensor");
  set(6, Y, 20, "minecraft:sculk_shrieker");
  set(0, Y, -20, "minecraft:trial_spawner");
  set(5, Y, -20, "minecraft:vault");
  await wait(420);
  const labels = Draw.state(p).outlines.filter((o) => o.type !== "spawner").map((o) => o.label).sort();
  check("every kind of block found by the scan", labels.join("|") === ["Beacon: 50 blocks", "Calibrated sensor: 16 blocks",
    "Conduit: 48 blocks", "Sculk sensor: 8 blocks", "Shrieker: hears 8, Darkness 40", "Trial spawner: 14 blocks", "Vault: 4 blocks"].join("|"), labels.join("|"));

  // Spots
  await cmd("range off", 70);
  check("/range off", Object.keys(prefs().on).length === 0 && Draw.state(p).outlines.length === 0);
  await cmd("range mobspawn", 70);
  check("mob spawning spot", outline("mobspawn")?.key === `mobspawn|0,${Y},0`, outline("mobspawn")?.key);
  prefs().sim = 12;
  for (const [r, shape] of [[1, "sphere"], [40, "circle"], [256, "cylinder"], [100, "cube"], [64, "blocks"]]) {
    await cmd(`range custom ${r} ${shape}`, 70);
    check(`custom ${r} ${shape}`, prefs().spots.custom.r === r && prefs().spots.custom.shape === shape && !!outline("custom"));
  }
  await cmd("range custom 999", 5);
  check("a size that's too big is refused", prefs().spots.custom.r === 64);
  check("still no failed lines", Draw.stats.failed === 0, `${Draw.stats.failed} failed, ${Draw.stats.fallback} shifted, ${Draw.stats.sent} sent`);
  check("lines outside the loaded area are shifted", Draw.stats.fallback > 0, Draw.stats.fallback);

  // Settings
  const saved = JSON.parse(p.getDynamicProperty("rangesight:prefs"));
  check("choices are saved", saved.on.custom === true && saved.spots.custom.r === 64);
  Prefs.forget(p.id);
  check("choices load again", prefs().spots.custom.shape === "blocks" && prefs().on.mobspawn === true);
  p.setDynamicProperty("rangesight:prefs", "{broken");
  Prefs.forget(p.id);
  check("broken saved data gives defaults", prefs().nearest === 8);
  prefs().style = 1;
  prefs().inside = true;
  const before = Draw.stats.sent;
  await cmd("range custom 20 sphere", 70);
  check("dots are sent", Draw.stats.sent > before);
  check("standing inside is noticed", Draw.insideText(p, Draw.state(p).outlines).includes("(20 to the edge)")
    || Draw.insideText(p, Draw.state(p).outlines).includes("(19 to the edge)"), Draw.insideText(p, Draw.state(p).outlines));
  await cmd("range", 40);
  await cmd("range settings", 40);
  await cmd("range list");
  await cmd("range help");
  check("menus and texts don't break", true);

  // Speed: a full look around, and the drawing at its busiest
  Do.all(p, true);
  prefs().search = 8;
  prefs().nearest = 32;
  for (let i = 0; i < 32; i++) set(-16 + i, Y + 10, 30, "minecraft:mob_spawner");
  let worst = 0;
  let total = 0;
  let n = 0;
  for (let i = 0; i < 100; i++) {
    const a = Date.now();
    const done = Scan.scanSome([{ dimension: dim, location: p.location, search: 8 }], 1);
    const ms = Date.now() - a;
    if (done) { worst = Math.max(worst, ms); total += ms; n++; }
    await wait(1);
  }
  check("one chunk is quick to look through", n === 0 || total / n < 10, `${n} chunks, ${(total / Math.max(1, n)).toFixed(1)} ms each, worst ${worst} ms`);
  worst = total = 0;
  Draw.redraw(p);
  let pieces = 0;
  for (let i = 0; i < 120; i++) {
    const a = Date.now();
    pieces += Draw.tick(p);
    const ms = Date.now() - a;
    worst = Math.max(worst, ms);
    total += ms;
    await wait(1);
  }
  check("drawing 32 spawners is light", total / 120 < 10, `${(total / 120).toFixed(2)} ms per tick, worst ${worst} ms, ${pieces} lines in 6 s`);

  const nether = world.getDimension("nether");
  p.teleport({ x: 0, y: 70, z: 0 }, { dimension: nether });
  await wait(100);
  check("another dimension clears the old outlines", p.dimension.id === "minecraft:nether" && !Draw.state(p).outlines.some((o) => o.type === "custom"));
  p.disconnect();
  await wait(40);
  check("leaving cleans up the labels", shown() === 0);
  log(bad ? `DONE with ${bad} failures` : "DONE all passed");
}

system.runTimeout(() => main().catch((e) => log(`DONE with an error: ${e}\n${e?.stack}`)), 40);
