package net.succ.succsclaims.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.succ.succsclaims.SuccsClaims;
import net.succ.succsclaims.claim.ClaimActions;
import net.succ.succsclaims.claim.ClaimManager;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;
import net.succ.succsclaims.team.TeamRank;
import net.succ.succsclaims.team.TeamSettings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server -> client: everything the team screen shows about the player's own team. */
public record TeamDataPayload(String name, int color, boolean personal, TeamRank myRank,
                              List<Member> members, List<String> allies, List<String> invites,
                              List<String> onlinePlayers, Map<String, String> settings,
                              int claims, int maxClaims, int forceloaded, int maxForceloaded,
                              int maxChunksPerAction) implements CustomPacketPayload {
    public static final Type<TeamDataPayload> TYPE = new Type<>(SuccsClaims.id("team_data"));
    public static final StreamCodec<FriendlyByteBuf, TeamDataPayload> CODEC = StreamCodec.of((buf, p) -> p.write(buf), TeamDataPayload::read);

    public record Member(String name, TeamRank rank, boolean online) {}

    public static TeamDataPayload of(ServerPlayer player) {
        MinecraftServer server = player.server;
        ClaimsData data = ClaimsData.get(server);
        Team team = data.onPlayerJoin(player.getUUID(), player.getGameProfile().getName());
        List<Member> members = new ArrayList<>();
        team.members().forEach((uuid, rank) -> members.add(
                new Member(data.playerName(uuid), rank, server.getPlayerList().getPlayer(uuid) != null)));
        members.sort(Comparator.comparing((Member m) -> -m.rank().ordinal()).thenComparing(m -> m.name().toLowerCase()));
        List<String> allies = team.allies().stream().map(data::playerName).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        List<String> invites = data.teams().stream().filter(t -> t.invites().contains(player.getUUID())).map(Team::name).toList();
        List<String> online = server.getPlayerList().getPlayers().stream()
                .filter(p -> !p.getUUID().equals(player.getUUID()))
                .map(p -> p.getGameProfile().getName()).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        Map<String, String> settings = new LinkedHashMap<>();
        for (TeamSettings.Setting s : TeamSettings.ALL) settings.put(s.key(), s.get().apply(team.settings()));
        UUID id = team.id();
        return new TeamDataPayload(team.name(), team.color(), team.isPersonal(), team.rank(player.getUUID()),
                members, allies, invites, online, settings,
                data.claimCount(id), ClaimManager.maxClaims(team), data.forceLoadedCount(id), ClaimManager.maxForceloads(team),
                ClaimActions.maxChunksPerAction());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(name);
        buf.writeInt(color);
        buf.writeBoolean(personal);
        buf.writeEnum(myRank);
        buf.writeCollection(members, (b, m) -> {
            b.writeUtf(m.name());
            b.writeEnum(m.rank());
            b.writeBoolean(m.online());
        });
        buf.writeCollection(allies, FriendlyByteBuf::writeUtf);
        buf.writeCollection(invites, FriendlyByteBuf::writeUtf);
        buf.writeCollection(onlinePlayers, FriendlyByteBuf::writeUtf);
        buf.writeVarInt(settings.size());
        settings.forEach((k, v) -> {
            buf.writeUtf(k);
            buf.writeUtf(v);
        });
        buf.writeVarInt(claims);
        buf.writeVarInt(maxClaims);
        buf.writeVarInt(forceloaded);
        buf.writeVarInt(maxForceloaded);
        buf.writeVarInt(maxChunksPerAction);
    }

    private static TeamDataPayload read(FriendlyByteBuf buf) {
        return new TeamDataPayload(buf.readUtf(), buf.readInt(), buf.readBoolean(), buf.readEnum(TeamRank.class),
                buf.readList(b -> new Member(b.readUtf(), b.readEnum(TeamRank.class), b.readBoolean())),
                buf.readList(FriendlyByteBuf::readUtf), buf.readList(FriendlyByteBuf::readUtf),
                buf.readList(FriendlyByteBuf::readUtf),
                readSettings(buf),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    private static Map<String, String> readSettings(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) map.put(buf.readUtf(), buf.readUtf());
        return map;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
