package net.succ.succsclaims.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.succ.succsclaims.Config;
import net.succ.succsclaims.claim.ClaimActions;
import net.succ.succsclaims.claim.ClaimActions.Action;
import net.succ.succsclaims.claim.ClaimActions.Outcome;
import net.succ.succsclaims.claim.ClaimManager;
import net.succ.succsclaims.claim.ClaimManager.Result;
import net.succ.succsclaims.data.ClaimedChunk;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.protection.Protection;
import net.succ.succsclaims.team.Team;
import net.succ.succsclaims.team.TeamRank;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.succ.succsclaims.command.Messages.fail;
import static net.succ.succsclaims.command.Messages.ok;

/**
 * /claim, /unclaim, and /claims for everything else. Forceloading is /claims forceload so it
 * doesn't clash with vanilla /forceload.
 */
public final class ClaimCommand {
    private ClaimCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(withRadius(literal("claim"), (src, r) -> area(src, r, Action.CLAIM)));
        dispatcher.register(withRadius(literal("unclaim"), (src, r) -> area(src, r, Action.UNCLAIM))
                .then(literal("all").executes(ctx -> unclaimAll(ctx.getSource()))));

        dispatcher.register(literal("claims")
                .executes(ctx -> info(ctx.getSource()))
                .then(literal("info").executes(ctx -> info(ctx.getSource())))
                .then(withRadius(literal("claim"), (src, r) -> area(src, r, Action.CLAIM)))
                .then(withRadius(literal("unclaim"), (src, r) -> area(src, r, Action.UNCLAIM))
                        .then(literal("all").executes(ctx -> unclaimAll(ctx.getSource()))))
                .then(withRadius(literal("forceload"), (src, r) -> area(src, r, Action.FORCELOAD)))
                .then(withRadius(literal("unforceload"), (src, r) -> area(src, r, Action.UNFORCELOAD)))
                .then(literal("admin").requires(src -> src.hasPermission(2))
                        .then(literal("bypass").executes(ctx -> bypass(ctx.getSource())))
                        .then(withRadius(literal("unclaim"), ClaimCommand::adminUnclaim))));
    }

    @FunctionalInterface
    private interface AreaAction {
        int run(CommandSourceStack src, int radius) throws CommandSyntaxException;
    }

    /** Adds an optional radius argument: 0 is the chunk you're in, 1 is a 3x3 area, and so on. */
    private static LiteralArgumentBuilder<CommandSourceStack> withRadius(LiteralArgumentBuilder<CommandSourceStack> node, AreaAction action) {
        return node.executes(ctx -> action.run(ctx.getSource(), 0))
                .then(argument("radius", IntegerArgumentType.integer(0, 32))
                        .executes(ctx -> action.run(ctx.getSource(), getInteger(ctx, "radius"))));
    }

    /** Runs an action on the square of chunks around the player. */
    private static int area(CommandSourceStack src, int radius, Action action) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        int max = Config.MAX_COMMAND_RADIUS.get();
        if (radius > max) return fail(src, "The radius can be at most " + max + ".");
        Outcome outcome = ClaimActions.run(player, player.level().dimension(),
                ClaimActions.square(player.chunkPosition(), radius), action);
        return outcome.success() ? ok(src, outcome.message()) : fail(src, outcome.message());
    }

    // ---------------------------------------------------------------- player commands

    private static int unclaimAll(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Team team = TeamCommand.myTeam(player);
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can unclaim chunks.");
        int n = ClaimManager.unclaimAll(src.getServer(), team);
        return ok(src, "Unclaimed all " + n + " of your team's chunks.");
    }

    private static int info(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        ChunkPos pos = player.chunkPosition();
        ClaimedChunk claim = data.claim(player.level().dimension(), pos);
        Team owner = claim == null ? null : data.team(claim.team());
        MutableComponent msg = Component.literal("Chunk " + pos.x + ", " + pos.z + ": ");
        if (owner == null) {
            msg.append("unclaimed");
        } else {
            msg.append("claimed by ").append(owner.displayName()).append(claim.isForceLoaded() ? ", forceloaded" : "");
        }
        Team team = TeamCommand.myTeam(player);
        msg.append("\nYour team: " + data.claimCount(team.id()) + "/" + ClaimManager.maxClaims(team) + " claims, "
                + data.forceLoadedCount(team.id()) + "/" + ClaimManager.maxForceloads(team) + " forceloaded");
        src.sendSuccess(() -> msg, false);
        return 1;
    }

    // ---------------------------------------------------------------- admin

    private static int bypass(CommandSourceStack src) throws CommandSyntaxException {
        boolean on = Protection.toggleBypass(src.getPlayerOrException());
        return ok(src, on ? "Claim protection bypass on. You can now edit any claim." : "Claim protection bypass off.");
    }

    private static int adminUnclaim(CommandSourceStack src, int radius) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        ResourceKey<Level> dim = player.level().dimension();
        MinecraftServer server = src.getServer();
        long n = ClaimActions.square(player.chunkPosition(), radius).stream()
                .filter(pos -> ClaimManager.unclaim(server, dim, pos, null) == Result.SUCCESS).count();
        return ok(src, "Unclaimed " + n + " chunks.");
    }
}
