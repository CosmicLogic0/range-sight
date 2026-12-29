## New
- **Village area:** `/range village` shows what Minecraft counts as a village: the 16-block sections with a claimed bed, workstation or bell, and the ones around them. That's also where a **raid starts** when someone with Bad Omen walks in, so players can see how far a trading hall or base stretches the village. Minecraft 1.14 and newer.
- It has its own color (`colors.village` in `config.yml`, `color.village` in `/range set`), and the summary above the hotbar shows a check mark while you're inside.

## Improved
- The plugin finds the area by asking the villagers near you which beds, workstations and bells they claimed, so it also follows a village while it grows.
- Old `config.yml` and player files keep working.

## Fixed
- Nothing was broken in 1.4.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.2.0 or newer.
