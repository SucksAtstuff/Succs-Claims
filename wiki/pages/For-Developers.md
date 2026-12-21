# For Developers

Succs Claims has a small, stable API for other mods (Succs Quests uses it for team quest progress). Server side only.

## Teams

```java
import net.succ.succsclaims.api.SuccsTeams;

UUID teamId = SuccsTeams.teamId(server, player.getUUID());
Optional<SuccsTeams.TeamInfo> team = SuccsTeams.team(server, teamId);
Optional<SuccsTeams.TeamInfo> mine = SuccsTeams.teamOf(server, player.getUUID());
String name = SuccsTeams.playerName(server, someUuid);
```

`TeamInfo(UUID id, String name, int color, boolean personal, Set<UUID> members)` is a read-only snapshot.

Every player is always in exactly one team: their personal team, whose id **is their own UUID**, or a party (random id). A player who never joined still has a team id (their UUID).

## Team changes

`TeamChangeEvent` is posted on the NeoForge game bus when a player moves between teams (creating, joining, leaving, being kicked, disbanding):

```java
@SubscribeEvent
public static void onTeamChange(TeamChangeEvent e) {
    UUID player = e.getPlayer();
    UUID from = e.getOldTeam(), to = e.getNewTeam();
}
```

## Depending on it

Add the jar as a dependency (`compileOnly` if it's optional for you) and declare it in your `neoforge.mods.toml`. Mod id: `succsclaims`.
