// The game's own range rules for Bedrock Edition, and the outlines they make. No game code, so it is unit tested.
// A segment is [x1, y1, z1, x2, y2, z2].

/** Beacon reach for a pyramid of 1-4 levels (0 = not active). Bedrock reaches 1 block further north and west. */
export function beaconRange(levels) {
  return levels <= 0 ? 0 : Math.min(levels, 4) * 10 + 10;
}

/** Conduit reach for its number of frame blocks (under 16 = not active). */
export function conduitRange(frame) {
  return frame < 16 ? 0 : Math.floor(Math.min(frame, 42) / 7) * 16;
}

/** The 42 places around a conduit where frame blocks count. */
export const CONDUIT_FRAME = [];
for (let x = -2; x <= 2; x++) {
  for (let y = -2; y <= 2; y++) {
    for (let z = -2; z <= 2; z++) {
      const a = [Math.abs(x), Math.abs(y), Math.abs(z)];
      if (Math.max(...a) === 2 && a.includes(0)) CONDUIT_FRAME.push([x, y, z]);
    }
  }
}

export const SPAWNER_RANGE = 16;
export const TRIAL_RANGE = 14;
export const VAULT_RANGE = 4;
export const SHRIEKER_LISTEN = 8;
export const SHRIEKER_DARKNESS = 40;

/** Mob rules around a player for a simulation distance in chunks. chunks = 0: no chunk limit (distance 4 uses 44 blocks). */
export function mobRules(sim) {
  return sim <= 4 ? { min: 24, random: 32, max: 44, chunks: 0 } : { min: 24, random: 32, max: 128, chunks: sim - 1 };
}

/** How many straight pieces make a circle look round. */
export function circleSteps(radius) {
  return Math.max(12, Math.min(72, Math.round(6 * Math.sqrt(radius) + 8)));
}

/** A circle; plane is the axis it is flat on: "y" (level), "x" or "z" (standing). */
export function circle(cx, cy, cz, radius, plane = "y") {
  const n = circleSteps(radius);
  const at = (i) => {
    const a = (i % n) * 2 * Math.PI / n;
    const u = Math.cos(a) * radius;
    const v = Math.sin(a) * radius;
    if (plane === "y") return [cx + u, cy, cz + v];
    return plane === "x" ? [cx, cy + u, cz + v] : [cx + u, cy + v, cz];
  };
  const out = [];
  for (let i = 0; i < n; i++) out.push([...at(i), ...at(i + 1)]);
  return out;
}

/** Radius of a sphere's slice dy away from its middle (0 if outside). */
export function sliceRadius(radius, dy) {
  const d = radius * radius - dy * dy;
  return d <= 0 ? 0 : Math.sqrt(d);
}

/** One line, cut into pieces so far and near parts can have their own thickness. */
export function line(x1, y1, z1, x2, y2, z2, piece = 16) {
  const len = Math.hypot(x2 - x1, y2 - y1, z2 - z1);
  const n = Math.max(1, Math.ceil(len / piece));
  const at = (t) => [x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, z1 + (z2 - z1) * t];
  const out = [];
  for (let i = 0; i < n; i++) out.push([...at(i / n), ...at((i + 1) / n)]);
  return out;
}

export function rect(x1, z1, x2, z2, y) {
  return [...line(x1, y, z1, x2, y, z1), ...line(x2, y, z1, x2, y, z2),
    ...line(x2, y, z2, x1, y, z2), ...line(x1, y, z2, x1, y, z1)];
}

/** Every edge between a cell that is in the set and one that isn't, with straight runs joined. cells: [[x, z], ...] */
export function cellEdges(cells, size, ox, oz, y) {
  const set = new Set(cells.map(([x, z]) => x + "," + z));
  const rows = new Map();
  const add = (dir, side, fixed, along) => {
    const key = dir + side + "," + fixed;
    if (!rows.has(key)) rows.set(key, { dir, fixed, at: [] });
    rows.get(key).at.push(along);
  };
  for (const [x, z] of cells) {
    if (!set.has(x + "," + (z - 1))) add("x", "-", z, x);
    if (!set.has(x + "," + (z + 1))) add("x", "+", z + 1, x);
    if (!set.has((x - 1) + "," + z)) add("z", "-", x, z);
    if (!set.has((x + 1) + "," + z)) add("z", "+", x + 1, z);
  }
  const out = [];
  for (const { dir, fixed, at } of rows.values()) {
    at.sort((a, b) => a - b);
    for (let i = 0; i < at.length;) {
      let j = i;
      while (j + 1 < at.length && at[j + 1] === at[j] + 1) j++;
      const a = at[i] * size;
      const b = (at[j] + 1) * size;
      const f = fixed * size;
      out.push(...(dir === "x" ? line(ox + a, y, oz + f, ox + b, y, oz + f) : line(ox + f, y, oz + a, ox + f, y, oz + b)));
      i = j + 1;
    }
  }
  return out;
}

/** Cells within a number of steps (corners count double, like the game's chunk rule). */
export function diamond(steps) {
  const out = [];
  for (let x = -steps; x <= steps; x++) {
    for (let z = -steps; z <= steps; z++) if (Math.abs(x) + Math.abs(z) <= steps) out.push([x, z]);
  }
  return out;
}

/** The blocks to place for a round wall, as x, z steps from the middle block. */
export function blockCircle(radius) {
  const r2 = (radius + 0.5) ** 2;
  const inside = (x, z) => x * x + z * z < r2;
  const out = [];
  for (let x = -radius; x <= radius; x++) {
    for (let z = -radius; z <= radius; z++) {
      if (inside(x, z) && !(inside(x - 1, z) && inside(x + 1, z) && inside(x, z - 1) && inside(x, z + 1))) out.push([x, z]);
    }
  }
  return out;
}

/** What the particle needs for one segment. eye: where the player looks from (lines keep the same width on screen). */
export function segmentSpec(s, eye, thickness) {
  const dx = s[3] - s[0];
  const dy = s[4] - s[1];
  const dz = s[5] - s[2];
  const len = Math.hypot(dx, dy, dz) || 0.001;
  const mid = { x: (s[0] + s[3]) / 2, y: (s[1] + s[4]) / 2, z: (s[2] + s[5]) / 2 };
  // Distance to the nearest point of the piece, not its middle.
  const t = Math.max(0, Math.min(1, ((eye.x - s[0]) * dx + (eye.y - s[1]) * dy + (eye.z - s[2]) * dz) / (len * len)));
  const dist = Math.hypot(s[0] + dx * t - eye.x, s[1] + dy * t - eye.y, s[2] + dz * t - eye.z);
  const half = Math.max(0.02, dist * 0.0022) * thickness;
  // A line looks the same both ways. Pointing it east avoids the one direction (straight west) that can turn badly.
  const way = dx < 0 ? -1 : 1;
  return { mid, dir: { x: way * dx / len, y: way * dy / len, z: way * dz / len }, half: len / 2 + half * 0.5, width: half, dist };
}

/** "#RRGGBB" or "RRGGBB" to a number, or undefined. */
export function parseHex(text) {
  const m = /^\s*#?([0-9a-fA-F]{6})\s*$/.exec(String(text ?? ""));
  return m ? parseInt(m[1], 16) : undefined;
}

export const hex = (n) => "#" + n.toString(16).toUpperCase().padStart(6, "0");
