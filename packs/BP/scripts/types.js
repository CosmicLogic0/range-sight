// The ranges the add-on can show.
export const TYPES = {
  beacon: { name: "Beacons", icon: "textures/blocks/beacon", blocks: ["minecraft:beacon"],
    help: "How far a beacon's effects reach, from its pyramid size." },
  conduit: { name: "Conduits", icon: "textures/blocks/conduit_base", blocks: ["minecraft:conduit"],
    help: "Where a conduit gives Conduit Power, from its frame." },
  spawner: { name: "Spawners", icon: "textures/blocks/mob_spawner", blocks: ["minecraft:mob_spawner"],
    help: "How close you must be for a spawner to work, and where its mobs appear." },
  sculk: { name: "Sculk", icon: "textures/blocks/sculk_sensor_top",
    blocks: ["minecraft:sculk_sensor", "minecraft:calibrated_sculk_sensor", "minecraft:sculk_shrieker"],
    help: "How far sculk sensors and shriekers hear, and how far a shrieker's Darkness reaches." },
  trial: { name: "Trial spawners and vaults", icon: "textures/blocks/trial_spawner_top",
    blocks: ["minecraft:trial_spawner", "minecraft:vault"],
    help: "How close you must be for a trial spawner or a vault to wake up." },
  mobspawn: { name: "Mob spawning", icon: "textures/items/bone", spot: true,
    help: "Around the spot you stand on now: where mobs can't spawn, can spawn, and disappear." },
  custom: { name: "Your own range", icon: "textures/items/compass_item", spot: true,
    help: "Any size from 1 to 256 blocks around the block you stand on: /range custom 40" },
};

export const TYPE_IDS = Object.keys(TYPES);
export const SHAPES = ["sphere", "circle", "cylinder", "cube", "blocks"];
export const SHAPE_NAMES = ["Sphere", "Circle", "Cylinder", "Cube", "Blocks for a round wall"];

/** Which type a block belongs to. */
export const BLOCK_TYPE = {};
for (const id of TYPE_IDS) for (const b of TYPES[id].blocks ?? []) BLOCK_TYPE[b] = id;

// Same colors as the Java mod and plugin.
export const PRESETS = {
  default: { beacon: 0x55ffff, conduit: 0x3c8cff, spawner: 0xff5050, sculk: 0x1ed9c8, trial: 0xb06cff, mobspawn: 0xff7ac8, custom: 0xc8ff00 },
  colorblind: { beacon: 0x56b4e9, conduit: 0x0072b2, spawner: 0xd55e00, sculk: 0x009e73, trial: 0xcc79a7, mobspawn: 0x999999, custom: 0xffffff },
  contrast: { beacon: 0x00ffff, conduit: 0xffffff, spawner: 0xff0000, sculk: 0x00ff00, trial: 0xff00ff, mobspawn: 0xff9ec8, custom: 0xb0ffb0 },
};
export const PRESET_IDS = ["default", "colorblind", "contrast"];
export const PRESET_NAMES = ["Default", "Color-blind friendly", "High contrast"];
