// Works out each range from the real blocks and turns it into lines.
import * as M from "./math.js";
import { BLOCK_TYPE } from "./types.js";
import { color } from "./prefs.js";

const PYRAMID = new Set(["iron", "gold", "diamond", "emerald", "netherite"].map((m) => `minecraft:${m}_block`));
const FRAME = new Set(["minecraft:prismarine", "minecraft:dark_prismarine", "minecraft:prismarine_bricks", "minecraft:sea_lantern"]);

export function beaconLevels(dimension, b) {
  for (let level = 1; level <= 4; level++) {
    for (let x = -level; x <= level; x++) {
      for (let z = -level; z <= level; z++) {
        const l = { x: b.x + x, y: b.y - level, z: b.z + z };
        if (l.y < dimension.heightRange.min || !PYRAMID.has(dimension.getBlock(l)?.typeId)) return level - 1;
      }
    }
  }
  return 4;
}

export function conduitFrame(dimension, b) {
  const { min, max } = dimension.heightRange;
  return M.CONDUIT_FRAME.filter(([x, y, z]) => b.y + y >= min && b.y + y < max
    && FRAME.has(dimension.getBlock({ x: b.x + x, y: b.y + y, z: b.z + z })?.typeId)).length;
}

const darker = (c) => ((c >> 1) & 0x7f7f7f);
const lighter = (c) => (((c >> 1) & 0x7f7f7f) + 0x7f7f7f);

/** A sphere: `fixed` stays put, `live(y)` is the ring at the player's height. */
function sphere(c, r, rgb, full) {
  const fixed = full
    ? [...M.circle(c.x, c.y, c.z, r), ...M.circle(c.x, c.y, c.z, r, "x"), ...M.circle(c.x, c.y, c.z, r, "z")]
    : [];
  return {
    rgb, fixed,
    live: (y) => {
      const s = M.sliceRadius(r, y - c.y);
      return s < 0.5 ? [] : M.circle(c.x, y, c.z, s);
    },
    inside: (p) => r - Math.hypot(p.x - c.x, p.y - c.y, p.z - c.z),
  };
}

function box(x1, z1, x2, z2, bottom, top, rgb) {
  return {
    rgb, fixed: M.rect(x1, z1, x2, z2, bottom),
    live: (y) => {
      if (y < bottom || y > top) return [];
      const a = Math.max(bottom, y - 24);
      const b = Math.min(top, y + 24);
      return [...M.rect(x1, z1, x2, z2, y),
        ...[[x1, z1], [x2, z1], [x2, z2], [x1, z2]].flatMap(([x, z]) => M.line(x, a, z, x, b, z))];
    },
    inside: (p) => Math.min(p.x - x1, x2 - p.x, p.z - z1, z2 - p.z, p.y - bottom, top - p.y),
  };
}

/** One block's outline: { key, type, label, at, parts } or undefined if the block is gone. */
export function forBlock(dimension, b, prefs) {
  if (dimension.getBlock(b)?.typeId !== b.typeId) return undefined;
  const type = BLOCK_TYPE[b.typeId];
  const rgb = color(prefs, type);
  const c = { x: b.x + 0.5, y: b.y + 0.5, z: b.z + 0.5 };
  const out = { key: `${type}|${b.x},${b.y},${b.z}`, type, rgb, at: { x: c.x, y: b.y + 1.6, z: c.z }, parts: [], label: "" };
  if (type === "beacon") {
    const levels = beaconLevels(dimension, b);
    const r = M.beaconRange(levels);
    out.label = r ? `Beacon: ${r} blocks` : "Beacon: no pyramid yet";
    // Bedrock's beacon reaches one block further to the north and west.
    if (r) out.parts.push(box(b.x - r - 1, b.z - r - 1, b.x + r + 1, b.z + r + 1, b.y - r, dimension.heightRange.max + r, rgb));
  } else if (type === "conduit") {
    const frame = conduitFrame(dimension, b);
    const r = M.conduitRange(frame);
    out.label = r ? `Conduit: ${r} blocks` : `Conduit: ${frame} of 16 frame blocks`;
    if (r) out.parts.push(sphere(c, r, rgb, prefs.full));
  } else if (type === "spawner") {
    out.label = `Spawner: ${M.SPAWNER_RANGE} blocks`;
    out.parts.push(sphere(c, M.SPAWNER_RANGE, rgb, prefs.full));
    // Bedrock spawns mobs in a diamond of 4 blocks, 1 block up and down.
    const area = M.diamond(4);
    out.parts.push({ rgb: lighter(rgb), fixed: [b.y - 1, b.y + 2].flatMap((y) => M.cellEdges(area, 1, b.x, b.z, y)), live: () => [] });
  } else if (b.typeId === "minecraft:sculk_shrieker") {
    out.label = `Shrieker: hears ${M.SHRIEKER_LISTEN}, Darkness ${M.SHRIEKER_DARKNESS}`;
    out.parts.push(sphere(c, M.SHRIEKER_LISTEN, rgb, prefs.full), sphere(c, M.SHRIEKER_DARKNESS, darker(rgb), prefs.full));
  } else if (type === "sculk") {
    const r = b.typeId === "minecraft:calibrated_sculk_sensor" ? 16 : 8;
    out.label = `${r === 16 ? "Calibrated sensor" : "Sculk sensor"}: ${r} blocks`;
    out.parts.push(sphere(c, r, rgb, prefs.full));
  } else {
    const vault = b.typeId === "minecraft:vault";
    const r = vault ? M.VAULT_RANGE : M.TRIAL_RANGE;
    out.label = `${vault ? "Vault" : "Trial spawner"}: ${r} blocks`;
    out.parts.push(sphere(c, r, rgb, prefs.full));
  }
  return out;
}

/** The outline around a spot the player picked. */
export function forSpot(type, spot, prefs) {
  const rgb = color(prefs, type);
  const c = { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 };
  const out = { key: `${type}|${spot.x},${spot.y},${spot.z}`, type, rgb, at: { x: c.x, y: spot.y + 1.6, z: c.z }, parts: [], label: "" };
  if (type === "mobspawn") {
    const m = M.mobRules(prefs.sim);
    out.label = `Mobs: none within ${m.min}, all gone past ${m.max}`;
    out.parts.push(sphere(c, m.min, lighter(rgb), prefs.full), sphere(c, m.random, rgb, false));
    if (!m.chunks || m.chunks * 16 >= m.max) out.parts.push(sphere(c, m.max, darker(rgb), prefs.full));
    if (m.chunks) {
      const ox = Math.floor(spot.x / 16) * 16;
      const oz = Math.floor(spot.z / 16) * 16;
      const cells = M.diamond(m.chunks);
      out.parts.push({ rgb: darker(rgb), fixed: [], live: (y) => M.cellEdges(cells, 16, ox, oz, y) });
    }
    return out;
  }
  const { r, shape } = spot;
  out.label = `Your range: ${r} block${r === 1 ? "" : "s"}`;
  if (shape === "sphere") {
    out.parts.push(sphere(c, r, rgb, prefs.full));
  } else if (shape === "circle") {
    out.parts.push({ rgb, fixed: M.circle(c.x, spot.y + 0.05, c.z, r), live: () => [],
      inside: (p) => r - Math.hypot(p.x - c.x, p.z - c.z) });
  } else if (shape === "cylinder") {
    out.parts.push({ rgb, fixed: M.circle(c.x, spot.y + 0.05, c.z, r),
      live: (y) => (Math.abs(y - spot.y) < 1 ? [] : M.circle(c.x, y, c.z, r)),
      inside: (p) => r - Math.hypot(p.x - c.x, p.z - c.z) });
  } else if (shape === "cube") {
    const [x1, z1, x2, z2] = [spot.x - r, spot.z - r, spot.x + r + 1, spot.z + r + 1];
    const cube = box(x1, z1, x2, z2, spot.y - r, spot.y + r + 1, rgb);
    cube.fixed.push(...M.rect(x1, z1, x2, z2, spot.y + r + 1));
    out.parts.push(cube);
  } else {
    out.parts.push({ rgb, fixed: M.cellEdges(M.blockCircle(r), 1, spot.x, spot.z, spot.y + 0.05), live: () => [],
      inside: (p) => r + 0.5 - Math.hypot(p.x - c.x, p.z - c.z) });
  }
  return out;
}
