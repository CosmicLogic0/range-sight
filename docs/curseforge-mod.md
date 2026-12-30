![Range Sight](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/header-1.2.0.png)

**Stop guessing. See the range.**

Is the spawner close enough to activate? Does the beacon reach your base? Will the sculk sensor hear you? Minecraft never shows you, so you guess, walk, count blocks and guess again. **Range Sight draws every invisible range right in your world.**

🆕 **New since 1.2.0:** your own range in any size, mob spawning distances around a spot you pick, village areas, a "nearest only" limit, and your ranges are remembered for every world and server.

---

🧩 **Works on any server.** Range Sight is client-side, so you can use it in single player and on servers that don't have it installed.

## 🔥 What it does

### 🔦 Beacon range
See the exact area your beacon's effects reach, from the ground up to the sky. Range Sight counts the pyramid levels for you, so a 1-level beacon shows 20 blocks and a full pyramid shows 50.

![A full beacon range drawn on a Superflat world](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-beacon-outside.jpg)

### 🌊 Conduit range
See the sphere where a conduit gives Conduit Power. The size comes from your prismarine frame, from 32 up to 96 blocks.

![A conduit's range](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-conduit.jpg)

### 🕷️ Spawner range
See the 16-block sphere you have to be inside for a spawner to work, plus the box its mobs can spawn in. Perfect for building mob farms and AFK spots.

![A spawner with its activation sphere and spawn box](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-spawner.jpg)

### 🚩 Raid range
See the 96-block area around a raid's center, so you know where raiders can come from (single player and LAN host).

### 👂 Sculk ranges
See how far a sculk sensor (8 blocks) and a calibrated sensor (16) can hear you, and both rings of a shrieker: the 8 blocks it listens to and the 40 blocks its Darkness reaches.

### 🗺️ Spawn chunks
See which chunks stay loaded around world spawn, for farms that keep running while you're away (Minecraft 1.12.2 to 1.21.8, since newer versions no longer have spawn chunks).

### ⏳ Trial spawners and vaults
See how close you have to get before a trial spawner wakes up (14 blocks) and before a vault opens for you (4 blocks). Minecraft 1.21 and newer, since older versions don't have these blocks.

![A trial spawner and a vault with their ranges](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-trial.jpg)

### 🏘️ Village areas
See exactly what Minecraft counts as a village: the 16-block sections with a claimed bed, workstation or bell, and the ones around them. That's also where a raid starts when someone with Bad Omen walks in (single player and LAN host; on 1.12.2 it's a circle around the doors).

### 🧟 Mob spawning distances
Stand on a spot, like where you'll AFK, and press **Numpad \***. You see how mobs behave around you there: none spawn within 24 blocks, they may disappear past 32, and monsters always disappear past 128 (mobs with a name tag stay). The outlines stay on that spot while you walk away and build your farm.

### 📏 Your own range
Building something round, or keeping a farm 128 blocks away? Press **Numpad /** to draw a range of any size (1 to 256 blocks) around the block you stand on. It stays there while you build, or follows you if you like. Pick a sphere, circle, cylinder or box on the **Extras** page, or the **block circle**: it shows exactly which blocks to place for a round tower.

![Every range, its own color and key](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/ranges.png)

### 📐 Before you place it
Hold a beacon, conduit, spawner, sculk block, trial spawner or vault and look at a spot: its range is drawn right there before you place it, with the pyramid levels that are already under it. A line above the hotbar says how far it will reach and what it overlaps, or how many blocks are left to the next one. **Numpad Enter** keeps that spot, so you can plan up to 8 beacons and only then start building.

### 🍰 Slice view for big ranges
A sphere of 128 blocks is hard to read as a ball of lines. The slice view cuts big round ranges at your height and draws the exact edge **block by block**, so you see which blocks are in range and which aren't. Lock it at one height to mark out a farm floor, add a grid of 4 blocks, or show more layers above and below. The HUD says how wide the range is there and how many blocks are in it. It's on the **Tools** page of the settings, and you can give it a key in Controls.

### 🟢 Slime chunks
Slimes spawn below Y 40 in one chunk out of ten. Range Sight outlines those chunks around you, says on the HUD if you're in one or how far and which way the nearest one is, and finds the **best place for a slime farm**: the square of 3x3 chunks (or any size from 1 to 8) with the most slime chunks near you, marked with a fence. Draw them at your feet, at Y 40, or as a box down to the bottom of the world. It works right away in your own worlds. On a server, type the seed on the **Slime chunks** page of the settings if you know it, or ask the owner to install [Range Sight Plugin](https://www.curseforge.com/minecraft/bukkit-plugins/range-sight).

### 🌀 Where nether portals link
You walk through your portal and come out at the wrong one? Turn on **Nether portals** (Tools page, or pick a key for it). Range Sight remembers the portals you come near and colors them: **green** if they link both ways, **orange** if the way back ends somewhere else, **gray** if no partner was seen. In the other dimension it marks the exact matching spot, with the area where the game looks for a portal around it. Sneak and press the key to plan a portal before you build it, and the HUD tells you where one on your spot would lead.

### 🎯 Just this one
A base full of spawners and sensors gets busy. Look at one block, up to 64 blocks away and even through walls, and press **Numpad Enter** to see only its range, with its size in blocks above the hotbar. Pick more blocks to compare them, sneak and press it to hide one that's in the way, and look at nothing to get everything back.

### 🧭 Quick menu and saved sets
Press **Numpad +** for one small menu with everything you switch while playing: every range with how many were found nearby, an **Only** button that shows just that one, **Go back** to what you had before, the HUD, lines or particles, and how far to look. Save up to four **sets** of ranges, like "farm" and "base", and go through them with **Numpad -**.

### ⚙️ Make it yours
Press **Numpad .** (or click **Config** in the mod list) to open the settings. Seven pages: **Ranges, Colors, Look, HUD, Behavior, Extras and Tools** (slice view, slime chunks and nether portals). Every change shows right away, and **Preview** hides the screen for a few seconds so you can see the result in your world. Hover any button to see what it does. Works on every version, 1.12.2 to 26.4.1.

![The Range Sight settings screen](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-settings.jpg)

### 🎨 Colors, including color-blind friendly
Every range has its own color, so you always know what you're looking at. Pick a preset (**Default**, **Color-blind friendly** or **High contrast**) or type any hex code for each range, the spawner boxes, the Darkness area and the chat messages.

![The Colors page with the color-blind friendly preset](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-settings-colors.jpg)

### ✨ Lines, particles or both
Draw outlines as clean lines, as particles, or both. Choose the particle type (dust, end rod, flame, happy villager or crit), its size, the spacing and how long it lasts. Lines get a width, a see-through level and an optional ring around you.

### 📊 HUD panel
Press **Numpad 9** for a small panel that lists which ranges are on, how many are nearby and the nearest one. Put it in any corner, move it, resize it, make it see-through, hide its background, pick which lines show, or switch to compact mode.

![The HUD panel in the top-left corner](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-hud.jpg)

### 🔧 Behavior
Set how far Range Sight looks, how often it updates, the most outlines to draw, how many of each range (like only the nearest spawner), chat messages on or off, and click sounds with a volume. Every key can be changed in Controls.

### ↩️ Reset to defaults
One button (click it twice, so you can't hit it by accident) puts every setting back the way it started. Which ranges are on is kept.

### ⚡ No lag
Range Sight looks for range blocks once a second, not every frame, and draws all the outlines in one go. Only the closest 48 are drawn. On a slow computer, lower the search distance, the update speed or the outline limit in the settings.

![Sculk ranges](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/gallery/mod-sculk.jpg)

### 💾 It remembers
Every world and server remembers which ranges you had on there (you can turn that off). Every setting is saved to `config/rangesight.json`, grouped by page, so you can also edit it by hand. Old files from 1.0 and 1.1 still work and look the same. A bad value (like `"lineWidth": "huge"`) gives a chat warning and uses the default for just that setting. If the whole file gets a typo, Range Sight keeps it (as `rangesight.json.broken-<date>`), starts with the defaults and tells you in chat. It never crashes or wipes your settings.

## 🎮 Controls
| Key | What it does |
|---|---|
| **Numpad 1** | Beacon range on / off |
| **Numpad 2** | Conduit range on / off |
| **Numpad 3** | Spawner range on / off |
| **Numpad 4** | Raid range on / off |
| **Numpad 5** | Sculk ranges on / off |
| **Numpad 6** | Spawn chunks on / off |
| **Numpad 7** | Trial spawner and vault ranges on / off |
| **Numpad 8** | Village area on / off |
| **Numpad \*** | Mob spawning distances around the spot you stand on, on / off |
| **Numpad /** | Your own range around the spot you stand on, on / off |
| **Numpad +** | Quick menu |
| **Numpad -** | Next saved set of ranges |
| **Numpad Enter** | Only the range of the block you look at (sneak: hide that one), or plan the block in your hand |
| **Numpad 0** | Every range on / off |
| **Numpad 9** | HUD panel on / off |
| **Numpad .** | Open the settings screen |
| *no key yet* | Slice view on / off (sneak: lock it at your height) |
| *no key yet* | Slime chunks on / off (sneak: the best place for a slime farm) |
| *no key yet* | Nether portal links on / off (sneak: plan a portal here) |

Change any key in Options → Controls → Key Binds. All ranges start off; the first time you join a world, a chat tip tells you which key shows them all.

Only the ranges your Minecraft version has get a key: conduits from 1.13, raids from 1.14, sculk from 1.17 (1.18.2 in this mod), trial spawners and vaults from 1.21, and spawn chunks up to 1.21.8.

## 📦 Requirements
- **Forge:** Minecraft 1.12.2, 1.16.5, 1.18.2, 1.19.2, 1.20.1, 1.21.1, 1.21.11, 26.1, 26.2, 26.3, 26.4 and 26.4.1
- **NeoForge:** Minecraft 1.20.1, 1.21.1, 1.21.11, 26.1, 26.2, 26.3, 26.4 and 26.4.1
- **Fabric:** Minecraft 1.16.5, 1.18.2, 1.19.2, 1.20.1, 1.21.1, 1.21.11, 26.1, 26.2, 26.3, 26.4 and 26.4.1, with [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api). [Mod Menu](https://www.curseforge.com/minecraft/mc-mods/modmenu) is optional and adds the **Config** button.
- **Paper:** want this on your server for everyone? Get **[Range Sight Plugin](https://www.curseforge.com/minecraft/bukkit-plugins/range-sight)**.
- Pick the file for your Minecraft version and loader on the Files tab.
- Client-side only. Install it on your own game; servers don't need it.

⚠️ Only the server knows where raids and villages are. In this mod those two ranges work in single player and when you host a LAN world. On servers, use Range Sight Plugin.

Source and bug reports: https://github.com/CosmicLogic0/range-sight

---

## ❤️ Support the mod
![Help keep this mod alive](https://raw.githubusercontent.com/CosmicLogic0/range-sight/main/docs/images/donate.png)

Range Sight is free. Donations keep the mod up to date with fixes, new Minecraft versions and new features. [Donate with PayPal](https://www.paypal.com/paypalme/DylanEMason) - any amount helps. Thank you!

---

## 🎮 The creator's server
**Logic Survival** (`play.logicsurvival.fyi`) is the survival server run by the maker of this mod. Range Sight does **not** add it, or anything else, to your server list. Want to visit? Add it yourself in Multiplayer.

---

### 💬 Discord
Questions, bug reports or ideas? Join the CosmicLogic Discord: **[https://discord.gg/xD6zRFZ87P](https://discord.gg/xD6zRFZ87P)**
