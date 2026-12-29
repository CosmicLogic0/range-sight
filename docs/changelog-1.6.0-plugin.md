## New
- **Mob spawning distances:** stand on a spot (like where you'll AFK) and type `/range mobspawn` to see the three distances mobs use around you there: none spawn within **24** blocks, they may disappear past **32**, and monsters always disappear past **128**. The outlines stay on that spot while you walk away and build.
- Type it twice to pick another spot. The spot comes back after a restart, and it only shows in the world it was picked in. The summary above the hotbar shows a check mark while you're within the 24 blocks.
- It has its own color (`colors.mobspawn` in `config.yml`, `color.mobspawn` in `/range set`).

## Improved
- **Every particle type and size can now be seen from more than 32 blocks away.** Before, only normal dust could. This uses the new particles in LogicLib Plugin 0.3.0, so please update that too.
- Old `config.yml` and player files keep working.

## Fixed
- Nothing was broken in 1.5.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.3.0 or newer.
