package net.succ.succsclaims.network;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.succ.succsclaims.data.ClaimedChunk;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sends claims, and each player's own team details (for the team screen), to clients that have the mod. ClaimsData calls markDirty() on every change and
 * the full snapshot goes out at the end of the tick, so a 5x5 /claim sends one packet, not 25.
 */
public final class ClaimSync {
    private static boolean dirty;

    private ClaimSync() {}

    public static void markDirty() {
        dirty = true;
    }

    /** Called at the end of every server tick. */
    public static void flush(MinecraftServer server) {
        if (!dirty) return;
        dirty = false;
        List<ServerPlayer> players = server.getPlayerList().getPlayers().stream()
                .filter(p -> p.connection.hasChannel(ClaimSyncPayload.TYPE)).toList();
        if (players.isEmpty()) return;
        Snapshot snapshot = snapshot(server);
        for (ServerPlayer player : players) send(server, player, snapshot);
    }

    public static void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(ClaimSyncPayload.TYPE)) send(player.server, player, snapshot(player.server));
    }

    private record Snapshot(List<ClaimSyncPayload.TeamEntry> teams, List<ClaimSyncPayload.DimensionClaims> dimensions) {}

    private static void send(MinecraftServer server, ServerPlayer player, Snapshot snapshot) {
        Team team = ClaimsData.get(server).teamOf(player.getUUID());
        UUID myTeam = team != null ? team.id() : player.getUUID();
        PacketDistributor.sendToPlayer(player, new ClaimSyncPayload(myTeam, snapshot.teams(), snapshot.dimensions()),
                TeamDataPayload.of(player));
    }

    private static Snapshot snapshot(MinecraftServer server) {
        ClaimsData data = ClaimsData.get(server);
        List<ClaimSyncPayload.TeamEntry> teams = new ArrayList<>();
        Map<UUID, Integer> index = new HashMap<>();
        for (Team t : data.teams()) {
            index.put(t.id(), teams.size());
            teams.add(new ClaimSyncPayload.TeamEntry(t.id(), t.name(), t.color()));
        }
        List<ClaimSyncPayload.DimensionClaims> dims = new ArrayList<>();
        for (Map.Entry<ResourceKey<Level>, Map<Long, ClaimedChunk>> e : data.allClaims().entrySet()) {
            Map<Long, ClaimedChunk> map = e.getValue();
            if (map.isEmpty()) continue;
            long[] chunks = new long[map.size()];
            int[] teamIndex = new int[map.size()];
            boolean[] forced = new boolean[map.size()];
            int i = 0;
            for (Map.Entry<Long, ClaimedChunk> c : map.entrySet()) {
                chunks[i] = c.getKey();
                teamIndex[i] = index.getOrDefault(c.getValue().team(), 0);
                forced[i] = c.getValue().isForceLoaded();
                i++;
            }
            dims.add(new ClaimSyncPayload.DimensionClaims(e.getKey(), chunks, teamIndex, forced));
        }
        return new Snapshot(teams, dims);
    }
}
