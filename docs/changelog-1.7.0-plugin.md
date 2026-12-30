## New
- **Your own range:** `/range custom 40` draws a range of any size around the block you stand on, from 1 to 256 blocks. Handy to see how far away a farm has to be. It stays on that spot while you walk away and build, and comes back after a restart. Type the command again to move it, or `/range custom` to switch it off.
- **Block circle:** `/range custom 10 blocks` puts a particle on exactly **the blocks to place** for a round tower or wall. No more counting or looking up circle charts.
- **More shapes:** `sphere`, `circle`, `cylinder` and `cube`. Add a height for the last two: `/range custom 20 cylinder 10`.
- **Odd or even widths:** the `middle` setting is a block (11 wide) or the corner between four blocks (10 wide).
- **Moves with you:** the `follow` setting keeps the range around you instead.
- All of it is in `/range settings` too, and it has its own color (`color.custom`).
- **Server owners:** `players.max-radius` in `config.yml` sets the biggest range players may make.

## Improved
- Old `config.yml` and player files keep working.

## Fixed
- Nothing was broken in 1.6.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.3.0 or newer.
