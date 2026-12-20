package net.succ.succsclaims.network;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.succ.succsclaims.SuccsClaims;
import net.succ.succsclaims.claim.ClaimActions;

import java.util.ArrayList;
import java.util.List;

/**
 * Client -> server: claim/unclaim/forceload a set of chunks, from the JourneyMap menu or claim mode.
 * The server rejects more than ClaimActions.maxChunksPerAction() chunks, so senders split big selections.
 */
public record ClaimActionPayload(ClaimActions.Action action, ResourceKey<Level> dimension, List<ChunkPos> chunks)
        implements CustomPacketPayload {
    public static final Type<ClaimActionPayload> TYPE = new Type<>(SuccsClaims.id("claim_action"));
    /** Hard cap while decoding, so a bad packet can't make the server allocate a huge list. */
    private static final int MAX_DECODED = 4096;

    public static final StreamCodec<FriendlyByteBuf, ClaimActionPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeEnum(p.action);
        buf.writeResourceKey(p.dimension);
        buf.writeVarInt(p.chunks.size());
        for (ChunkPos pos : p.chunks) buf.writeLong(pos.toLong());
    }, buf -> {
        ClaimActions.Action action = buf.readEnum(ClaimActions.Action.class);
        ResourceKey<Level> dim = buf.readResourceKey(Registries.DIMENSION);
        int n = buf.readVarInt();
        if (n < 0 || n > MAX_DECODED) throw new IllegalArgumentException("Too many chunks in claim action: " + n);
        List<ChunkPos> chunks = new ArrayList<>(n);
        for (int i = 0; i < n; i++) chunks.add(new ChunkPos(buf.readLong()));
        return new ClaimActionPayload(action, dim, chunks);
    });

    /** A square of chunks around a center chunk. */
    public static ClaimActionPayload square(ClaimActions.Action action, ResourceKey<Level> dim, ChunkPos center, int radius) {
        return new ClaimActionPayload(action, dim, ClaimActions.square(center, radius));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
