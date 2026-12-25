# Configuration

Server config: `<world>/serverconfig/succsclaims-server.toml` (copied from `defaultconfigs/` for new worlds). Changes apply when the file is saved.

## [claims]

| Key | Default | |
|---|---|---|
| `maxClaimsPerPlayer` | 500 | chunks each player can claim; a team's limit is this x members |
| `maxForceloadsPerPlayer` | 25 | claimed chunks each player can forceload; x members |
| `maxCommandRadius` | 5 | largest radius for /claim, /unclaim, /claims forceload |
| `forceloadWhileOffline` | true | keep forceloaded chunks loaded while the whole team is offline |
| `dimensionBlacklist` | [] | dimensions where nobody can claim, e.g. `["minecraft:the_end"]` |
| `showEnterMessages` | true | "Entering / Leaving" messages above the hotbar |

## [protection]

| Key | Default | |
|---|---|---|
| `interactWhitelist` | crafting table, ender chest, enchanting table | blocks anyone can right-click in any claim |
| `entityInteractWhitelist` | [] | entities anyone can right-click, e.g. `"minecraft:villager"` |

## [teamDefaults]

Settings **new** teams start with. Changing them doesn't change existing teams (they use `/teams settings`).

| Key | Default |
|---|---|
| `blockEdit` | ALLIES |
| `blockInteract` | ALLIES |
| `entityInteract` | ALLIES |
| `attackEntities` | ALLIES |
| `explosions` | false |
| `mobGriefing` | false |
| `pvp` | true |
| `fakePlayers` | CHECK_OWNER |

See [[Protection]] for what each one means.

## Client

The Team screen key is in Controls under Succs Claims. It has no key by default: the banner button in the inventory opens it.

## Saved data

Teams and claims are saved with the world in `<world>/data/succsclaims.dat`.
