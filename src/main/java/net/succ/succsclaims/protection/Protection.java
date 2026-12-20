package net.succ.succsclaims.protection;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.succ.succsclaims.compat.sable.SableCompat;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.AccessLevel;
import net.succ.succsclaims.team.Team;
import net.succ.succsclaims.team.TeamSettings;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** Decides whether a player may do something at a position. All checks pass on the client side. */
public final class Protection {
    /** Admins who toggled /claims admin bypass. Not saved, so it resets on restart. */
    private static final Set<UUID> BYPASSING = new HashSet<>();

    private Protection() {}

    public static boolean toggleBypass(Player player) {
        if (BYPASSING.remove(player.getUUID())) return false;
        BYPASSING.add(player.getUUID());
        return true;
    }

    public static boolean isBypassing(Player player) {
        return BYPASSING.contains(player.getUUID());
    }

    /** The team that claimed the chunk at pos, or null if it's unclaimed or this is the client. */
    @Nullable
    public static Team owner(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return null;
        // Blocks on an Aeronautics/Sable ship count as being where the ship is
        BlockPos world = SableCompat.toWorld(sl, pos);
        return ClaimsData.get(sl.getServer()).claimOwner(sl.dimension(), new ChunkPos(world));
    }

    /**
     * For things that cross a block boundary with no player involved (fluids flowing, dispensers):
     * true if "to" is in a claim owned by a different team than "from" (or "from" is unclaimed).
     */
    public static boolean crossesIntoOtherClaim(LevelReader level, BlockPos from, BlockPos to) {
        // Cheap exit first: this runs for every fluid spread
        if ((from.getX() >> 4) == (to.getX() >> 4) && (from.getZ() >> 4) == (to.getZ() >> 4)) return false;
        if (!(level instanceof ServerLevel sl)) return false; // client, or world generation
        Team target = owner(sl, to);
        return target != null && target != owner(sl, from);
    }

    /**
     * @param rule which team setting applies, e.g. {@code s -> s.blockEdit}
     * @return true if the player may do the action at pos
     */
    public static boolean canAccess(Player player, Level level, BlockPos pos, Function<TeamSettings, AccessLevel> rule) {
        Team team = owner(level, pos);
        if (team == null) return true;
        AccessLevel access = rule.apply(team.settings());
        if (player instanceof FakePlayer) {
            return switch (team.settings().fakePlayers) {
                case ALLOW -> true;
                case DENY -> false;
                case CHECK_OWNER -> hasAccess(team, player.getUUID(), access);
            };
        }
        return isBypassing(player) || hasAccess(team, player.getUUID(), access);
    }

    public static boolean hasAccess(Team team, UUID player, AccessLevel access) {
        if (team.isMember(player)) return true;
        return switch (access) {
            case PUBLIC -> true;
            case ALLIES -> team.allies().contains(player);
            case MEMBERS -> false;
        };
    }

    /** Tells the player why something was blocked, above the hotbar so it doesn't spam chat. */
    public static void notifyDenied(Player player, Level level, BlockPos pos) {
        if (player instanceof FakePlayer) return;
        Team team = owner(level, pos);
        if (team == null) return;
        player.displayClientMessage(Component.literal("This chunk is claimed by ").withStyle(ChatFormatting.RED)
                .append(team.displayName()), true);
    }
}
