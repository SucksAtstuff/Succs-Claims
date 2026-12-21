package net.succ.succsclaims.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.succ.succsclaims.SuccsClaims;
import net.succ.succsclaims.api.TeamChangeEvent;
import net.succ.succsclaims.network.ClaimSync;
import net.succ.succsclaims.team.Team;
import net.succ.succsclaims.team.TeamRank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * All teams and claims, saved with the world in data/succsclaims.dat.
 * Always mutate through the methods here so setDirty() is called and the indexes stay in sync.
 */
public class ClaimsData extends SavedData {
    private static final Factory<ClaimsData> FACTORY = new Factory<>(ClaimsData::new, ClaimsData::load);

    private final Map<UUID, Team> teams = new HashMap<>();
    /** Party each player is in. Players missing here are in their personal team (team id = player UUID). */
    private final Map<UUID, UUID> playerParty = new HashMap<>();
    /** Last known name of every player that joined, for messages and commands about offline players. */
    private final Map<UUID, String> playerNames = new HashMap<>();
    private final Map<ResourceKey<Level>, Map<Long, ClaimedChunk>> claims = new HashMap<>();

    public record ClaimRef(ResourceKey<Level> dimension, ChunkPos pos, ClaimedChunk claim) {}

    public static ClaimsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, SuccsClaims.MODID);
    }

    // ---------------------------------------------------------------- players and teams

    /** Called on login: creates the player's personal team the first time and remembers their name. */
    public Team onPlayerJoin(UUID player, String name) {
        if (!name.equals(playerNames.put(player, name))) setDirty();
        Team personal = teams.get(player);
        if (personal == null) {
            personal = new Team(player, name, true, player);
            teams.put(player, personal);
            setDirty();
        }
        return teamOf(player);
    }

    /** The team a player is in right now, or null for a player that never joined (e.g. a fake player). */
    @Nullable
    public Team teamOf(UUID player) {
        UUID party = playerParty.get(player);
        return teams.get(party != null ? party : player);
    }

    @Nullable
    public Team team(UUID id) {
        return teams.get(id);
    }

    public Collection<Team> teams() {
        return Collections.unmodifiableCollection(teams.values());
    }

    @Nullable
    public Team partyByName(String name) {
        return teams.values().stream().filter(t -> !t.isPersonal() && t.name().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public String playerName(UUID player) {
        return playerNames.getOrDefault(player, player.toString().substring(0, 8));
    }

    @Nullable
    public UUID playerByName(String name) {
        return playerNames.entrySet().stream().filter(e -> e.getValue().equalsIgnoreCase(name))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** Creates a party owned by the player. The caller moves their personal claims over (see ClaimManager). */
    public Team createParty(UUID owner, String name) {
        UUID old = teamIdOf(owner);
        Team team = new Team(UUID.randomUUID(), name, false, owner);
        teams.put(team.id(), team);
        playerParty.put(owner, team.id());
        setDirty();
        NeoForge.EVENT_BUS.post(new TeamChangeEvent(owner, old, team.id()));
        return team;
    }

    public void addMember(Team party, UUID player) {
        UUID old = teamIdOf(player);
        party.putMember(player, TeamRank.MEMBER);
        party.invites().remove(player);
        playerParty.put(player, party.id());
        setDirty();
        NeoForge.EVENT_BUS.post(new TeamChangeEvent(player, old, party.id()));
    }

    public void removeMember(Team party, UUID player) {
        party.removeMember(player);
        playerParty.remove(player);
        setDirty();
        NeoForge.EVENT_BUS.post(new TeamChangeEvent(player, party.id(), player));
    }

    private UUID teamIdOf(UUID player) {
        return playerParty.getOrDefault(player, player);
    }

    public void setRank(Team party, UUID player, TeamRank rank) {
        if (!party.isMember(player)) return;
        party.putMember(player, rank);
        setDirty();
    }

    /** Removes a party: its members go back to their personal teams. Remove its claims first. */
    public void deleteParty(Team party) {
        List<UUID> members = List.copyOf(party.members().keySet());
        for (UUID member : members) playerParty.remove(member);
        teams.remove(party.id());
        setDirty();
        for (UUID member : members) NeoForge.EVENT_BUS.post(new TeamChangeEvent(member, party.id(), member));
    }

    // ---------------------------------------------------------------- claims

    @Nullable
    public ClaimedChunk claim(ResourceKey<Level> dim, ChunkPos pos) {
        Map<Long, ClaimedChunk> map = claims.get(dim);
        return map == null ? null : map.get(pos.toLong());
    }

    @Nullable
    public Team claimOwner(ResourceKey<Level> dim, ChunkPos pos) {
        ClaimedChunk c = claim(dim, pos);
        return c == null ? null : teams.get(c.team());
    }

    public ClaimedChunk addClaim(ResourceKey<Level> dim, ChunkPos pos, UUID team, long gameTime) {
        ClaimedChunk c = new ClaimedChunk(team, false, gameTime);
        claims.computeIfAbsent(dim, k -> new HashMap<>()).put(pos.toLong(), c);
        setDirty();
        return c;
    }

    @Nullable
    public ClaimedChunk removeClaim(ResourceKey<Level> dim, ChunkPos pos) {
        Map<Long, ClaimedChunk> map = claims.get(dim);
        ClaimedChunk removed = map == null ? null : map.remove(pos.toLong());
        if (removed != null) setDirty();
        return removed;
    }

    public void setForceLoaded(ClaimedChunk claim, boolean forced) {
        claim.setForceLoaded(forced);
        setDirty();
    }

    public void setClaimTeam(ClaimedChunk claim, UUID team) {
        claim.setTeam(team);
        setDirty();
    }

    /** Read-only view of every claim, for syncing to clients. */
    public Map<ResourceKey<Level>, Map<Long, ClaimedChunk>> allClaims() {
        return Collections.unmodifiableMap(claims);
    }

    public List<ClaimRef> claimsOf(UUID team) {
        List<ClaimRef> list = new ArrayList<>();
        claims.forEach((dim, map) -> map.forEach((pos, c) -> {
            if (c.team().equals(team)) list.add(new ClaimRef(dim, new ChunkPos(pos), c));
        }));
        return list;
    }

    public int claimCount(UUID team) {
        return claimsOf(team).size();
    }

    public int forceLoadedCount(UUID team) {
        return (int) claimsOf(team).stream().filter(r -> r.claim().isForceLoaded()).count();
    }

    // ---------------------------------------------------------------- saving

    /** Every change to teams or claims goes through here, so it's also the trigger for syncing clients. */
    @Override
    public void setDirty() {
        super.setDirty();
        ClaimSync.markDirty();
    }

    private static ClaimsData load(CompoundTag tag, HolderLookup.Provider registries) {
        ClaimsData data = new ClaimsData();
        for (Tag t : tag.getList("teams", Tag.TAG_COMPOUND)) {
            Team team = Team.load((CompoundTag) t);
            data.teams.put(team.id(), team);
        }
        // Rebuild the party index from the members lists, so the two can never disagree
        for (Team team : data.teams.values()) {
            if (!team.isPersonal()) team.members().keySet().forEach(p -> data.playerParty.put(p, team.id()));
        }
        for (Tag t : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            data.playerNames.put(p.getUUID("id"), p.getString("name"));
        }
        for (Tag t : tag.getList("claims", Tag.TAG_COMPOUND)) {
            CompoundTag d = (CompoundTag) t;
            ResourceLocation dimId = ResourceLocation.tryParse(d.getString("dimension"));
            if (dimId == null) continue;
            // Kept even if the dimension's mod is gone, so claims come back if it's re-added
            Map<Long, ClaimedChunk> map = data.claims.computeIfAbsent(ResourceKey.create(Registries.DIMENSION, dimId), k -> new HashMap<>());
            for (Tag ct : d.getList("chunks", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) ct;
                UUID team = c.getUUID("team");
                if (!data.teams.containsKey(team)) continue;
                map.put(c.getLong("pos"), new ClaimedChunk(team, c.getBoolean("forced"), c.getLong("time")));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag teamList = new ListTag();
        teams.values().forEach(t -> teamList.add(t.save()));
        tag.put("teams", teamList);

        ListTag players = new ListTag();
        playerNames.forEach((id, name) -> {
            CompoundTag p = new CompoundTag();
            p.putUUID("id", id);
            p.putString("name", name);
            players.add(p);
        });
        tag.put("players", players);

        ListTag claimList = new ListTag();
        claims.forEach((dim, map) -> {
            if (map.isEmpty()) return;
            CompoundTag d = new CompoundTag();
            d.putString("dimension", dim.location().toString());
            ListTag chunks = new ListTag();
            map.forEach((pos, c) -> {
                CompoundTag ct = new CompoundTag();
                ct.putLong("pos", pos);
                ct.putUUID("team", c.team());
                ct.putBoolean("forced", c.isForceLoaded());
                ct.putLong("time", c.claimedAt());
                chunks.add(ct);
            });
            d.put("chunks", chunks);
            claimList.add(d);
        });
        tag.put("claims", claimList);
        return tag;
    }
}
