## New
- **Slice view for big round ranges:** instead of a ball of lines, a big sphere is cut at your height and drawn as the exact edge of the blocks in range, block by block. You see right away which blocks of your farm floor count and which don't. Works for spawners, conduits, raids, mob spawning distances, trial spawners, the shrieker's Darkness and your own sphere or cylinder.
- **Lock it at one height:** the slice follows you up and down, or stays at the height you lock it at, so you can build above or below it. You can also type the height (-512 to 512).
- **More layers:** up to 3 extra slices above and below in a darker color, 1 to 32 blocks apart, to see how the range gets smaller.
- **A grid:** lines through the area every 4 blocks (4 squares to a chunk), for counting and spacing.
- **Its size:** the HUD shows how wide the nearest range is at this height and how many blocks are in it.
- **A key for it:** "Slice big round ranges" in Controls switches it on and off, and locks the height while you sneak. It has no key at first because every numpad key is taken, so pick one you like.
- A new **Slice** page in the settings with all of this, and a choice from which size on ranges are cut (16 blocks at first, so small ones stay whole).

## Improved
- The slice is only worked out again when you change height or the ranges change, so it costs next to nothing.
- The slice view is off until you switch it on. Everything looks the same as before without it.

## Fixed
- On Minecraft 1.12.2 the game log and crash reports said Range Sight 1.2.0. They show the real version now.

Tested automatically in a real game on every Minecraft version and loader before release.
