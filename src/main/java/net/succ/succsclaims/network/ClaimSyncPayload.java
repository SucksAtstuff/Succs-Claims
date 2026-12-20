package net.succ.succsclaims.network;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.succ.succsclaims.SuccsClaims;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server -> client: every claim on the server, plus team names and colors. Sent on login and
 * whenever claims or teams change (batched to once per tick by ClaimSync).
 *
 * @param myTeam the receiving player's team
 */
public record ClaimSyncPayload(UUID myTeam, List<TeamEntry> teams, List<DimensionClaims> dimensions) implements CustomPacketPayload {
    public static final Type<ClaimSyncPayload> TYPE = new Type<>(SuccsClaims.id("claim_sync"));
    public static final StreamCodec<FriendlyByteBuf, ClaimSyncPayload> CODEC = StreamCodec.of((buf, p) -> p.write(buf), ClaimSyncPayload::read);

    public record TeamEntry(UUID id, String name, int color) {}

    /** Claims in one dimension. teamIndex points into the payload's team list. */
    public record DimensionClaims(ResourceKey<Level> dimension, long[] chunks, int[] teamIndex, boolean[] forced) {}

    private void write(FriendlyByteBuf buf) {
        UUIDUtil.STREAM_CODEC.encode(buf, myTeam);
        buf.writeVarInt(teams.size());
        for (TeamEntry t : teams) {
            UUIDUtil.STREAM_CODEC.encode(buf, t.id());
            buf.writeUtf(t.name());
            buf.writeInt(t.color());
        }
        buf.writeVarInt(dimensions.size());
        for (DimensionClaims d : dimensions) {
            buf.writeResourceKey(d.dimension());
            buf.writeVarInt(d.chunks().length);
            for (int i = 0; i < d.chunks().length; i++) {
                buf.writeLong(d.chunks()[i]);
                buf.writeVarInt(d.teamIndex()[i]);
                buf.writeBoolean(d.forced()[i]);
            }
        }
    }

    private static ClaimSyncPayload read(FriendlyByteBuf buf) {
        UUID myTeam = UUIDUtil.STREAM_CODEC.decode(buf);
        int teamCount = buf.readVarInt();
        List<TeamEntry> teams = new ArrayList<>(teamCount);
        for (int i = 0; i < teamCount; i++) {
            teams.add(new TeamEntry(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(), buf.readInt()));
        }
        int dimCount = buf.readVarInt();
        List<DimensionClaims> dims = new ArrayList<>(dimCount);
        for (int d = 0; d < dimCount; d++) {
            ResourceKey<Level> dim = buf.readResourceKey(Registries.DIMENSION);
            int n = buf.readVarInt();
            long[] chunks = new long[n];
            int[] teamIndex = new int[n];
            boolean[] forced = new boolean[n];
            for (int i = 0; i < n; i++) {
                chunks[i] = buf.readLong();
                teamIndex[i] = buf.readVarInt();
                forced[i] = buf.readBoolean();
            }
            dims.add(new DimensionClaims(dim, chunks, teamIndex, forced));
        }
        return new ClaimSyncPayload(myTeam, teams, dims);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
