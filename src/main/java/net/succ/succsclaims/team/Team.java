package net.succ.succsclaims.team;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A team that owns claims. Every player has a personal team (id = their UUID) that they're in
 * whenever they aren't in a party, so claim code only ever deals with teams.
 */
public class Team {
    private final UUID id;
    private final boolean personal;
    private String name;
    private int color;
    private final Map<UUID, TeamRank> members = new LinkedHashMap<>();
    /** Players (not teams) this team trusts with the ALLIES access level. */
    private final Set<UUID> allies = new HashSet<>();
    /** Players invited to join. Only used by parties. */
    private final Set<UUID> invites = new HashSet<>();
    private TeamSettings settings;

    public Team(UUID id, String name, boolean personal, UUID owner) {
        this.id = id;
        this.name = name;
        this.personal = personal;
        this.color = ChatFormatting.WHITE.getColor();
        this.settings = TeamSettings.defaults();
        members.put(owner, TeamRank.OWNER);
    }

    private Team(UUID id, boolean personal) {
        this.id = id;
        this.personal = personal;
    }

    public UUID id() { return id; }
    public boolean isPersonal() { return personal; }
    public String name() { return name; }
    public void setName(String name) { this.name = name; }
    public int color() { return color; }
    public void setColor(int color) { this.color = color; }
    public TeamSettings settings() { return settings; }
    public Map<UUID, TeamRank> members() { return Collections.unmodifiableMap(members); }
    public Set<UUID> allies() { return allies; }
    public Set<UUID> invites() { return invites; }

    public boolean isMember(UUID player) { return members.containsKey(player); }

    public TeamRank rank(UUID player) { return members.get(player); }

    public boolean hasRank(UUID player, TeamRank rank) {
        TeamRank r = members.get(player);
        return r != null && r.isAtLeast(rank);
    }

    public UUID owner() {
        return members.entrySet().stream().filter(e -> e.getValue() == TeamRank.OWNER)
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** Only call through ClaimsData, which keeps its player -> party index in sync. */
    public void putMember(UUID player, TeamRank rank) { members.put(player, rank); }
    /** Only call through ClaimsData, which keeps its player -> party index in sync. */
    public void removeMember(UUID player) { members.remove(player); }

    public MutableComponent displayName() {
        return Component.literal(name).withStyle(s -> s.withColor(TextColor.fromRgb(color)));
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", id);
        tag.putBoolean("personal", personal);
        tag.putString("name", name);
        tag.putInt("color", color);
        ListTag memberList = new ListTag();
        members.forEach((uuid, rank) -> {
            CompoundTag m = new CompoundTag();
            m.putUUID("id", uuid);
            m.putString("rank", rank.name());
            memberList.add(m);
        });
        tag.put("members", memberList);
        tag.put("allies", uuidList(allies));
        tag.put("invites", uuidList(invites));
        tag.put("settings", settings.save());
        return tag;
    }

    public static Team load(CompoundTag tag) {
        Team team = new Team(tag.getUUID("id"), tag.getBoolean("personal"));
        team.name = tag.getString("name");
        team.color = tag.getInt("color");
        for (Tag t : tag.getList("members", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) t;
            TeamRank rank;
            try {
                rank = TeamRank.valueOf(m.getString("rank"));
            } catch (IllegalArgumentException e) {
                rank = TeamRank.MEMBER;
            }
            team.members.put(m.getUUID("id"), rank);
        }
        for (Tag t : tag.getList("allies", Tag.TAG_INT_ARRAY)) team.allies.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("invites", Tag.TAG_INT_ARRAY)) team.invites.add(NbtUtils.loadUUID(t));
        team.settings = TeamSettings.load(tag.getCompound("settings"));
        return team;
    }

    private static ListTag uuidList(Set<UUID> uuids) {
        ListTag list = new ListTag();
        uuids.forEach(u -> list.add(NbtUtils.createUUID(u)));
        return list;
    }
}
