package net.succ.succsclaims.client;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.succ.succsclaims.network.ClaimSyncPayload;
import net.succ.succsclaims.network.TeamDataPayload;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The claims the server last sent. Plain data with no client-only classes, so it's safe to load
 * on a dedicated server (the packet handler references it). Map integrations and the team screen
 * register a listener to refresh when it changes.
 */
public final class ClientClaims {
    public record TeamInfo(UUID id, String name, int color) {}

    public record Claim(TeamInfo team, boolean forceLoaded) {}

    private static Map<ResourceKey<Level>, Map<Long, Claim>> claims = Map.of();
    private static UUID myTeam;
    @Nullable
    private static TeamDataPayload teamData;
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<Runnable> TEAM_LISTENERS = new CopyOnWriteArrayList<>();

    private ClientClaims() {}

    /** Called when claims change. */
    public static void addListener(Runnable listener) {
        LISTENERS.add(listener);
    }

    /** Called when the player's team details change. */
    public static void addTeamListener(Runnable listener) {
        if (!TEAM_LISTENERS.contains(listener)) TEAM_LISTENERS.add(listener);
    }

    public static void removeTeamListener(Runnable listener) {
        TEAM_LISTENERS.remove(listener);
    }

    public static void apply(ClaimSyncPayload payload) {
        List<TeamInfo> teams = new ArrayList<>();
        for (ClaimSyncPayload.TeamEntry t : payload.teams()) teams.add(new TeamInfo(t.id(), t.name(), t.color()));
        Map<ResourceKey<Level>, Map<Long, Claim>> map = new HashMap<>();
        for (ClaimSyncPayload.DimensionClaims d : payload.dimensions()) {
            Map<Long, Claim> dim = new HashMap<>();
            for (int i = 0; i < d.chunks().length; i++) {
                int idx = d.teamIndex()[i];
                if (idx >= 0 && idx < teams.size()) dim.put(d.chunks()[i], new Claim(teams.get(idx), d.forced()[i]));
            }
            map.put(d.dimension(), dim);
        }
        claims = map;
        myTeam = payload.myTeam();
        LISTENERS.forEach(Runnable::run);
    }

    public static void applyTeam(TeamDataPayload payload) {
        teamData = payload;
        TEAM_LISTENERS.forEach(Runnable::run);
    }

    /** The player's own team as last sent by the server, or null before the first sync. */
    @Nullable
    public static TeamDataPayload team() {
        return teamData;
    }

    public static void clear() {
        claims = Map.of();
        myTeam = null;
        teamData = null;
        LISTENERS.forEach(Runnable::run);
        TEAM_LISTENERS.forEach(Runnable::run);
    }

    /** True once the server has sent claims, i.e. it has the mod. */
    public static boolean isSynced() {
        return myTeam != null;
    }

    public static Map<ResourceKey<Level>, Map<Long, Claim>> all() {
        return claims;
    }

    @Nullable
    public static Claim at(ResourceKey<Level> dim, ChunkPos pos) {
        Map<Long, Claim> map = claims.get(dim);
        return map == null ? null : map.get(pos.toLong());
    }

    public static boolean isMine(@Nullable Claim claim) {
        return claim != null && claim.team().id().equals(myTeam);
    }
}
