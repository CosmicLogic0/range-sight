## New
- **See a range before you place the block:** hold a beacon, conduit, spawner, sculk sensor, sculk shrieker, trial spawner or vault and look at a spot up to 32 blocks away. Its range is drawn right there, only for you.
- **The right size for a beacon:** the pyramid levels under that spot count. If nothing is built yet, you see what a full pyramid would reach, or pick the levels yourself with `/range set levels 2`. Conduits count their frame blocks the same way.
- **Overlap or gap:** a line above the hotbar says how far the block will reach, how many others of its kind it overlaps, or how many blocks are left to the next one.
- **Plan several spots:** `/range plan` keeps that range there. Plan up to 8, compare them, then build. The same command on the same spot takes it away, `/range plan clear` takes all of them away.
- **The others nearby:** while you hold such a block, the ranges of that kind that are there already are shown too. `/range set others off` hides them.
- Players can switch it off with `/range set preview off` or in `/range menu`. Server owners can change the default for everyone in config.yml.

## Improved
- `/range list` counts your planned blocks.
- A plan goes away by itself once the block is placed there and works.

## Fixed
- Nothing was broken in 1.9.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.3.0 or newer.
