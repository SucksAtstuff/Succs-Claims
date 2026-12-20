package net.succ.succsclaims;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.succ.succsclaims.claim.ForceloadManager;
import net.succ.succsclaims.command.ClaimCommand;
import net.succ.succsclaims.command.TeamCommand;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.network.ClaimSync;
import net.succ.succsclaims.team.Team;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = SuccsClaims.MODID)
public final class ServerEvents {
    /** Team whose claim each player was last standing in, for enter/leave messages. */
    private static final Map<UUID, UUID> LAST_CLAIM = new HashMap<>();
    private static final UUID WILDERNESS = new UUID(0, 0);

    private ServerEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent e) {
        TeamCommand.register(e.getDispatcher());
        ClaimCommand.register(e.getDispatcher());
    }

    /** Saved tickets are dropped when levels load (see ForceloadManager), so put them back. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent e) {
        ForceloadManager.refreshAll(e.getServer());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        Team team = ClaimsData.get(player.server).onPlayerJoin(player.getUUID(), player.getGameProfile().getName());
        ForceloadManager.refreshTeam(player.server, team, null);
        ClaimSync.sendTo(player);
        ClaimSync.markDirty(); // everyone's "online players" list in the team screen changed
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        ClaimSync.flush(e.getServer());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        LAST_CLAIM.remove(player.getUUID());
        Team team = ClaimsData.get(player.server).teamOf(player.getUUID());
        // The player is still in the player list during this event, so count them as offline explicitly
        if (team != null) ForceloadManager.refreshTeam(player.server, team, player.getUUID());
        ClaimSync.markDirty();
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (player.tickCount % 10 != 0 || !Config.SHOW_ENTER_MESSAGES.get()) return;

        Team owner = ClaimsData.get(player.server).claimOwner(player.level().dimension(), player.chunkPosition());
        UUID now = owner == null ? WILDERNESS : owner.id();
        UUID before = LAST_CLAIM.put(player.getUUID(), now);
        if (before == null || before.equals(now)) return; // first check after login, or nothing changed

        player.displayClientMessage(owner == null
                ? Component.literal("Wilderness").withStyle(ChatFormatting.DARK_GREEN)
                : Component.literal("Entering ").withStyle(ChatFormatting.GRAY).append(owner.displayName()), true);
    }
}
