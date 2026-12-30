## New
- **Where nether portals link:** switch on `/range portal` and walk through a portal. You're told how many blocks the exit is from the exact matching spot, and that spot is marked with particles.
- **Plan a portal:** `/range portal here` marks the place where you stand and tells you the matching X, Y and Z in the other dimension. Go there and it's shown, with the way to it above the hotbar.
- **The search area:** the edge of the square where the game looks for a portal is drawn when you're near it (16 blocks to each side in the Nether, 128 in the Overworld, and 128 in both before 1.16.2). Can be switched off with `/range set portalarea off`.
- **Other coordinates:** the line above the hotbar shows your place in the other dimension's coordinates while this is on.
- **A button in `/range menu`:** click to switch it on or off, right-click to mark where you stand.
- **For owners:** `portal-links` under `players` in config.yml switches it off for everyone.

## Improved
- `/range help` and tab completion know the new command.
- Worlds with their own names work too: after walking through a portal, the world you really came out in is used.

Tested automatically on a real Paper server for every supported Minecraft version before release.
