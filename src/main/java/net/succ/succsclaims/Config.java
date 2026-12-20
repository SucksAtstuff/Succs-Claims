package net.succ.succsclaims;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.succ.succsclaims.team.AccessLevel;
import net.succ.succsclaims.team.FakePlayerMode;

import java.util.List;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // --- Claims ---
    public static final ModConfigSpec.IntValue MAX_CLAIMS_PER_PLAYER;
    public static final ModConfigSpec.IntValue MAX_FORCELOADS_PER_PLAYER;
    public static final ModConfigSpec.IntValue MAX_COMMAND_RADIUS;
    public static final ModConfigSpec.BooleanValue FORCELOAD_WHILE_OFFLINE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DIMENSION_BLACKLIST;
    public static final ModConfigSpec.BooleanValue SHOW_ENTER_MESSAGES;

    // --- Protection ---
    public static final ModConfigSpec.ConfigValue<List<? extends String>> INTERACT_WHITELIST;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ENTITY_INTERACT_WHITELIST;

    // --- Defaults for new teams (each team can change its own with /teams settings) ---
    public static final ModConfigSpec.EnumValue<AccessLevel> DEFAULT_BLOCK_EDIT;
    public static final ModConfigSpec.EnumValue<AccessLevel> DEFAULT_BLOCK_INTERACT;
    public static final ModConfigSpec.EnumValue<AccessLevel> DEFAULT_ENTITY_INTERACT;
    public static final ModConfigSpec.EnumValue<AccessLevel> DEFAULT_ATTACK_ENTITIES;
    public static final ModConfigSpec.BooleanValue DEFAULT_EXPLOSIONS;
    public static final ModConfigSpec.BooleanValue DEFAULT_MOB_GRIEFING;
    public static final ModConfigSpec.BooleanValue DEFAULT_PVP;
    public static final ModConfigSpec.EnumValue<FakePlayerMode> DEFAULT_FAKE_PLAYERS;

    static {
        B.push("claims");
        MAX_CLAIMS_PER_PLAYER = B.comment("Chunks each player can claim. A team's limit is this times its member count.")
                .defineInRange("maxClaimsPerPlayer", 500, 0, 100_000);
        MAX_FORCELOADS_PER_PLAYER = B.comment("Claimed chunks each player can forceload. A team's limit is this times its member count.")
                .defineInRange("maxForceloadsPerPlayer", 25, 0, 100_000);
        MAX_COMMAND_RADIUS = B.comment("Largest radius allowed in /claim, /unclaim and /claims forceload.")
                .defineInRange("maxCommandRadius", 5, 0, 32);
        FORCELOAD_WHILE_OFFLINE = B.comment("Keep a team's forceloaded chunks loaded when none of its members are online.")
                .define("forceloadWhileOffline", true);
        DIMENSION_BLACKLIST = B.comment("Dimensions where chunks can't be claimed, e.g. \"minecraft:the_end\".")
                .defineListAllowEmpty("dimensionBlacklist", List.of(), () -> "", o -> o instanceof String);
        SHOW_ENTER_MESSAGES = B.comment("Show a message above the hotbar when walking into or out of a claim.")
                .define("showEnterMessages", true);
        B.pop();

        B.push("protection");
        INTERACT_WHITELIST = B.comment("Blocks anyone can right-click in any claim.")
                .defineListAllowEmpty("interactWhitelist",
                        List.of("minecraft:crafting_table", "minecraft:ender_chest", "minecraft:enchanting_table"),
                        () -> "", o -> o instanceof String);
        ENTITY_INTERACT_WHITELIST = B.comment("Entities anyone can right-click in any claim, e.g. \"minecraft:villager\".")
                .defineListAllowEmpty("entityInteractWhitelist", List.of(), () -> "", o -> o instanceof String);
        B.pop();

        B.comment("Settings new teams start with. Changing these does not affect teams that already exist.").push("teamDefaults");
        DEFAULT_BLOCK_EDIT = B.comment("Who can break and place blocks.").defineEnum("blockEdit", AccessLevel.ALLIES);
        DEFAULT_BLOCK_INTERACT = B.comment("Who can use doors, chests, buttons, machines...").defineEnum("blockInteract", AccessLevel.ALLIES);
        DEFAULT_ENTITY_INTERACT = B.comment("Who can right-click entities (item frames, armor stands, animals...).").defineEnum("entityInteract", AccessLevel.ALLIES);
        DEFAULT_ATTACK_ENTITIES = B.comment("Who can hurt non-hostile entities (animals, item frames, minecarts...).").defineEnum("attackEntities", AccessLevel.ALLIES);
        DEFAULT_EXPLOSIONS = B.comment("Explosions can break blocks in the claim.").define("explosions", false);
        DEFAULT_MOB_GRIEFING = B.comment("Mobs (endermen, ravagers...) can change blocks in the claim.").define("mobGriefing", false);
        DEFAULT_PVP = B.comment("Players can hurt each other in the claim.").define("pvp", true);
        DEFAULT_FAKE_PLAYERS = B.comment("Fake players (Create deployers etc). ALLOW, DENY, or CHECK_OWNER: allowed if the machine's owner would be.")
                .defineEnum("fakePlayers", FakePlayerMode.CHECK_OWNER);
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}

    public static boolean isClaimable(ResourceKey<Level> dimension) {
        return !DIMENSION_BLACKLIST.get().contains(dimension.location().toString());
    }

    public static boolean isInteractWhitelisted(BlockState state) {
        return INTERACT_WHITELIST.get().contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }

    public static boolean isEntityInteractWhitelisted(Entity entity) {
        return ENTITY_INTERACT_WHITELIST.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
    }
}
