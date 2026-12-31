// What the command and the menu do.
import * as Prefs from "./prefs.js";
import * as Draw from "./draw.js";
import { TYPES, TYPE_IDS } from "./types.js";

export const say = (player, text) => player.sendMessage(`§b[Range Sight]§r ${text}`);

function here(player) {
  const l = player.location;
  return { x: Math.floor(l.x), y: Math.floor(l.y), z: Math.floor(l.z), dim: player.dimension.id };
}

export function set(player, id, on, quiet = false) {
  const prefs = Prefs.get(player);
  if (on) {
    prefs.on[id] = true;
    if (id === "mobspawn") prefs.spots.mobspawn = here(player);
    if (id === "custom") prefs.spots.custom = { ...here(player), r: prefs.spots.custom?.r ?? 16, shape: prefs.spots.custom?.shape ?? "sphere" };
  } else {
    delete prefs.on[id];
  }
  Prefs.save(player);
  Draw.redraw(player);
  if (!quiet) say(player, `${TYPES[id].name}: ${on ? "§aon" : "§coff"}`);
}

export function toggle(player, id, quiet) {
  set(player, id, !Prefs.get(player).on[id], quiet);
}

export function custom(player, r, shape) {
  const prefs = Prefs.get(player);
  prefs.on.custom = true;
  prefs.spots.custom = { ...here(player), r: Math.max(1, Math.min(256, Math.round(r))), shape: shape ?? prefs.spots.custom?.shape ?? "sphere" };
  Prefs.save(player);
  Draw.redraw(player);
  say(player, `Your own range: §a${prefs.spots.custom.r} blocks§r (${prefs.spots.custom.shape}) around the block you stand on.`);
}

/** Every range that comes from a block on, or every range off. */
export function all(player, on) {
  const prefs = Prefs.get(player);
  if (on) {
    for (const id of TYPE_IDS) if (!TYPES[id].spot) prefs.on[id] = true;
  } else {
    prefs.on = {};
  }
  Prefs.save(player);
  Draw.redraw(player);
  say(player, on ? "Every block range is §aon§r." : "Every range is §coff§r. The last lines fade in a few seconds.");
}

export function list(player) {
  const prefs = Prefs.get(player);
  say(player, "Your ranges:\n" + TYPE_IDS.map((id) => `${prefs.on[id] ? "§aon " : "§8off"}§r ${TYPES[id].name} §7(/range ${id})`).join("\n"));
}

export function help(player) {
  say(player, ["§b/range§r opens the menu. You can also sneak and use a spyglass.",
    "§b/range beacon§r turns one range on or off.",
    "§b/range custom 40 circle§r draws your own range (sphere, circle, cylinder, cube, blocks).",
    "§b/range all§r, §b/range off§r, §b/range list§r, §b/range settings§r",
    ...TYPE_IDS.map((id) => `§b${id}§r: ${TYPES[id].help}`)].join("\n"));
}
