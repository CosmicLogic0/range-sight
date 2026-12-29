## New
- **Minecraft 26.4 and 26.4.1** on Forge, NeoForge and Fabric. Each has its own file.
- **Fabric:** Range Sight now runs on Fabric for Minecraft 1.16.5, 1.18.2, 1.19.2, 1.20.1, 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3. It needs **Fabric API**. With Mod Menu installed, the **Config** button opens the settings.
- **Make it yours:** a new settings screen with pages (Ranges, Colors, Look, HUD, Behavior). Open it with **Numpad .** or the **Config** button in the mod list. Every change shows right away, and **Preview** closes the screen for a few seconds so you can see the result in your world.
- **Colors:** pick a preset (Default, **Color-blind friendly**, High contrast) or type any hex code for each range, the spawner boxes, the darkness area and the chat messages.
- **Lines or particles:** draw outlines as lines, as particles, or both. You can choose the particle type (dust, end rod, flame, happy villager, crit), size, spacing, how long they last and a particle limit. You can also set the line width, see-through level and the ring around you.
- **HUD (Numpad 9):** a small panel that lists which ranges are on, how many are nearby and the nearest one. You can choose the corner, the offset, the size, the see-through level, background on or off, which lines show, and compact mode.
- **Behavior:** search distance, update speed, the most outlines to draw, chat messages on or off, the first-time tip, and click sounds with a volume control.
- **Reset to defaults** button (click twice so you can't hit it by accident). Your choice of which ranges are on is kept.

## Improved
- Every setting is also in `config/rangesight.json`, grouped by page. Old 1.0 and 1.1 config files still load, and nothing looks different until you change something.
- A bad value in the config file (like `"lineWidth": "huge"`) gives a chat warning and uses the default for just that setting. It never crashes or wipes your other settings.
- Hover any setting to see what it does.

## Fixed
- **Minecraft 26.3:** the default numpad keys did nothing, because 26.3 changed how keys are numbered. Numpad 0 to 9 and Numpad . work now. Keys you picked yourself are kept.

Tested automatically in a real game (client and server) on every file before release, including every setting: it works, a bad value falls back to the default, and Reset works.
