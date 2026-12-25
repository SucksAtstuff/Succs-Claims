# Teams

## Personal teams and parties

- Every player always belongs to exactly one team.
- At first that's their **personal team**: just them, named after them. Its claims are their own claims.
- A **party** is a team with several players. Creating or joining a party **moves your personal claims into it**. Leaving a party gives you your personal team back (the claims stay with the party).

## Ranks

| Rank | Can do |
|---|---|
| **Owner** | everything, including changing ranks, transferring the team and disbanding it |
| **Officer** | invite and kick members (not other officers), unclaim, forceload, rename, change colour, manage allies, change settings |
| **Member** | build and use things in the team's claims, claim chunks |

There's one owner. `/teams transfer <player>` makes someone else the owner; you become an officer.

## Allies

Allies are **players** (not teams) your team trusts without adding them. With the default settings, allies can build and use blocks in your claims. Each setting can be set to `public`, `allies` or `members`, see [[Protection]].

```
/teams ally add Alex
/teams ally remove Alex
/teams ally list
```

## Name and colour

The colour is used for your claims on the map.

```
/teams rename Solar Punks
/teams color green
```

## Commands

| Command | Who | |
|---|---|---|
| `/teams` or `/teams info [name]` | anyone | your team (or another one): members, ranks, claims |
| `/teams list` | anyone | every party |
| `/teams create <name>` | anyone | make a party and move your claims into it |
| `/teams invite <player>` | officer+ | invite an online player |
| `/teams join <name>` | invited player | join a party you were invited to |
| `/teams leave` | members | leave the party; claims you made stay with it. The owner has to `transfer` first (or `disband`); an owner who is the last member disbands it by leaving |
| `/teams disband` | owner | remove the party |
| `/teams kick <player>` | officer+ | remove a member |
| `/teams promote <player>` / `demote <player>` | owner | officer / member |
| `/teams transfer <player>` | owner | make them the owner |
| `/teams rename <name>`, `/teams color <color>` | officer+ | colours are Minecraft's colour names (`red`, `dark_aqua`...) |
| `/teams ally add/remove <player>`, `/teams ally list` | officer+ | |
| `/teams settings [setting] [value]` | officer+ to change | see [[Protection]] |

Everything here can also be done in the [[Team Screen]] (the banner button in your inventory).

> The command is `/teams`, not `/team`: vanilla's scoreboard `/team` already exists.
