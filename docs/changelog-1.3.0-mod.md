## New
- **Nearest of each:** choose how many of each range to draw. With 1 you see only the closest beacon, the closest spawner, the closest conduit and so on. Set it from 1 to 20 on the Behavior page of the settings, or keep **All** (the default, same as before).

## Improved
- A spawner's range and its spawn box always stay together, and so do a sculk shrieker's two areas. They count as one.
- The HUD still counts everything nearby, so you know when there's more than you see.
- Old config files keep working. The new setting is `behavior.nearestPerType` in `config/rangesight.json` (0 = all).

## Fixed
- Nothing was broken in 1.2.0 that we know of.

Tested automatically in a real game on every Minecraft version and loader before release.
