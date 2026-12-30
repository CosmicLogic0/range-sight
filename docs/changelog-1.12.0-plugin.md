## New
- **Slime chunks:** `/range slime` outlines the chunks around you where slimes spawn below Y 40, and tells you if you're in one or how far and which way the nearest one is. The summary above the hotbar shows it too.
- **The best place for a slime farm:** `/range slime best` finds the square of 3x3 chunks with the most slime chunks near you, tells you where it is and marks it. `/range slime 4` does the same for a farm of 4x4 chunks (1 to 8).
- **The owner decides:** slime chunks follow from the world's seed, so this is off until you set `slime-chunks: true` under `players` in config.yml. You can also take the permission `rangesight.slime` away from some players.
- **Uses your spigot.yml:** if you changed `seed-slime`, for one world or for all of them, the right chunks are shown.
- **A button in `/range menu`:** click for slime chunks, right-click for the best farm spot.
- New settings in `/range settings`: how many chunks around you are shown (1 to 8) and the size of your farm.

## Improved
- `/range help` and tab completion know the new command where it's allowed.
- Players who only have slime chunks on don't make the server look for range blocks.

## Fixed
- Nothing this time.

Tested automatically on a real Paper server for every supported Minecraft version before release, and compared with the server's own slime chunks.
