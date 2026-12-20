package net.succ.succsclaims.network;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.succ.succsclaims.claim.ClaimActions;
import net.succ.succsclaims.client.ClientClaims;

import java.util.LinkedHashSet;
import java.util.List;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        // optional(): vanilla clients and clients without the mod can still join, they just don't get map data
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToClient(ClaimSyncPayload.TYPE, ClaimSyncPayload.CODEC, (payload, ctx) -> ClientClaims.apply(payload));
        registrar.playToClient(TeamDataPayload.TYPE, TeamDataPayload.CODEC, (payload, ctx) -> ClientClaims.applyTeam(payload));
        registrar.playToServer(ClaimActionPayload.TYPE, ClaimActionPayload.CODEC, Network::handleAction);
    }

    private static void handleAction(ClaimActionPayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        // Duplicates would count twice towards the size limit and the summary
        List<ChunkPos> chunks = List.copyOf(new LinkedHashSet<>(payload.chunks()));
        ClaimActions.Outcome outcome = player.server.getLevel(payload.dimension()) == null
                ? new ClaimActions.Outcome(false, "That dimension doesn't exist on this server.")
                : ClaimActions.run(player, payload.dimension(), chunks, payload.action());
        player.sendSystemMessage(Component.literal(outcome.message())
                .withStyle(outcome.success() ? ChatFormatting.WHITE : ChatFormatting.RED));
    }
}
