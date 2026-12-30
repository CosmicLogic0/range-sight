![Range Sight Plugin](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/header-1.2.0.png)

**Type /range. See the range.**

> ⚠️ **Requires [LogicLib Plugin](https://www.curseforge.com/minecraft/bukkit-plugins/logiclib-plugin) 0.3.0 or newer.** Put it in your `plugins` folder too. The CurseForge app adds it for you automatically.

Your players keep asking: is the spawner close enough? Does the beacon reach my house? Will the sculk sensor hear me? **Range Sight Plugin lets every player see the invisible ranges with one command**, no mods needed.

This is the **server plugin** version of [Range Sight](https://www.curseforge.com/minecraft/mc-mods/range-sight). Players don't install anything.

🆕 **New since 1.2.0:** your own range in any size, mob spawning distances around a spot you pick, village areas, a "nearest only" limit, and ranges come back after a restart.

---

🧩 **Only you see your outlines.** Each player turns on their own ranges, and the particle outlines are shown only to them, so nobody else's screen gets busy.

## 🔥 What it does

### 🔦 Beacon range
Shows the exact area a beacon's effects reach, from the ground up to the sky, based on how many pyramid levels it has.

### 🌊 Conduit range
Shows the sphere where a conduit gives Conduit Power, sized by its prismarine frame (Minecraft 1.13 and up).

### 🕷️ Spawner range
Shows the 16-block sphere a player has to be inside for a spawner to work, plus the box its mobs spawn in.

![A spawner's range as particles](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/plugin-particles-close.jpg)

### 🚩 Raid range
Shows the 96-block area around an active raid's center. Because the plugin runs on the server, this works for everyone (Minecraft 1.14 and up).

### 👂 Sculk ranges
Shows how far sculk sensors, calibrated sensors and shriekers can hear, and how far a shrieker's Darkness reaches (Minecraft 1.19 and up).

### 🗺️ Spawn chunks
Shows which chunks stay loaded around world spawn (up to Minecraft 1.21.8, since newer versions no longer have spawn chunks).

### ⏳ Trial spawners and vaults
Shows how close a player has to get before a trial spawner wakes up (14 blocks) or a vault opens (4 blocks). Minecraft 1.21 and up.

### 🏘️ Village areas
Shows exactly what Minecraft counts as a village: the 16-block sections with a claimed bed, workstation or bell, and the ones around them. That's also where a raid starts when someone with Bad Omen walks in. Minecraft 1.14 and up.

### 🧟 Mob spawning distances
Stand on a spot, like where you'll AFK, and type `/range mobspawn`. You see how mobs behave around you there: none spawn within 24 blocks, they may disappear past 32, and monsters always disappear past 128 (mobs with a name tag stay). The outlines stay on that spot while you walk away and build your farm.

### 📏 Your own range
Building something round, or keeping a farm 128 blocks away? `/range custom 40` draws a range of any size (1 to 256 blocks) around the block you stand on: a sphere, circle, cylinder or cube. It stays there while you build, or follows you if you like. `/range custom 10 blocks` marks exactly which blocks to place for a round tower.

### 🔭 Visible from far away
Outlines use long-distance particles of every type and size, so a 50-block beacon range shows completely, not just the part within 32 blocks of you. Server owners can turn this off in `config.yml`.

![Every range, its own color](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/ranges-plugin.png)

### 🧭 Quick menu and saved sets
`/range menu` opens a chest menu with a button for every range: click to switch it, right-click to show **only** that one. Save up to four sets of ranges, like one for your farm and one for your base, and switch between them with a click or `/range next`. `/range back` brings back what you had on before.

### 📐 Before you place it
Hold a beacon, conduit, spawner, sculk block, trial spawner or vault and look at a spot: its range is drawn right there before you place it, with the pyramid levels that are already under it. A line above the hotbar says how far it will reach and what it overlaps, or how many blocks are left to the next one. `/range plan` keeps that spot, so you can plan up to 8 beacons and only then start building.

### 🍰 Slice view for big ranges
`/range slice` draws round ranges at your height as the exact edge **block by block** instead of a smooth circle, so you see which blocks are in range and which aren't. `/range slice here` keeps it at one height to mark out a farm floor, and it tells you how wide the range is there and how many blocks are in it. Up to 3 more layers above and below can be added in `/range settings`.

### 🟢 Slime chunks (if the server owner allows it)
`/range slime` outlines the chunks around you where slimes spawn below Y 40, and says if you're in one or which way the nearest one is. `/range slime best` finds the best place for a slime farm: the square of 3x3 chunks with the most slime chunks near you. `/range slime 4` looks for a farm of 4x4 chunks. It's off until the owner sets `slime-chunks: true` in config.yml, because slime chunks give a bit of the world's seed away. A changed `seed-slime` in spigot.yml is used too.

### 🌀 Where nether portals link
Turn on `/range portal`, walk through a portal, and you're told how far the exit is from the exact matching spot. That spot is marked in the world, with the edge of the area where the game looks for a portal. `/range portal here` marks the place where you stand, so you can build the other portal in the right spot before the first one is lit. The line above the hotbar shows your place in the other dimension's coordinates.

### 🎯 Just this one
A base full of spawners and sensors gets busy. Look at one block, up to 64 blocks away and even through walls, and type `/range this` to see only its range. Do it on more blocks to compare them, `/range hide` one that's in the way, and `/range unhide` to get everything back.

### 🎨 Every player picks their own look
`/range settings` opens a clickable menu in chat. Each player can pick a color preset (**Default**, **Color-blind friendly** or **High contrast**) or their own color for each range, the particle type (dust, end rod, flame, happy villager or crit), its size, the spacing, how often outlines refresh, ring or full shapes, how many of each range to show (like only the nearest spawner), and an action-bar summary. Messages, compact mode and click sounds can be switched on or off. Choices are saved per player, and the ranges they had on come back after a restart.

![The /range settings menu](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/plugin-settings-menu.jpg)

![Every range with the color-blind friendly preset](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/plugin-colorblind.jpg)

### ⚡ Light on your server
Range blocks near each player are looked up every few seconds, not every tick, and only the closest ones are drawn.

![/range list in chat](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/plugin-chat-list.jpg)

## 🎮 Commands
| Command | What it does |
|---|---|
| **/range** | Every range on, or off if some are on |
| **/range beacon** | Beacon range on / off (also: `conduit`, `spawner`, `raid`, `sculk`, `spawnchunks`, `trial`, `village`, `mobspawn`) |
| **/range custom 40** | Your own range around the block you stand on: any size from 1 to 256, add `circle`, `blocks`, `cylinder` or `cube` for another shape |
| **/range all** | Every range on |
| **/range off** | Every range off |
| **/range menu** | A menu with every range and your saved sets |
| **/range only beacon** | Just that range, every other one off |
| **/range back** | The ranges you had on before |
| **/range save 1**, **/range use 1** | Saves the ranges that are on as a set (1 to 4), or shows that set |
| **/range next** | The next saved set |
| **/range this** | Only the range of the block you look at |
| **/range hide** | Hides the range of the block you look at |
| **/range unhide** | Every block's range again |
| **/range plan** | Keeps the range of the block in your hand where you look (again: takes it away) |
| **/range plan clear** | Takes all planned blocks away |
| **/range slice** | Round ranges cut at your height, exactly along the blocks in range (again: off) |
| **/range slice here**, **/range slice 64** | Keeps the slice at your height, or at the one you type (`follow` lets it move with you again) |
| **/range slime** | Slime chunks around you on / off, if the server allows it |
| **/range slime best**, **/range slime 4** | The best place for a slime farm, 3x3 chunks or the size you type |
| **/range portal** | Where nether portals link, on / off |
| **/range portal here**, **/range portal clear** | Marks the place where you stand and tells you its match, or removes the mark |
| **/range list** | Shows every range type, its color and whether it's on |
| **/range settings** | Your own settings, as a clickable menu in chat |
| **/range set &lt;setting&gt; &lt;value&gt;** | Changes one of your settings (like `/range set preset colorblind`) |
| **/range reset** | Puts your settings back to the server's defaults (asks you to confirm with `/range reset confirm` or a click) |
| **/range help** | Explains every command and range type |
| **/range reload** | Reloads `config.yml` (admins only) |

Permissions: `rangesight.use` and `rangesight.slime` (everyone has them by default) and `rangesight.admin` for `/range reload` (operators by default). A range your Minecraft version doesn't have says so instead of drawing nothing.

## 🔧 Settings for server owners
`plugins/RangeSight/config.yml` sets how far to look for range blocks, how many outlines each player gets, how often to look again, long-distance particles on or off, and every range's color. Change it and run `/range reload`. If the file gets a typo, it's kept as `config.yml.broken-<date>` and the defaults are used, so the plugin never stops working.

The `players:` section sets the limits for players' own settings: custom colors on or off, which particle types they may use, the biggest particle size, the smallest spacing, the fastest refresh, whether full shapes, sounds, portal links and slime chunks are allowed (slime chunks aren't until you say so), and the starting settings for new players. A bad value logs a warning and uses the default, and a player's setting outside your limits is brought back inside them.

## 📦 Requirements
- **Paper:** Minecraft 1.12.2, 1.16.5, 1.18.2, 1.19.2, 1.20.1, 1.21.1, 1.21.11, 26.1, 26.2, 26.3, 26.4 and 26.4.1 (one file for all of them)
- **Requires [LogicLib Plugin](https://www.curseforge.com/minecraft/bukkit-plugins/logiclib-plugin) 0.3.0 or newer** (shared code for my plugins). Without it, or with an older one, Range Sight Plugin doesn't start and says why in the console.
- Server only. Players don't need to install anything.
- Playing with Forge, NeoForge or Fabric instead? Get the mod: **[Range Sight](https://www.curseforge.com/minecraft/mc-mods/range-sight)**.

Source and bug reports: https://github.com/CosmicLogic0/range-sight

---

## ❤️ Support the plugin
![Help keep this mod alive](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/donate.png)

Range Sight is free. Donations keep it up to date with fixes, new Minecraft versions and new features. [Donate with PayPal](https://www.paypal.com/paypalme/DylanEMason) - any amount helps. Thank you!

---

## 🎮 The creator's server
**Logic Survival** (`play.logicsurvival.fyi`) is the survival server run by the maker of this plugin.

---

### 💬 Discord
Questions, bug reports or ideas? Join the CosmicLogic Discord: **[https://discord.gg/xD6zRFZ87P](https://discord.gg/xD6zRFZ87P)**
