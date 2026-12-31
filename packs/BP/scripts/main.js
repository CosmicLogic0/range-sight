// Range Sight for Minecraft Bedrock. Copyright (c) 2026 CosmicLogic. All Rights Reserved.
import { CommandPermissionLevel, CustomCommandParamType, CustomCommandStatus, Player, system, world } from "@minecraft/server";
import * as Scan from "./scan.js";
import * as Draw from "./draw.js";
import * as Prefs from "./prefs.js";
import * as Do from "./actions.js";
import * as Menu from "./menu.js";
import { SHAPES, TYPES, TYPE_IDS } from "./types.js";

export const VERSION = "1.0.0";

export function run(player, what, size, shape) {
  if (what === undefined || what === "menu") return Menu.main(player);
  if (what === "all") return Do.all(player, true);
  if (what === "off") return Do.all(player, false);
  if (what === "list") return Do.list(player);
  if (what === "help") return Do.help(player);
  if (what === "settings") return Menu.settings(player);
  if (what === "colors") return Menu.colors(player);
  if (what === "custom" && size !== undefined) {
    if (size < 1 || size > 256) return Do.say(player, "§cThe size has to be 1 to 256.");
    return Do.custom(player, size, shape);
  }
  if (what === "custom" && !Prefs.get(player).on.custom) return Menu.custom(player);
  return Do.toggle(player, what);
}

system.beforeEvents.startup.subscribe(({ customCommandRegistry: commands }) => {
  commands.registerEnum("rangesight:action", [...TYPE_IDS, "all", "off", "list", "settings", "colors", "help"]);
  commands.registerEnum("rangesight:shape", SHAPES);
  commands.registerCommand({
    name: "rangesight:range",
    description: "See beacon, conduit, spawner, sculk and other ranges",
    permissionLevel: CommandPermissionLevel.Any,
    cheatsRequired: false,
    optionalParameters: [
      { name: "rangesight:action", type: CustomCommandParamType.Enum },
      { name: "size", type: CustomCommandParamType.Integer },
      { name: "rangesight:shape", type: CustomCommandParamType.Enum },
    ],
  }, (origin, what, size, shape) => {
    const player = origin.sourceEntity;
    if (!(player instanceof Player)) return { status: CustomCommandStatus.Failure, message: "Only players can use /range." };
    system.run(() => run(player, what, size, shape));
    return { status: CustomCommandStatus.Success };
  });
});

world.afterEvents.itemUse.subscribe(({ source, itemStack }) => {
  if (itemStack.typeId === "minecraft:spyglass" && source.isSneaking && Prefs.get(source).spyglass) Menu.main(source);
});

world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  const prefs = Prefs.get(player);
  if (prefs.tip) return;
  prefs.tip = true;
  Prefs.save(player);
  Do.say(player, "See the hidden ranges in your world: type §b/range§r, or sneak and use a spyglass.");
});

world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  Draw.forget(playerId);
  Prefs.forget(playerId);
});

let warned = false;
system.runInterval(() => {
  const views = [];
  for (const player of world.getAllPlayers()) {
    try {
      const prefs = Prefs.get(player);
      const on = TYPE_IDS.filter((id) => prefs.on[id]);
      if (!on.length) {
        Draw.clear(player);
        continue;
      }
      if (on.some((id) => !TYPES[id].spot)) views.push({ dimension: player.dimension, location: player.location, search: prefs.search });
      Draw.tick(player);
    } catch (e) {
      if (!warned) console.warn(`[Range Sight] ${e}\n${e?.stack}`);
      warned = true;
    }
  }
  if (views.length) Scan.scanSome(views);
}, 1);
system.runInterval(Scan.tidy, 1200);
Scan.start();
world.afterEvents.worldLoad.subscribe(() => console.info(`[Range Sight] ${VERSION} loaded`));
