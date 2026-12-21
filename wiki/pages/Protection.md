# Protection

## Team settings

Each team chooses who can do what in its claims. Change them in the [[Team Screen]]'s Protection tab or with `/teams settings <setting> <value>` (officer+).

| Setting | Values | Default | Covers |
|---|---|---|---|
| `block_edit` | public, allies, members | allies | breaking and placing blocks, buckets |
| `block_interact` | public, allies, members | allies | doors, chests, buttons, levers, machines... |
| `entity_interact` | public, allies, members | allies | right-clicking item frames, armor stands, animals, villagers... |
| `attack_entities` | public, allies, members | allies | hurting non-hostile entities (animals, item frames, minecarts...) |
| `explosions` | true / false | false | explosions breaking blocks in the claim |
| `mob_griefing` | true / false | false | endermen, ravagers and other mobs changing blocks |
| `pvp` | true / false | true | players hurting each other |
| `fake_players` | allow, deny, check_owner | check_owner | fake players: machines that act like players (Create deployers...) |

`members` means team members only; `allies` adds your allies; `public` is everyone.

`check_owner` lets a machine act if **the player who placed it** would be allowed, so your deployers work in your claims and other people's don't.

Hostile mobs can always be attacked. Defaults for new teams are in the [[Configuration]].

### Whitelists

Some blocks and entities anyone can use in any claim (server config):
- `interactWhitelist`: crafting tables, ender chests and enchanting tables by default
- `entityInteractWhitelist`: empty by default (add `minecraft:villager` to let anyone trade)

## Always blocked

Whatever the settings, these are blocked when they'd cross **into another team's claim** (or into a claim from unclaimed land):
- **fluids** flowing in, and blocks fluids create (lava setting things on fire, cobblestone/obsidian generators)
- **fire** spreading or burning in
- **dispensers and droppers** dispensing in
- **pistons** pushing or pulling claimed blocks
- Create and Aeronautics machines, see [[Create and Aeronautics]]

## Admin bypass

Ops can turn on `/claims admin bypass` to ignore all protection.

## Not covered (yet)

- Create contraptions placing blocks into a claim when they disassemble there
- Aeronautics ships physically ramming into claims
- Fires started by lightning
