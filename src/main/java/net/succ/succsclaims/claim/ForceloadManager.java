package net.succ.succsclaims.claim;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.succ.succsclaims.Config;
import net.succ.succsclaims.SuccsClaims;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Keeps NeoForge chunk tickets in line with which claims are forceloaded. Tickets are owned by
 * the team's UUID. ClaimsData is the source of truth: saved tickets are dropped when the world
 * loads and re-added from it on server start.
 */
public final class ForceloadManager {
    public static final TicketController CONTROLLER = new TicketController(SuccsClaims.id("forceload"), (level, helper) -> {
        for (UUID owner : List.copyOf(helper.getEntityTickets().keySet())) helper.removeAllTickets(owner);
        for (BlockPos owner : List.copyOf(helper.getBlockTickets().keySet())) helper.removeAllTickets(owner);
    });

    private ForceloadManager() {}

    /** Whether a team's forceloaded chunks should be loaded right now. */
    public static boolean isActive(MinecraftServer server, Team team, @Nullable UUID ignoredPlayer) {
        if (Config.FORCELOAD_WHILE_OFFLINE.get()) return true;
        return team.members().keySet().stream()
                .anyMatch(p -> !p.equals(ignoredPlayer) && server.getPlayerList().getPlayer(p) != null);
    }

    /**
     * Re-applies tickets for all of a team's forceloaded claims.
     *
     * @param ignoredPlayer a player to count as offline (one who is logging out right now)
     */
    public static void refreshTeam(MinecraftServer server, Team team, @Nullable UUID ignoredPlayer) {
        boolean active = isActive(server, team, ignoredPlayer);
        for (ClaimsData.ClaimRef ref : ClaimsData.get(server).claimsOf(team.id())) {
            if (ref.claim().isForceLoaded()) setTicket(server, ref.dimension(), ref.pos(), team.id(), active);
        }
    }

    public static void refreshAll(MinecraftServer server) {
        ClaimsData.get(server).teams().forEach(t -> refreshTeam(server, t, null));
    }

    public static void setTicket(MinecraftServer server, ResourceKey<Level> dim, ChunkPos pos, UUID owner, boolean add) {
        ServerLevel level = server.getLevel(dim);
        if (level != null) CONTROLLER.forceChunk(level, owner, pos.x, pos.z, add, true);
    }
}
