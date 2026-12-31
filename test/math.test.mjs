import test from "node:test";
import assert from "node:assert/strict";
import * as M from "../packs/BP/scripts/math.js";

test("beacon and conduit sizes", () => {
  assert.deepEqual([0, 1, 2, 3, 4].map(M.beaconRange), [0, 20, 30, 40, 50]);
  assert.deepEqual([0, 15, 16, 20, 21, 28, 35, 41, 42].map(M.conduitRange), [0, 0, 32, 32, 48, 64, 80, 80, 96]);
  assert.equal(M.CONDUIT_FRAME.length, 42);
});
test("mob rules follow the simulation distance", () => {
  assert.deepEqual(M.mobRules(4), { min: 24, random: 32, max: 44, chunks: 0 });
  assert.deepEqual(M.mobRules(6), { min: 24, random: 32, max: 128, chunks: 5 });
});
test("circles are closed, round and close to the real edge", () => {
  for (const r of [1, 4, 16, 96, 256]) {
    const c = M.circle(10, 5, -3, r);
    c.forEach((s, i) => {
      assert.deepEqual(s.slice(3), c[(i + 1) % c.length].slice(0, 3));
      assert.ok(Math.abs(Math.hypot(s[0] - 10, s[2] + 3) - r) < 1e-9);
      const mid = Math.hypot((s[0] + s[3]) / 2 - 10, (s[2] + s[5]) / 2 + 3);
      assert.ok(r - mid < 0.35, `r ${r} off by ${r - mid}`);
    });
  }
});
test("cell outlines: right length, runs joined", () => {
  const len = (segs) => segs.reduce((n, s) => n + Math.hypot(s[3] - s[0], s[5] - s[2]), 0);
  assert.equal(M.cellEdges([[0, 0]], 1, 0, 0, 0).length, 4);
  assert.equal(M.cellEdges([[0, 0], [1, 0], [2, 0]], 1, 0, 0, 0).length, 4);
  assert.equal(M.diamond(4).length, 41);
  assert.equal(len(M.cellEdges(M.diamond(4), 1, 0, 0, 0)), 36);
  assert.equal(len(M.cellEdges(M.diamond(3), 16, 0, 0, 0)), 28 * 16);
});
test("block circle has no gaps and the right width", () => {
  for (const r of [1, 5, 10, 40]) {
    const cells = M.blockCircle(r);
    assert.equal(Math.max(...cells.map((c) => c[0])), r);
    const set = new Set(cells.map(String));
    for (const [x, z] of cells) {
      let n = 0;
      for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) if ((a || b) && set.has(String([x + a, z + b]))) n++;
      assert.ok(n >= 2, `gap at ${x},${z} r ${r}`);
    }
  }
});
test("segments: middle, direction, thickness by distance", () => {
  const near = M.segmentSpec([0, 0, 0, 10, 0, 0], { x: 5, y: 1, z: 0 }, 1);
  const far = M.segmentSpec([0, 0, 0, 10, 0, 0], { x: 5, y: 100, z: 0 }, 1);
  assert.deepEqual(near.mid, { x: 5, y: 0, z: 0 });
  assert.deepEqual(near.dir, { x: 1, y: 0, z: 0 });
  assert.equal(near.width, 0.02);
  assert.ok(Math.abs(far.width - 0.22) < 1e-9);
});
test("colors", () => {
  assert.equal(M.parseHex("#55ffFF"), 0x55ffff);
  assert.equal(M.parseHex(" 55FFFF "), 0x55ffff);
  for (const bad of ["", "red", "#12345", "#1234567", undefined]) assert.equal(M.parseHex(bad), undefined);
  assert.equal(M.hex(0x00ff10), "#00FF10");
});
test("the particles stretch along the line the way the game expects", async () => {
  const { readFileSync } = await import("node:fs");
  const c = JSON.parse(readFileSync(new URL("../packs/RP/particles/line.json", import.meta.url))).particle_effect.components;
  const b = c["minecraft:particle_appearance_billboard"];
  assert.deepEqual(b.size, ["variable.len", "variable.w"]); // the first size is the one along the direction
  assert.equal(b.facing_camera_mode, "lookat_direction");
  assert.equal(b.direction.mode, "custom"); // the docs say "custom_direction", the game's own files use "custom"
});
