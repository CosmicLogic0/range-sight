// Shows the lines to one player, as long thin particles that only they get.
import { MolangVariableMap, TextPrimitive, system, world } from "@minecraft/server";
import { segmentSpec } from "./math.js";
import * as Scan from "./scan.js";
import * as Prefs from "./prefs.js";
import { forBlock, forSpot } from "./outlines.js";
import { TYPES, TYPE_IDS } from "./types.js";

const FIXED_EVERY = 60; // ticks between redraws of the parts that don't move
const LIVE_EVERY = 16; // ... and of the ring at your height
const OVERLAP = 0.6; // seconds a line stays after its redraw, so nothing blinks
const SEE = 160; // blocks
export const MAX_PIECES = 1100; // per player at any time
const PER_TICK = 40; // per player

/** player id -> { queue, outlines, fixedAt, liveAt, labels: Map, stats } */
const states = new Map();
export const stats = { sent: 0, fallback: 0, failed: 0 };

export function state(player) {
  let s = states.get(player.id);
  if (!s) states.set(player.id, s = { queue: [], outlines: [], fixedAt: -999, liveAt: -999, labels: new Map() });
  return s;
}

export function redraw(player) {
  const s = state(player);
  s.fixedAt = s.liveAt = -999;
  s.queue = [];
}

function send(player, piece, style, thickness) {
  const eye = player.getHeadLocation();
  const p = segmentSpec(piece.s, eye, thickness);
  const v = new MolangVariableMap();
  const c = piece.rgb;
  v.setColorRGB("variable.color", { red: ((c >> 16) & 255) / 255, green: ((c >> 8) & 255) / 255, blue: (c & 255) / 255 });
  v.setFloat("variable.life", piece.life);
  v.setFloat("variable.len", style === 1 ? p.width * 2.5 : p.half);
  v.setFloat("variable.w", style === 1 ? p.width * 2.5 : p.width);
  v.setFloat("variable.dx", p.dir.x);
  v.setFloat("variable.dy", p.dir.y);
  v.setFloat("variable.dz", p.dir.z);
  const effect = style === 1 ? "rangesight:dot" : "rangesight:line";
  const offset = (o) => {
    v.setFloat("variable.ox", o.x);
    v.setFloat("variable.oy", o.y);
    v.setFloat("variable.oz", o.z);
  };
  stats.sent++;
  try {
    offset({ x: 0, y: 0, z: 0 });
    player.spawnParticle(effect, p.mid, v);
  } catch {
    // That spot isn't loaded or is above/below the world: start at the player and shift the line there.
    try {
      const l = player.location;
      offset({ x: p.mid.x - l.x, y: p.mid.y - l.y, z: p.mid.z - l.z });
      player.spawnParticle(effect, l, v);
      stats.fallback++;
    } catch {
      stats.failed++;
    }
  }
}

/** Dots: one at every end of a piece, long pieces get more. */
function dots(segments) {
  return segments.flatMap((s) => {
    const n = Math.max(1, Math.round(Math.hypot(s[3] - s[0], s[4] - s[1], s[5] - s[2]) / 4));
    return Array.from({ length: n }, (_, i) => {
      const at = (k) => s[k] + (s[k + 3] - s[k]) * (i + 0.5) / n;
      const [x, y, z] = [at(0), at(1), at(2)];
      return [x, y, z, x, y + 0.001, z];
    });
  });
}

function label(player, s, outlines, wanted) {
  const shapes = world.primitiveShapesManager;
  const keep = new Set();
  for (const o of wanted ? outlines : []) {
    keep.add(o.key);
    const old = s.labels.get(o.key);
    if (old?.text === o.label && old.rgb === o.rgb) continue;
    old?.shape.remove();
    const shape = new TextPrimitive({ dimension: player.dimension, ...o.at }, o.label);
    shape.visibleTo = [player];
    shape.depthTest = true;
    shape.maximumRenderDistance = 32;
    shape.color = { red: ((o.rgb >> 16) & 255) / 255, green: ((o.rgb >> 8) & 255) / 255, blue: (o.rgb & 255) / 255, alpha: 1 };
    shapes.addText(shape, player.dimension);
    s.labels.set(o.key, { shape, text: o.label, rgb: o.rgb });
  }
  for (const [k, l] of s.labels) {
    if (keep.has(k)) continue;
    l.shape.remove();
    s.labels.delete(k);
  }
}

/** Everything this player has switched on, nearest first. */
export function outlinesFor(player, prefs) {
  const dimension = player.dimension;
  const out = [];
  for (const id of TYPE_IDS) {
    const spot = prefs.spots[id];
    if (TYPES[id].spot && prefs.on[id] && spot?.dim === dimension.id) out.push(forSpot(id, spot, prefs));
  }
  let left = prefs.nearest;
  for (const b of Scan.nearby(dimension, player.location, prefs.search, (t) => prefs.on[t])) {
    if (left <= 0) break;
    let o;
    try {
      o = forBlock(dimension, b, prefs);
    } catch {
      continue; // part of it isn't loaded right now
    }
    if (!o) {
      Scan.remove(dimension, b);
      continue;
    }
    out.push(o);
    left--;
  }
  return out;
}

function pieces(s, player, prefs, live, max) {
  const y = Math.floor(player.location.y) + 0.1;
  const eye = player.getHeadLocation();
  const life = (live ? LIVE_EVERY : FIXED_EVERY) / 20 + OVERLAP;
  const out = [];
  for (const o of s.outlines) {
    for (const part of o.parts) {
      let segments = live ? part.live(y) : part.fixed;
      if (prefs.style === 1) segments = dots(segments);
      for (const seg of segments) {
        if (Math.hypot((seg[0] + seg[3]) / 2 - eye.x, (seg[1] + seg[4]) / 2 - eye.y, (seg[2] + seg[5]) / 2 - eye.z) < SEE) {
          out.push({ s: seg, rgb: part.rgb, life });
          if (out.length >= max) return out; // outlines are nearest first
        }
      }
    }
  }
  return out;
}

export function tick(player) {
  const prefs = Prefs.get(player);
  const s = state(player);
  const now = system.currentTick;
  if (s.dim !== player.dimension.id) {
    s.dim = player.dimension.id;
    label(player, s, [], false);
    redraw(player);
  }
  if (now - s.fixedAt >= FIXED_EVERY) {
    s.fixedAt = now;
    s.outlines = outlinesFor(player, prefs);
    label(player, s, s.outlines, prefs.labels);
    s.queue = pieces(s, player, prefs, false, MAX_PIECES);
    s.perTick = Math.max(4, Math.ceil(s.queue.length / (FIXED_EVERY - 10)));
  }
  if (now - s.liveAt >= LIVE_EVERY) {
    s.liveAt = now;
    const live = pieces(s, player, prefs, true, MAX_PIECES / 3);
    s.live = live;
    s.livePerTick = Math.ceil(live.length / (LIVE_EVERY - 4));
    if (prefs.inside) insideBar(player, s.outlines);
  }
  const batch = [...(s.live ?? []).splice(0, Math.min(PER_TICK, s.livePerTick ?? 0)),
    ...s.queue.splice(0, Math.min(PER_TICK, s.perTick ?? 0))];
  for (const piece of batch) send(player, piece, prefs.style, prefs.thickness / 2);
  return batch.length;
}

/** "Beacon: 50 blocks (12 to the edge)" above the hotbar for the ranges you stand in. */
export function insideText(player, outlines) {
  const p = player.location;
  const lines = [];
  for (const o of outlines) {
    const depth = o.parts[0]?.inside?.(p);
    if (depth > 0) lines.push(`§a${o.label}§7 (${Math.floor(depth)} to the edge)`);
  }
  return lines.slice(0, 3).join("\n");
}

function insideBar(player, outlines) {
  const text = insideText(player, outlines);
  if (text) player.onScreenDisplay.setActionBar(text);
}

export function clear(player) {
  const s = states.get(player.id);
  if (!s) return;
  label(player, s, [], false);
  s.queue = [];
  s.live = [];
  s.outlines = [];
}

export function forget(playerId) {
  const s = states.get(playerId);
  for (const l of s?.labels.values() ?? []) l.shape.remove();
  states.delete(playerId);
}

export function labelCount() {
  let n = 0;
  for (const s of states.values()) n += s.labels.size;
  return n;
}
