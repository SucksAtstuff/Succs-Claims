# Succs Claims

Teams and chunk claiming for NeoForge 1.21.1, in the spirit of FTB Teams + FTB Chunks, without a built-in map.

## JourneyMap

With JourneyMap installed on the client, claims show on the fullscreen map and minimap in each team's color, with the team name on the fullscreen map. Forceloaded chunks get a darker fill and a white outline. **Claim mode:** click the flag button in the fullscreen map's toolbar. While it's on:
- left click / drag: claim
- right click / drag: unclaim
- Shift + left: forceload (claims first if needed)
- Shift + right: stop forceloading

Chunks are highlighted while you drag and sent when you let go. Click the flag again to move the map normally.

You can also right-click the fullscreen map and open **Claims** to act on the chunk you clicked (or a 3x3 / 5x5 area). Players without the mod, or without JourneyMap, can still join.

## Team screen

Click the banner button in the top-left corner of the inventory screen (or bind a key in Controls), click the Team button on the fullscreen map, or use the right-click menu's "Team..." entry. Tabs:
- **Team**: create a team or accept invites; rename, change color, leave or disband; claim usage.
- **Members**: promote, demote, kick, transfer ownership; invite online players.
- **Allies**: add online players as allies, remove allies.
- **Protection**: every protection setting as a switch.

## Commands

**Claims** (radius 0 = the chunk you're in, 1 = 3x3, ...)
- `/claim [radius]`, `/unclaim [radius]`, `/unclaim all`
- `/claims` – who owns this chunk, your team's usage and limits
- `/claims forceload [radius]`, `/claims unforceload [radius]` – forceloading claims the chunk first if needed
- `/claims admin bypass`, `/claims admin unclaim [radius]` (ops)

**Teams.** Everyone starts in a personal team. Creating or joining a party moves your claims into it.
- `/teams`, `/teams info [name]`, `/teams list`
- `/teams create <name>`, `/teams invite <player>`, `/teams join <name>`, `/teams leave`, `/teams disband`
- `/teams kick|promote|demote|transfer <player>`, `/teams rename <name>`, `/teams color <color>`
- `/teams ally add|remove <player>`, `/teams ally list`
- `/teams settings [setting] [value]`

## Protection

Besides the team settings below, these are always blocked when they'd cross into another team's claim (or into a claim from unclaimed land):
- fluids flowing in, and blocks fluids create (lava setting things on fire, cobble/obsidian generators)
- fire spreading or burning in
- dispensers and droppers dispensing in
- **Create**: placed drills and saws breaking in; drills, saws, ploughs and harvesters on contraptions breaking in (a contraption counts as belonging to wherever it was assembled); pistons, bearings, gantries etc. picking up claimed blocks when assembling
- **Create Aeronautics / Sable**: blocks on a ship count as being where the ship is, so a ship parked in a claim is protected like the land under it

Create deployers are fake players that act as whoever placed them, so the `fake_players` setting decides: with `check_owner` (default) your deployers work in your claims and other people's don't.

## Team settings

| Setting | Values | Default |
|---|---|---|
| block_edit, block_interact, entity_interact, attack_entities | public, allies, members | allies |
| explosions | true/false | false |
| mob_griefing | true/false | false |
| pvp | true/false | true |
| fake_players | allow, deny, check_owner | check_owner |

Defaults and limits are in `succsclaims-server.toml`.
