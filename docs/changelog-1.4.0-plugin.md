## New
- **Remembers your ranges:** the ranges a player has on now come back after a server restart. Before, everyone had to turn them on again.
- **Remember after restart** in `/range settings` (or `/range set remember off`) for players who want to start with nothing on. Server owners can set the default with `players.defaults.remember` in `config.yml`.

## Improved
- The ranges are saved with the player's other settings in `plugins/RangeSight/players/`, and resetting your settings keeps them.
- Old `config.yml` and player files keep working.

## Fixed
- Nothing was broken in 1.3.0 that we know of.

Tested automatically on a real Paper server for every supported version before release. Requires LogicLib Plugin 0.2.0 or newer.
