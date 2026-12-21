package net.succ.succsclaims.api;

import net.minecraft.server.MinecraftServer;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Public, stable API for other mods (e.g. Succs Quests) to use Succs Claims teams. Server side only.
 * <p>
 * Every player is always in exactly one team: their personal team (whose id is their own UUID)
 * or a party. Listen for {@link TeamChangeEvent} on the NeoForge game bus to hear when a player
 * moves between teams.
 */
public final class SuccsTeams {
    private SuccsTeams() {}

    /** A read-only snapshot of a team. */
    public record TeamInfo(UUID id, String name, int color, boolean personal, Set<UUID> members) {}

    /** The id of the team the player is in. For players that never joined, their own UUID (their future personal team). */
    public static UUID teamId(MinecraftServer server, UUID player) {
        Team team = ClaimsData.get(server).teamOf(player);
        return team != null ? team.id() : player;
    }

    public static Optional<TeamInfo> team(MinecraftServer server, UUID teamId) {
        Team team = ClaimsData.get(server).team(teamId);
        if (team == null) return Optional.empty();
        return Optional.of(new TeamInfo(team.id(), team.name(), team.color(), team.isPersonal(), Set.copyOf(team.members().keySet())));
    }

    public static Optional<TeamInfo> teamOf(MinecraftServer server, UUID player) {
        return team(server, teamId(server, player));
    }

    /** The last known name of a player who has joined the server, or a short form of their UUID. */
    public static String playerName(MinecraftServer server, UUID player) {
        return ClaimsData.get(server).playerName(player);
    }
}
