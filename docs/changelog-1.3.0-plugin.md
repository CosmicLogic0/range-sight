## New
- **Nearest of each:** every player can choose how many of each range to draw. With `/range set nearest 1` you see only the closest beacon, the closest spawner, the closest conduit and so on. From 1 to 20, or 0 for all (the default, same as before). It's also in the clickable `/range settings` menu.
- Server owners can set the default for new players with `players.defaults.nearest` in `config.yml`.

## Improved
- A spawner's range and its spawn box always stay together, and so do a sculk shrieker's two areas. They count as one.
- The server's `max-outlines` limit now goes further, because outlines a player doesn't want no longer use it up.
- Old `config.yml` and player files keep working.

## Fixed
- Nothing was broken in 1.2.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.2.0 or newer.
