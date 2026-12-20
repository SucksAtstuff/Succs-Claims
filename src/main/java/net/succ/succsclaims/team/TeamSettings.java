package net.succ.succsclaims.team;

import net.minecraft.nbt.CompoundTag;
import net.succ.succsclaims.Config;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Per-team protection settings, changed with /teams settings. */
public class TeamSettings {
    public AccessLevel blockEdit;
    public AccessLevel blockInteract;
    public AccessLevel entityInteract;
    public AccessLevel attackEntities;
    public boolean explosions;
    public boolean mobGriefing;
    public boolean pvp;
    public FakePlayerMode fakePlayers;

    /** A setting as seen by commands and the save file: a key with a fixed set of string values. */
    public record Setting(String key, String description, List<String> values,
                          Function<TeamSettings, String> get, BiConsumer<TeamSettings, String> set) {}

    private static final List<String> ACCESS = Arrays.stream(AccessLevel.values()).map(AccessLevel::key).toList();
    private static final List<String> FAKE = Arrays.stream(FakePlayerMode.values()).map(FakePlayerMode::key).toList();
    private static final List<String> BOOL = List.of("true", "false");

    public static final List<Setting> ALL = List.of(
            access("block_edit", "who can break and place blocks", s -> s.blockEdit, (s, v) -> s.blockEdit = v),
            access("block_interact", "who can use doors, chests, machines", s -> s.blockInteract, (s, v) -> s.blockInteract = v),
            access("entity_interact", "who can right-click entities", s -> s.entityInteract, (s, v) -> s.entityInteract = v),
            access("attack_entities", "who can hurt animals and other non-hostile entities", s -> s.attackEntities, (s, v) -> s.attackEntities = v),
            bool("explosions", "explosions break blocks", s -> s.explosions, (s, v) -> s.explosions = v),
            bool("mob_griefing", "mobs can change blocks", s -> s.mobGriefing, (s, v) -> s.mobGriefing = v),
            bool("pvp", "players can hurt each other", s -> s.pvp, (s, v) -> s.pvp = v),
            new Setting("fake_players", "how machines like Create deployers are treated", FAKE,
                    s -> s.fakePlayers.key(), (s, v) -> s.fakePlayers = FakePlayerMode.valueOf(v.toUpperCase(Locale.ROOT))));

    public static TeamSettings defaults() {
        TeamSettings s = new TeamSettings();
        s.blockEdit = Config.DEFAULT_BLOCK_EDIT.get();
        s.blockInteract = Config.DEFAULT_BLOCK_INTERACT.get();
        s.entityInteract = Config.DEFAULT_ENTITY_INTERACT.get();
        s.attackEntities = Config.DEFAULT_ATTACK_ENTITIES.get();
        s.explosions = Config.DEFAULT_EXPLOSIONS.get();
        s.mobGriefing = Config.DEFAULT_MOB_GRIEFING.get();
        s.pvp = Config.DEFAULT_PVP.get();
        s.fakePlayers = Config.DEFAULT_FAKE_PLAYERS.get();
        return s;
    }

    public static Setting byKey(String key) {
        return ALL.stream().filter(s -> s.key().equals(key)).findFirst().orElse(null);
    }

    /** @return false if the value isn't valid for this setting */
    public boolean set(Setting setting, String value) {
        value = value.toLowerCase(Locale.ROOT);
        if (!setting.values().contains(value)) return false;
        setting.set().accept(this, value);
        return true;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        for (Setting s : ALL) tag.putString(s.key(), s.get().apply(this));
        return tag;
    }

    /** Settings missing from the file (e.g. added in a newer version) fall back to the config defaults. */
    public static TeamSettings load(CompoundTag tag) {
        TeamSettings settings = defaults();
        for (Setting s : ALL) {
            if (tag.contains(s.key())) settings.set(s, tag.getString(s.key()));
        }
        return settings;
    }

    private static Setting access(String key, String desc, Function<TeamSettings, AccessLevel> get, BiConsumer<TeamSettings, AccessLevel> set) {
        return new Setting(key, desc, ACCESS, s -> get.apply(s).key(),
                (s, v) -> set.accept(s, AccessLevel.valueOf(v.toUpperCase(Locale.ROOT))));
    }

    private static Setting bool(String key, String desc, Function<TeamSettings, Boolean> get, BiConsumer<TeamSettings, Boolean> set) {
        return new Setting(key, desc, BOOL, s -> String.valueOf(get.apply(s)), (s, v) -> set.accept(s, Boolean.parseBoolean(v)));
    }
}
