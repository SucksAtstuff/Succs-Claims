package net.succ.succsclaims.claim;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.succ.succsclaims.Config;
import net.succ.succsclaims.data.ClaimedChunk;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;
import org.jetbrains.annotations.Nullable;

/** Claim operations that need to keep claims, limits and forceload tickets consistent. */
public final class ClaimManager {
    public enum Result {
        SUCCESS, ALREADY_DONE, CLAIMED_BY_OTHER, NOT_CLAIMED, LIMIT_REACHED, DIMENSION_BLOCKED
    }

    private ClaimManager() {}

    public static int maxClaims(Team team) {
        return Config.MAX_CLAIMS_PER_PLAYER.get() * team.members().size();
    }

    public static int maxForceloads(Team team) {
        return Config.MAX_FORCELOADS_PER_PLAYER.get() * team.members().size();
    }

    public static Result claim(MinecraftServer server, ResourceKey<Level> dim, ChunkPos pos, Team team) {
        if (!Config.isClaimable(dim)) return Result.DIMENSION_BLOCKED;
        ClaimsData data = ClaimsData.get(server);
        ClaimedChunk existing = data.claim(dim, pos);
        if (existing != null) return existing.team().equals(team.id()) ? Result.ALREADY_DONE : Result.CLAIMED_BY_OTHER;
        if (data.claimCount(team.id()) >= maxClaims(team)) return Result.LIMIT_REACHED;
        data.addClaim(dim, pos, team.id(), server.overworld().getGameTime());
        return Result.SUCCESS;
    }

    /** @param team the team unclaiming, or null for an admin, who can unclaim anyone's chunk */
    public static Result unclaim(MinecraftServer server, ResourceKey<Level> dim, ChunkPos pos, @Nullable Team team) {
        ClaimsData data = ClaimsData.get(server);
        ClaimedChunk existing = data.claim(dim, pos);
        if (existing == null) return Result.NOT_CLAIMED;
        if (team != null && !existing.team().equals(team.id())) return Result.CLAIMED_BY_OTHER;
        if (existing.isForceLoaded()) ForceloadManager.setTicket(server, dim, pos, existing.team(), false);
        data.removeClaim(dim, pos);
        return Result.SUCCESS;
    }

    /** The chunk must already be claimed by the team. */
    public static Result setForceLoaded(MinecraftServer server, ResourceKey<Level> dim, ChunkPos pos, Team team, boolean forced) {
        ClaimsData data = ClaimsData.get(server);
        ClaimedChunk existing = data.claim(dim, pos);
        if (existing == null) return Result.NOT_CLAIMED;
        if (!existing.team().equals(team.id())) return Result.CLAIMED_BY_OTHER;
        if (existing.isForceLoaded() == forced) return Result.ALREADY_DONE;
        if (forced && data.forceLoadedCount(team.id()) >= maxForceloads(team)) return Result.LIMIT_REACHED;
        data.setForceLoaded(existing, forced);
        ForceloadManager.setTicket(server, dim, pos, team.id(), forced && ForceloadManager.isActive(server, team, null));
        return Result.SUCCESS;
    }

    /** Moves every claim from one team to another, e.g. a player's personal claims into a party they joined. */
    public static int moveClaims(MinecraftServer server, Team from, Team to) {
        ClaimsData data = ClaimsData.get(server);
        var refs = data.claimsOf(from.id());
        for (ClaimsData.ClaimRef ref : refs) {
            if (ref.claim().isForceLoaded()) ForceloadManager.setTicket(server, ref.dimension(), ref.pos(), from.id(), false);
            data.setClaimTeam(ref.claim(), to.id());
        }
        ForceloadManager.refreshTeam(server, to, null);
        return refs.size();
    }

    public static int unclaimAll(MinecraftServer server, Team team) {
        var refs = ClaimsData.get(server).claimsOf(team.id());
        refs.forEach(ref -> unclaim(server, ref.dimension(), ref.pos(), null));
        return refs.size();
    }
}
