package net.succ.succsclaims.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ColorArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.succ.succsclaims.claim.ClaimManager;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;
import net.succ.succsclaims.team.TeamRank;
import net.succ.succsclaims.team.TeamSettings;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.succ.succsclaims.command.Messages.fail;
import static net.succ.succsclaims.command.Messages.ok;

/**
 * /teams: parties, members, ranks, allies and settings. Not /team, because vanilla's scoreboard
 * /team command has join/leave/list subcommands that would win, and it needs op.
 */
public final class TeamCommand {
    private static final int MAX_NAME_LENGTH = 32;

    private static final SuggestionProvider<CommandSourceStack> PARTIES = (ctx, b) -> SharedSuggestionProvider.suggest(
            ClaimsData.get(ctx.getSource().getServer()).teams().stream().filter(t -> !t.isPersonal()).map(Team::name), b);

    private static final SuggestionProvider<CommandSourceStack> INVITES = (ctx, b) -> {
        UUID self = ctx.getSource().getPlayerOrException().getUUID();
        return SharedSuggestionProvider.suggest(ClaimsData.get(ctx.getSource().getServer()).teams().stream()
                .filter(t -> t.invites().contains(self)).map(Team::name), b);
    };

    private static final SuggestionProvider<CommandSourceStack> MEMBERS = (ctx, b) -> {
        ClaimsData data = ClaimsData.get(ctx.getSource().getServer());
        Team team = myTeam(ctx.getSource().getPlayerOrException());
        return SharedSuggestionProvider.suggest(team.members().keySet().stream().map(data::playerName), b);
    };

    private static final SuggestionProvider<CommandSourceStack> ALLIES = (ctx, b) -> {
        ClaimsData data = ClaimsData.get(ctx.getSource().getServer());
        Team team = myTeam(ctx.getSource().getPlayerOrException());
        return SharedSuggestionProvider.suggest(team.allies().stream().map(data::playerName), b);
    };

    private TeamCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("teams")
                .executes(ctx -> info(ctx.getSource(), null))
                .then(literal("info")
                        .executes(ctx -> info(ctx.getSource(), null))
                        .then(argument("name", greedyString()).suggests(PARTIES)
                                .executes(ctx -> info(ctx.getSource(), getString(ctx, "name")))))
                .then(literal("list").executes(ctx -> list(ctx.getSource())))
                .then(literal("create").then(argument("name", greedyString()).executes(TeamCommand::create)))
                .then(literal("rename").then(argument("name", greedyString()).executes(TeamCommand::rename)))
                .then(literal("color").then(argument("color", ColorArgument.color()).executes(TeamCommand::color)))
                .then(literal("invite").then(argument("player", EntityArgument.player()).executes(TeamCommand::invite)))
                .then(literal("join").then(argument("name", greedyString()).suggests(INVITES).executes(TeamCommand::join)))
                .then(literal("leave").executes(ctx -> leave(ctx.getSource())))
                .then(literal("kick").then(argument("player", word()).suggests(MEMBERS).executes(TeamCommand::kick)))
                .then(literal("promote").then(argument("player", word()).suggests(MEMBERS)
                        .executes(ctx -> setRank(ctx, TeamRank.OFFICER))))
                .then(literal("demote").then(argument("player", word()).suggests(MEMBERS)
                        .executes(ctx -> setRank(ctx, TeamRank.MEMBER))))
                .then(literal("transfer").then(argument("player", word()).suggests(MEMBERS).executes(TeamCommand::transfer)))
                .then(literal("disband").executes(ctx -> disband(ctx.getSource())))
                .then(literal("ally")
                        .executes(ctx -> listAllies(ctx.getSource()))
                        .then(literal("list").executes(ctx -> listAllies(ctx.getSource())))
                        .then(literal("add").then(argument("player", EntityArgument.player()).executes(TeamCommand::addAlly)))
                        .then(literal("remove").then(argument("player", word()).suggests(ALLIES).executes(TeamCommand::removeAlly))))
                .then(settingsNode()));
    }

    // ---------------------------------------------------------------- helpers

    static Team myTeam(ServerPlayer player) {
        return ClaimsData.get(player.server).onPlayerJoin(player.getUUID(), player.getGameProfile().getName());
    }

    private static String validateName(String name) {
        if (name.isBlank()) return "The name can't be empty.";
        if (name.length() > MAX_NAME_LENGTH) return "The name can be at most " + MAX_NAME_LENGTH + " characters.";
        if (name.indexOf('§') >= 0) return "The name can't contain formatting codes.";
        return null;
    }

    private static void notifyTeam(MinecraftServer server, Team team, Component message) {
        for (UUID member : team.members().keySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(member);
            if (p != null) p.sendSystemMessage(message);
        }
    }

    private static MutableComponent prefix(Team team) {
        return Component.literal("[").withStyle(ChatFormatting.GRAY).append(team.displayName())
                .append(Component.literal("] ").withStyle(ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- info

    private static int info(CommandSourceStack src, String name) throws CommandSyntaxException {
        ClaimsData data = ClaimsData.get(src.getServer());
        Team team;
        if (name == null) {
            team = myTeam(src.getPlayerOrException());
        } else {
            team = data.partyByName(name);
            if (team == null) return fail(src, "No team called \"" + name + "\".");
        }
        MinecraftServer server = src.getServer();
        MutableComponent msg = Component.empty()
                .append(Component.literal("Team ").withStyle(ChatFormatting.GOLD)).append(team.displayName())
                .append(Component.literal(team.isPersonal() ? " (personal)" : "").withStyle(ChatFormatting.GRAY));
        msg.append("\nMembers: ");
        msg.append(Component.literal(team.members().entrySet().stream()
                .map(e -> data.playerName(e.getKey()) + (e.getValue() == TeamRank.MEMBER ? "" : " (" + e.getValue().key() + ")")
                        + (server.getPlayerList().getPlayer(e.getKey()) != null ? " ●" : ""))
                .collect(Collectors.joining(", "))).withStyle(ChatFormatting.WHITE));
        if (!team.allies().isEmpty()) {
            msg.append("\nAllies: " + team.allies().stream().map(data::playerName).collect(Collectors.joining(", ")));
        }
        msg.append("\nClaims: " + data.claimCount(team.id()) + "/" + ClaimManager.maxClaims(team)
                + "   Forceloaded: " + data.forceLoadedCount(team.id()) + "/" + ClaimManager.maxForceloads(team));
        src.sendSuccess(() -> msg, false);
        return 1;
    }

    private static int list(CommandSourceStack src) {
        List<Team> parties = ClaimsData.get(src.getServer()).teams().stream().filter(t -> !t.isPersonal()).toList();
        if (parties.isEmpty()) return ok(src, "There are no teams yet. Make one with /teams create <name>.");
        MutableComponent msg = Component.literal("Teams: ").withStyle(ChatFormatting.GOLD);
        for (int i = 0; i < parties.size(); i++) {
            if (i > 0) msg.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
            Team t = parties.get(i);
            msg.append(t.displayName()).append(Component.literal(" (" + t.members().size() + ")").withStyle(ChatFormatting.GRAY));
        }
        src.sendSuccess(() -> msg, false);
        return parties.size();
    }

    // ---------------------------------------------------------------- creating and joining

    private static int create(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        String name = getString(ctx, "name").trim();
        String error = validateName(name);
        if (error != null) return fail(src, error);
        Team current = myTeam(player);
        if (!current.isPersonal()) return fail(src, "You're already in a team. Leave it first with /teams leave.");
        if (data.partyByName(name) != null) return fail(src, "A team called \"" + name + "\" already exists.");

        Team party = data.createParty(player.getUUID(), name);
        int moved = ClaimManager.moveClaims(src.getServer(), current, party);
        return ok(src, "Created team " + name + "." + (moved > 0 ? " Your " + moved + " claimed chunks now belong to it." : "")
                + " Invite players with /teams invite <player>.");
    }

    private static int invite(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        Team team = myTeam(player);
        if (team.isPersonal()) return fail(src, "You need a team first. Make one with /teams create <name>.");
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can invite players.");
        if (team.isMember(target.getUUID())) return fail(src, target.getGameProfile().getName() + " is already in your team.");

        team.invites().add(target.getUUID());
        ClaimsData.get(src.getServer()).setDirty();
        target.sendSystemMessage(Component.empty().append(player.getDisplayName())
                .append(" invited you to join ").append(team.displayName()).append(". ")
                .append(Component.literal("[Join]").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/teams join " + team.name())))));
        return ok(src, "Invited " + target.getGameProfile().getName() + ".");
    }

    private static int join(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        String name = getString(ctx, "name").trim();
        Team party = data.partyByName(name);
        if (party == null) return fail(src, "No team called \"" + name + "\".");
        if (!party.invites().contains(player.getUUID())) return fail(src, "You haven't been invited to " + party.name() + ".");
        Team current = myTeam(player);
        if (!current.isPersonal()) return fail(src, "You're already in a team. Leave it first with /teams leave.");

        data.addMember(party, player.getUUID());
        int moved = ClaimManager.moveClaims(src.getServer(), current, party);
        notifyTeam(src.getServer(), party, prefix(party).append(player.getGameProfile().getName() + " joined the team."
                + (moved > 0 ? " Their " + moved + " claimed chunks now belong to the team." : "")));
        return 1;
    }

    private static int leave(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Team team = myTeam(player);
        if (team.isPersonal()) return fail(src, "You're not in a team.");
        if (team.rank(player.getUUID()) == TeamRank.OWNER) {
            if (team.members().size() > 1) {
                return fail(src, "You own this team. Give it to someone with /teams transfer <player>, or /teams disband it.");
            }
            return disband(src);
        }
        ClaimsData.get(src.getServer()).removeMember(team, player.getUUID());
        notifyTeam(src.getServer(), team, prefix(team).append(player.getGameProfile().getName() + " left the team."));
        return ok(src, "You left " + team.name() + ". Claims you made stay with the team.");
    }

    private static int disband(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Team team = myTeam(player);
        if (team.isPersonal()) return fail(src, "You're not in a team.");
        if (team.rank(player.getUUID()) != TeamRank.OWNER) return fail(src, "Only the owner can disband the team.");
        int unclaimed = ClaimManager.unclaimAll(src.getServer(), team);
        notifyTeam(src.getServer(), team, prefix(team).append("The team was disbanded. " + unclaimed + " chunks were unclaimed."));
        ClaimsData.get(src.getServer()).deleteParty(team);
        return 1;
    }

    // ---------------------------------------------------------------- members

    private static int kick(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        Team team = myTeam(player);
        if (team.isPersonal()) return fail(src, "You're not in a team.");
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can kick players.");
        UUID target = data.playerByName(getString(ctx, "player"));
        if (target == null || !team.isMember(target)) return fail(src, "That player isn't in your team.");
        if (target.equals(player.getUUID())) return fail(src, "Use /teams leave to leave the team.");
        if (team.rank(player.getUUID()) != TeamRank.OWNER && team.hasRank(target, TeamRank.OFFICER)) {
            return fail(src, "Only the owner can kick officers.");
        }
        data.removeMember(team, target);
        notifyTeam(src.getServer(), team, prefix(team).append(data.playerName(target) + " was kicked from the team."));
        ServerPlayer kicked = src.getServer().getPlayerList().getPlayer(target);
        if (kicked != null) kicked.sendSystemMessage(Component.literal("You were kicked from ").append(team.displayName()));
        return 1;
    }

    private static int setRank(CommandContext<CommandSourceStack> ctx, TeamRank rank) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        Team team = myTeam(player);
        if (team.isPersonal()) return fail(src, "You're not in a team.");
        if (team.rank(player.getUUID()) != TeamRank.OWNER) return fail(src, "Only the owner can change ranks.");
        UUID target = data.playerByName(getString(ctx, "player"));
        if (target == null || !team.isMember(target)) return fail(src, "That player isn't in your team.");
        if (target.equals(player.getUUID())) return fail(src, "Use /teams transfer to give the team to someone else.");
        data.setRank(team, target, rank);
        notifyTeam(src.getServer(), team, prefix(team).append(data.playerName(target) + " is now " + rank.key() + "."));
        return 1;
    }

    private static int transfer(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        Team team = myTeam(player);
        if (team.isPersonal()) return fail(src, "You're not in a team.");
        if (team.rank(player.getUUID()) != TeamRank.OWNER) return fail(src, "Only the owner can transfer the team.");
        UUID target = data.playerByName(getString(ctx, "player"));
        if (target == null || !team.isMember(target) || target.equals(player.getUUID())) {
            return fail(src, "That player isn't another member of your team.");
        }
        data.setRank(team, target, TeamRank.OWNER);
        data.setRank(team, player.getUUID(), TeamRank.OFFICER);
        notifyTeam(src.getServer(), team, prefix(team).append(data.playerName(target) + " now owns the team."));
        return 1;
    }

    private static int rename(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        Team team = myTeam(player);
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can rename the team.");
        String name = getString(ctx, "name").trim();
        String error = validateName(name);
        if (error != null) return fail(src, error);
        Team existing = data.partyByName(name);
        if (existing != null && existing != team) return fail(src, "A team called \"" + name + "\" already exists.");
        team.setName(name);
        data.setDirty();
        return ok(src, "Renamed the team to " + name + ".");
    }

    private static int color(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        Team team = myTeam(player);
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can change the color.");
        ChatFormatting format = ColorArgument.getColor(ctx, "color");
        Integer rgb = format.getColor();
        team.setColor(rgb != null ? rgb : 0xFFFFFF);
        ClaimsData.get(src.getServer()).setDirty();
        src.sendSuccess(() -> Component.literal("Team color set: ").append(team.displayName()), false);
        return 1;
    }

    // ---------------------------------------------------------------- allies

    private static int listAllies(CommandSourceStack src) throws CommandSyntaxException {
        ClaimsData data = ClaimsData.get(src.getServer());
        Team team = myTeam(src.getPlayerOrException());
        if (team.allies().isEmpty()) return ok(src, "You have no allies. Add one with /teams ally add <player>.");
        return ok(src, "Allies: " + team.allies().stream().map(data::playerName).collect(Collectors.joining(", ")));
    }

    private static int addAlly(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        Team team = myTeam(player);
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can add allies.");
        if (team.isMember(target.getUUID())) return fail(src, "Team members already have access.");
        if (!team.allies().add(target.getUUID())) return fail(src, target.getGameProfile().getName() + " is already an ally.");
        ClaimsData.get(src.getServer()).setDirty();
        target.sendSystemMessage(Component.literal("You are now an ally of ").append(team.displayName()));
        return ok(src, target.getGameProfile().getName() + " is now an ally.");
    }

    private static int removeAlly(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        ClaimsData data = ClaimsData.get(src.getServer());
        Team team = myTeam(player);
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can remove allies.");
        UUID target = data.playerByName(getString(ctx, "player"));
        if (target == null || !team.allies().remove(target)) return fail(src, "That player isn't an ally.");
        data.setDirty();
        return ok(src, data.playerName(target) + " is no longer an ally.");
    }

    // ---------------------------------------------------------------- settings

    private static LiteralArgumentBuilder<CommandSourceStack> settingsNode() {
        LiteralArgumentBuilder<CommandSourceStack> node = literal("settings").executes(ctx -> listSettings(ctx.getSource()));
        for (TeamSettings.Setting setting : TeamSettings.ALL) {
            node.then(literal(setting.key())
                    .executes(ctx -> showSetting(ctx.getSource(), setting))
                    .then(argument("value", word())
                            .suggests((ctx, b) -> SharedSuggestionProvider.suggest(setting.values(), b))
                            .executes(ctx -> changeSetting(ctx.getSource(), setting, getString(ctx, "value")))));
        }
        return node;
    }

    private static int listSettings(CommandSourceStack src) throws CommandSyntaxException {
        Team team = myTeam(src.getPlayerOrException());
        MutableComponent msg = Component.literal("Settings for ").withStyle(ChatFormatting.GOLD).append(team.displayName());
        for (TeamSettings.Setting s : TeamSettings.ALL) {
            msg.append(Component.literal("\n" + s.key() + ": ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(s.get().apply(team.settings())).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("  " + s.description()).withStyle(ChatFormatting.DARK_GRAY));
        }
        src.sendSuccess(() -> msg, false);
        return 1;
    }

    private static int showSetting(CommandSourceStack src, TeamSettings.Setting s) throws CommandSyntaxException {
        Team team = myTeam(src.getPlayerOrException());
        return ok(src, s.key() + " is " + s.get().apply(team.settings()) + " (" + s.description()
                + "). Options: " + String.join(", ", s.values()));
    }

    private static int changeSetting(CommandSourceStack src, TeamSettings.Setting s, String value) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Team team = myTeam(player);
        if (!team.hasRank(player.getUUID(), TeamRank.OFFICER)) return fail(src, "Only officers and the owner can change settings.");
        if (!team.settings().set(s, value)) return fail(src, "Options for " + s.key() + ": " + String.join(", ", s.values()));
        ClaimsData.get(src.getServer()).setDirty();
        return ok(src, s.key() + " set to " + s.get().apply(team.settings()) + ".");
    }
}
