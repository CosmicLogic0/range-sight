## New
- **Your own range:** `/range custom 40` draws a range of any size around the block you stand on, from 1 to 256 blocks. Handy for round builds, or to see how far away a farm has to be. Add a shape if you like: `/range custom 40 circle` or `/range custom 40 cube` (a sphere if you don't).
- It stays on that spot while you walk away and build, and comes back after a restart. Type the command again to move it, or `/range custom` to switch it off.
- The size and shape are in `/range settings` too, and it has its own color (`color.custom`).
- **Server owners:** `players.max-radius` in `config.yml` sets the biggest range players may make.

## Improved
- Old `config.yml` and player files keep working.

## Fixed
- Nothing was broken in 1.6.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.3.0 or newer.
