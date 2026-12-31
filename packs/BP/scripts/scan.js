// Finds range blocks near players. Looks at one chunk column at a time, at most a few per tick, and remembers the result.
import { BlockVolume, system, world } from "@minecraft/server";
import { BLOCK_TYPE } from "./types.js";

const KEEP = 300; // ticks before a chunk is looked at again
const PER_TICK = 2;
const ALL_BLOCKS = Object.keys(BLOCK_TYPE);
/** "dimension|cx|cz" -> { at, blocks: Map("x,y,z" -> {x, y, z, typeId}) } */
const chunks = new Map();

const chunkKey = (dim, cx, cz) => `${dim}|${cx}|${cz}`;
const blockKey = (l) => `${l.x},${l.y},${l.z}`;

function scanChunk(dimension, cx, cz) {
  const { min, max } = dimension.heightRange;
  const x = cx * 16;
  const z = cz * 16;
  const volume = new BlockVolume({ x, y: min, z }, { x: x + 15, y: max - 1, z: z + 15 });
  const blocks = new Map();
  for (const l of dimension.getBlocks(volume, { includeTypes: ALL_BLOCKS }, true).getBlockLocationIterator()) {
    const typeId = dimension.getBlock(l)?.typeId;
    if (BLOCK_TYPE[typeId]) blocks.set(blockKey(l), { x: l.x, y: l.y, z: l.z, typeId });
  }
  chunks.set(chunkKey(dimension.id, cx, cz), { at: system.currentTick, blocks });
}

/** Looks at the closest chunks that need it. views: [{ dimension, location, search }]. Returns how many it looked at. */
export function scanSome(views, limit = PER_TICK) {
  const now = system.currentTick;
  const todo = [];
  for (const { dimension, location, search } of views) {
    const pcx = Math.floor(location.x / 16);
    const pcz = Math.floor(location.z / 16);
    for (let dx = -search; dx <= search; dx++) {
      for (let dz = -search; dz <= search; dz++) {
        const old = chunks.get(chunkKey(dimension.id, pcx + dx, pcz + dz));
        if (!old || now - old.at > KEEP) todo.push([old ? 1000 : 0, dx * dx + dz * dz, dimension, pcx + dx, pcz + dz]);
      }
    }
  }
  todo.sort((a, b) => a[0] - b[0] || a[1] - b[1]);
  let done = 0;
  for (const [, , dimension, cx, cz] of todo) {
    if (done >= limit) break;
    if (!dimension.isChunkLoaded({ x: cx * 16, y: 0, z: cz * 16 })) continue;
    const old = chunks.get(chunkKey(dimension.id, cx, cz));
    if (old && now - old.at <= KEEP) continue; // another player's view already did it
    scanChunk(dimension, cx, cz);
    done++;
  }
  return done;
}

/** Known range blocks within `search` chunks, nearest first. */
export function nearby(dimension, location, search, wanted) {
  const pcx = Math.floor(location.x / 16);
  const pcz = Math.floor(location.z / 16);
  const out = [];
  for (let dx = -search; dx <= search; dx++) {
    for (let dz = -search; dz <= search; dz++) {
      const c = chunks.get(chunkKey(dimension.id, pcx + dx, pcz + dz));
      if (!c) continue;
      for (const b of c.blocks.values()) {
        if (wanted(BLOCK_TYPE[b.typeId])) {
          out.push({ ...b, d: Math.hypot(b.x + 0.5 - location.x, b.y + 0.5 - location.y, b.z + 0.5 - location.z) });
        }
      }
    }
  }
  return out.sort((a, b) => a.d - b.d);
}

export function remove(dimension, l) {
  chunks.get(chunkKey(dimension.id, Math.floor(l.x / 16), Math.floor(l.z / 16)))?.blocks.delete(blockKey(l));
}

export function add(dimension, l, typeId) {
  if (!BLOCK_TYPE[typeId]) return;
  chunks.get(chunkKey(dimension.id, Math.floor(l.x / 16), Math.floor(l.z / 16)))
    ?.blocks.set(blockKey(l), { x: l.x, y: l.y, z: l.z, typeId });
}

/** Forgets chunks nobody has looked at for a while. */
export function tidy() {
  const now = system.currentTick;
  for (const [k, c] of chunks) if (now - c.at > KEEP * 4) chunks.delete(k);
}

export function start() {
  world.afterEvents.playerPlaceBlock.subscribe((e) => add(e.dimension, e.block.location, e.block.typeId));
  world.afterEvents.playerBreakBlock.subscribe((e) => remove(e.dimension, e.block.location));
}
