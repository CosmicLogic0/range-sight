## New
- **Your own settings:** `/range settings` opens a clickable menu in chat. Each player can pick a color preset (including **Color-blind friendly**), their own color for each range, the particle type and size, the spacing between particles, how often outlines refresh, ring or full shapes, and an action-bar summary. Compact mode, messages and sounds can also be switched on or off.
- `/range set <setting> <value>` changes one setting, and `/range reset` brings back the server's defaults (confirm with `/range reset confirm` or a click).
- **Owner limits** in `config.yml` (new `players:` section): turn custom colors on or off, choose which particle types players may use, and set the biggest particle size, the smallest spacing, the fastest refresh, whether full shapes and sounds are allowed, and the defaults for new players.
- Choices are saved per player in `plugins/RangeSight/players/`.

## Improved
- A bad value in `config.yml` or a player file logs a warning and uses the default. The plugin never fails to start because of it.
- A player setting outside the owner's limits is brought back inside them automatically.

## Fixed
- None in this update.

Tested automatically on a real Paper server for every supported version before release, including every setting, bad values and reset.
