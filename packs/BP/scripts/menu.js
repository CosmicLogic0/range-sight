// The menus: made for touch, controller and keyboard.
import { system } from "@minecraft/server";
import { ActionFormData, FormCancelationReason, ModalFormData } from "@minecraft/server-ui";
import * as Prefs from "./prefs.js";
import * as Do from "./actions.js";
import * as Draw from "./draw.js";
import { hex, parseHex } from "./math.js";
import { PRESET_IDS, PRESET_NAMES, SHAPES, SHAPE_NAMES, TYPES, TYPE_IDS } from "./types.js";

/** Shows a form. Right after a command the chat is still open, so try again for a few seconds. */
async function show(form, player) {
  for (let i = 0; i < 20; i++) {
    let r;
    try {
      r = await form.show(player);
    } catch {
      return undefined; // the player left
    }
    if (r.cancelationReason !== FormCancelationReason.UserBusy) return r.canceled ? undefined : r;
    await system.waitTicks(10);
    if (!player.isValid) return undefined;
  }
  return undefined;
}

export async function main(player) {
  const prefs = Prefs.get(player);
  const form = new ActionFormData().title("Range Sight").body("Tap a range to turn it on or off.");
  for (const id of TYPE_IDS) {
    form.button(`${TYPES[id].name}\n${prefs.on[id] ? "§2ON" : "§8off"}`, TYPES[id].icon);
  }
  form.button("Turn everything off", "textures/ui/cancel")
    .button("Settings", "textures/ui/settings_glyph_color_2x")
    .button("Colors", "textures/ui/color_picker")
    .button("Help", "textures/ui/infobulb");
  const r = await show(form, player);
  if (!r) return;
  const id = TYPE_IDS[r.selection];
  if (id === "custom") {
    if (prefs.on.custom) Do.set(player, "custom", false);
    else await custom(player);
  } else if (id) {
    Do.toggle(player, id);
    if (id === "mobspawn" && Prefs.get(player).on.mobspawn) Do.say(player, "The lines stay around this spot. Turn it off and on to move them.");
    else await main(player);
  } else {
    const extra = [() => Do.all(player, false), () => settings(player), () => colors(player), () => Do.help(player)];
    await extra[r.selection - TYPE_IDS.length]();
  }
}

export async function custom(player) {
  const old = Prefs.get(player).spots.custom;
  const r = await show(new ModalFormData().title("Your own range")
    .textField("Size in blocks, 1 to 256 (from the block you stand on)", "40", { defaultValue: String(old?.r ?? 40) })
    .dropdown("Shape", SHAPE_NAMES, { defaultValueIndex: Math.max(0, SHAPES.indexOf(old?.shape)) })
    .submitButton("Show it"), player);
  if (!r) return;
  const size = Number(r.formValues[0]);
  if (!Number.isFinite(size) || size < 1 || size > 256) {
    Do.say(player, "§cThe size has to be a number from 1 to 256.");
    return;
  }
  Do.custom(player, size, SHAPES[r.formValues[1]]);
}

export async function settings(player) {
  const p = Prefs.get(player);
  const L = Prefs.LIMITS;
  const r = await show(new ModalFormData().title("Range Sight settings")
    .dropdown("Draw ranges with", ["Lines", "Dots (lighter)"], { defaultValueIndex: p.style })
    .slider("Thickness", ...L.thickness, { defaultValue: p.thickness })
    .toggle("Full round shapes (off: only the ring at your height)", { defaultValue: p.full })
    .toggle("Name and size above each block", { defaultValue: p.labels })
    .toggle("Tell me which ranges I'm standing in", { defaultValue: p.inside })
    .slider("Blocks to show at once (nearest first)", ...L.nearest, { defaultValue: p.nearest })
    .slider("How far to look for blocks (chunks)", ...L.search, { defaultValue: p.search })
    .slider("Your world's simulation distance (for mob spawning)", ...L.sim, { defaultValue: p.sim })
    .toggle("Sneak and use a spyglass to open the menu", { defaultValue: p.spyglass })
    .toggle("Reset all settings and colors", { defaultValue: false })
    .submitButton("Save"), player);
  if (!r) return;
  const [style, thickness, full, labels, inside, nearest, search, sim, spyglass, reset] = r.formValues;
  if (reset) {
    Prefs.reset(player);
  } else {
    Object.assign(p, { style, thickness, full, labels, inside, nearest, search, sim, spyglass });
    Prefs.save(player);
  }
  Draw.redraw(player);
  Do.say(player, reset ? "Settings are back to the defaults." : "Settings saved.");
}

export async function colors(player) {
  const p = Prefs.get(player);
  const form = new ModalFormData().title("Range Sight colors")
    .dropdown("Color set", PRESET_NAMES, { defaultValueIndex: PRESET_IDS.indexOf(p.preset) });
  for (const id of TYPE_IDS) {
    form.textField(`${TYPES[id].name} (empty: from the color set)`, "#RRGGBB", { defaultValue: p.colors[id] === undefined ? "" : hex(p.colors[id]) });
  }
  const r = await show(form.submitButton("Save"), player);
  if (!r) return;
  p.preset = PRESET_IDS[r.formValues[0]];
  const bad = [];
  TYPE_IDS.forEach((id, i) => {
    const text = String(r.formValues[i + 1] ?? "").trim();
    const c = parseHex(text);
    if (text && c === undefined) bad.push(TYPES[id].name);
    else if (c === undefined) delete p.colors[id];
    else p.colors[id] = c;
  });
  Prefs.save(player);
  Draw.redraw(player);
  Do.say(player, bad.length ? `Colors saved. §cNot a color like #55FFFF: ${bad.join(", ")}.` : "Colors saved.");
}
