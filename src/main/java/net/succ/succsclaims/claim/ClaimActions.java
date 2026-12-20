package net.succ.succsclaims.claim;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.succ.succsclaims.Config;
import net.succ.succsclaims.claim.ClaimManager.Result;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;
import net.succ.succsclaims.team.TeamRank;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Claim, unclaim, forceload or unforceload a group of chunks for a player, with permission checks
 * and a summary message. Shared by the commands and the JourneyMap menu.
 */
public final class ClaimActions {
    public enum Action {
        CLAIM("Claimed"), UNCLAIM("Unclaimed"), FORCELOAD("Forceloaded"), UNFORCELOAD("Stopped forceloading");

        private final String verb;

        Action(String verb) {
            this.verb = verb;
        }

        boolean isForceload() {
            return this == FORCELOAD || this == UNFORCELOAD;
        }
    }

    /** What to tell the player. success is false when nothing changed. */
    public record Outcome(boolean success, String message) {}

    private ClaimActions() {}

    /** The (2r+1)x(2r+1) square of chunks around center. */
    public static List<ChunkPos> square(ChunkPos center, int radius) {
        List<ChunkPos> list = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) list.add(new ChunkPos(center.x + dx, center.z + dz));
        }
        return list;
    }

    /** Biggest number of chunks one action may touch: a square of the config's max radius. */
    public static int maxChunksPerAction() {
        int side = Config.MAX_COMMAND_RADIUS.get() * 2 + 1;
        return side * side;
    }

    public static Outcome run(ServerPlayer player, ResourceKey<Level> dim, Collection<ChunkPos> chunks, Action action) {
        if (chunks.size() > maxChunksPerAction()) {
            return new Outcome(false, "That's too many chunks at once (max " + maxChunksPerAction() + ").");
        }
        MinecraftServer server = player.server;
        Team team = ClaimsData.get(server).onPlayerJoin(player.getUUID(), player.getGameProfile().getName());
        if (action != Action.CLAIM && !team.hasRank(player.getUUID(), TeamRank.OFFICER)) {
            return new Outcome(false, "Only officers and the owner of your team can do that.");
        }
        if ((action == Action.CLAIM || action == Action.FORCELOAD) && !Config.isClaimable(dim)) {
            return new Outcome(false, "Chunks can't be claimed in this dimension.");
        }
        Function<ChunkPos, Result> op = switch (action) {
            case CLAIM -> pos -> ClaimManager.claim(server, dim, pos, team);
            case UNCLAIM -> pos -> ClaimManager.unclaim(server, dim, pos, team);
            case FORCELOAD -> pos -> {
                // Forceloading an unclaimed chunk claims it first
                Result claimed = ClaimManager.claim(server, dim, pos, team);
                if (claimed != Result.SUCCESS && claimed != Result.ALREADY_DONE) return claimed;
                return ClaimManager.setForceLoaded(server, dim, pos, team, true);
            };
            case UNFORCELOAD -> pos -> ClaimManager.setForceLoaded(server, dim, pos, team, false);
        };
        Map<Result, Integer> counts = new EnumMap<>(Result.class);
        for (ChunkPos pos : chunks) counts.merge(op.apply(pos), 1, Integer::sum);
        return summarize(server, counts, action, team);
    }

    /** "Claimed 5 chunks (3 already done, 1 claimed by another team). Claims: 12/500." */
    private static Outcome summarize(MinecraftServer server, Map<Result, Integer> counts, Action action, Team team) {
        int done = counts.getOrDefault(Result.SUCCESS, 0);
        StringBuilder details = new StringBuilder();
        counts.forEach((result, n) -> {
            String text = switch (result) {
                case ALREADY_DONE -> "already done";
                case CLAIMED_BY_OTHER -> "claimed by another team";
                case NOT_CLAIMED -> "not claimed";
                case LIMIT_REACHED -> "over your team's limit";
                case DIMENSION_BLOCKED -> "can't be claimed in this dimension";
                case SUCCESS -> null;
            };
            if (text != null) details.append(details.isEmpty() ? "" : ", ").append(n).append(" ").append(text);
        });
        ClaimsData data = ClaimsData.get(server);
        String usage = action.isForceload()
                ? " Forceloaded: " + data.forceLoadedCount(team.id()) + "/" + ClaimManager.maxForceloads(team) + "."
                : " Claims: " + data.claimCount(team.id()) + "/" + ClaimManager.maxClaims(team) + ".";
        String msg = action.verb + " " + done + (done == 1 ? " chunk" : " chunks")
                + (details.isEmpty() ? "" : " (" + details + ")") + "." + usage;
        return new Outcome(done > 0, msg);
    }
}
