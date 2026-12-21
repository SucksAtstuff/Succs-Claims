# Commands

Radius 0 is the chunk you're in, 1 is 3x3, 2 is 5x5... (up to `maxCommandRadius`).

## Claims

| Command | Who | |
|---|---|---|
| `/claim [radius]` | anyone | claim chunks |
| `/unclaim [radius]` | officer+ (or alone) | unclaim chunks |
| `/unclaim all` | officer+ | unclaim all your team's chunks |
| `/claims` | anyone | who owns this chunk, your usage and limits |
| `/claims forceload [radius]` | officer+ | forceload (claims first if needed) |
| `/claims unforceload [radius]` | officer+ | stop forceloading |
| `/claims admin bypass` | op | toggle ignoring all protection |
| `/claims admin unclaim [radius]` | op | remove anyone's claims |

## Teams

| Command | Who | |
|---|---|---|
| `/teams`, `/teams info [name]` | anyone | team details |
| `/teams list` | anyone | all parties |
| `/teams create <name>` | anyone | new party |
| `/teams invite <player>` | officer+ | |
| `/teams join <name>` | invited player | |
| `/teams leave` | members | |
| `/teams disband` | owner | |
| `/teams kick <player>` | officer+ | officers can't kick officers |
| `/teams promote <player>`, `/teams demote <player>` | owner | |
| `/teams transfer <player>` | owner | |
| `/teams rename <name>` | officer+ | |
| `/teams color <color>` | officer+ | any of Minecraft's 16 colour names |
| `/teams ally add <player>`, `/teams ally remove <player>`, `/teams ally list` | officer+ (list: anyone) | |
| `/teams settings` | anyone | show settings |
| `/teams settings <setting> <value>` | officer+ | see [[Protection]] |
