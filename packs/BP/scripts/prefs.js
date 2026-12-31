// Each player's choices, saved in the world with the player.
import { TYPES, TYPE_IDS, SHAPES, PRESETS, PRESET_IDS } from "./types.js";

const KEY = "rangesight:prefs";
const cache = new Map();

/** @type {Record<string, [number, number]>} */
export const LIMITS = { nearest: [1, 32], search: [2, 8], sim: [4, 12], thickness: [1, 5] };

export function defaults() {
  return { on: {}, style: 0, full: true, labels: true, inside: false, spyglass: true, thickness: 2,
    nearest: 8, search: 4, sim: 4, preset: "default", colors: {}, spots: {}, tip: false };
}

const int = (v, [lo, hi], def) => (Number.isFinite(v) ? Math.max(lo, Math.min(hi, Math.round(v))) : def);
const bool = (v, def) => (typeof v === "boolean" ? v : def);

/** Anything saved (or broken) to a complete, valid set of choices. */
export function clean(raw) {
  const d = defaults();
  const p = raw && typeof raw === "object" ? raw : {};
  const out = {
    ...d,
    style: p.style === 1 ? 1 : 0,
    full: bool(p.full, d.full), labels: bool(p.labels, d.labels), inside: bool(p.inside, d.inside),
    spyglass: bool(p.spyglass, d.spyglass), tip: bool(p.tip, d.tip),
    preset: PRESET_IDS.includes(p.preset) ? p.preset : d.preset,
  };
  for (const k of Object.keys(LIMITS)) out[k] = int(p[k], LIMITS[k], d[k]);
  for (const id of TYPE_IDS) {
    if (p.on?.[id] === true) out.on[id] = true;
    const c = p.colors?.[id];
    if (Number.isInteger(c) && c >= 0 && c <= 0xffffff) out.colors[id] = c;
    const s = p.spots?.[id];
    if (TYPES[id].spot && s && [s.x, s.y, s.z].every(Number.isFinite) && typeof s.dim === "string") {
      out.spots[id] = { x: s.x, y: s.y, z: s.z, dim: s.dim };
      if (id === "custom") {
        out.spots[id].r = int(s.r, [1, 256], 16);
        out.spots[id].shape = SHAPES.includes(s.shape) ? s.shape : "sphere";
      }
    }
    if (TYPES[id].spot && out.on[id] && !out.spots[id]) delete out.on[id];
  }
  return out;
}

export function get(player) {
  let p = cache.get(player.id);
  if (!p) {
    let raw;
    try {
      raw = JSON.parse(player.getDynamicProperty(KEY) ?? "{}");
    } catch {
      raw = {};
    }
    p = clean(raw);
    cache.set(player.id, p);
  }
  return p;
}

export function save(player) {
  player.setDynamicProperty(KEY, JSON.stringify(get(player)));
}

export function reset(player) {
  const old = get(player);
  cache.set(player.id, { ...defaults(), on: old.on, spots: old.spots, tip: old.tip });
  save(player);
}

export function forget(playerId) {
  cache.delete(playerId);
}

export function color(prefs, id) {
  return prefs.colors[id] ?? PRESETS[prefs.preset][id];
}
