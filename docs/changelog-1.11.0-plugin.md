## New
- **Slice view for round ranges:** `/range slice` draws round ranges at your height as the exact edge of the blocks in range, block by block, instead of a smooth circle. You see right away which blocks of your farm floor count and which don't. Works for spawners, conduits, raids, sculk, mob spawning distances, trial spawners and your own sphere or cylinder.
- **Keep it at one height:** `/range slice here` keeps it at the height you're at, `/range slice 64` at any height you type, and `/range slice follow` lets it move with you again.
- **More layers:** `/range set layers 2` adds slices above and below in a darker color (up to 3 on each side), and `/range set gap 4` sets how many blocks apart they are.
- **Its size:** the command tells you how wide the nearest range is at that height and how many blocks are in it. The summary above the hotbar shows it too.
- **A button in `/range menu`:** click to switch the slice on or off, right-click to keep it at your height.
- Server owners can change the defaults for everyone in config.yml.

## Improved
- `/range help`, tab completion and `/range settings` know the new command and settings.
- The slice is off until a player switches it on. Everything looks the same as before without it.

## Fixed
- Nothing was broken in 1.10.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.3.0 or newer.
