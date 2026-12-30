## New
- **Only this block:** look at a beacon, conduit, spawner, sculk block, trial spawner or vault and type `/range this`. Only its range is shown. It works up to 64 blocks away and through walls.
- **Compare blocks:** use it on more blocks to add them, like two beacons to see where they meet. Use it on the same block again to take it away.
- **Hide this block:** `/range hide` hides just the one you look at, like the dungeon spawner under your base.
- **Everything back:** `/range unhide`.
- The message tells you what you picked and how many blocks it reaches, also for a range that is switched off.
- Two new buttons in `/range menu`: only the block you look at (right-click hides it), and every block again.

## Improved
- The summary above the hotbar says when only picked blocks are shown or some are hidden. `/range list` counts them.
- Picks are saved per player, also after a restart, and only count in the world they were made in. If a picked block is broken, the pick goes away by itself.
- Switching a range on or off shows whole ranges again. Hidden blocks stay hidden.

## Fixed
- Nothing was broken in 1.8.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.3.0 or newer.
