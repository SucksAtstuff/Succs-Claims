# FAQ

**Do players need the mod on their client?**
No. Without it they can still join and claims still protect them; they just don't get the map overlay or the team screen (commands work for everyone).

**Do I need JourneyMap?**
No. Everything works with commands and the K screen. JourneyMap adds the map overlay and claim mode.

**I joined a team. Where did my claims go?**
Into the team. Creating or joining a party moves your personal claims into it.

**Why `/teams` and not `/team`?**
Vanilla Minecraft already has a `/team` command (scoreboard teams, op only).

**My friend can't open my chests.**
Add them as an ally (`/teams ally add <name>`) or to the team, or set `block_interact` to `public`.

**My Create deployer doesn't work in my base.**
Check `fake_players` (`/teams settings`). With `check_owner` the deployer acts as whoever placed it; that player must be allowed to build there.

**Lava from outside set my base on fire / a cobble generator is eating my land.**
That's blocked: fluids, fire and fluid-made blocks can't cross into another team's claim. If it happens, the source is inside your claim.

**How do I stop people claiming the End?**
Add `"minecraft:the_end"` to `dimensionBlacklist` in the server config.

**Is there a built-in map like FTB Chunks?**
No, on purpose. Use JourneyMap.

**Can I import FTB Chunks claims?**
Not at the moment.
