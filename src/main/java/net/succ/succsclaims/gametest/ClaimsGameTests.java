package net.succ.succsclaims.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ForcedChunksSavedData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.succ.succsclaims.Config;
import net.succ.succsclaims.SuccsClaims;
import net.succ.succsclaims.claim.ClaimManager;
import net.succ.succsclaims.claim.ForceloadManager;
import net.succ.succsclaims.data.ClaimsData;
import net.succ.succsclaims.team.Team;
import net.succ.succsclaims.team.TeamRank;

import java.util.UUID;

/**
 * Automated checks, run with ./gradlew runGameTestServer. Each test uses its own batch because
 * claims are per chunk and tests that run together are placed next to each other.
 * <p>
 * Every protection test has a control (the same thing outside any claim must happen) so a test
 * can't pass just because nothing happened at all.
 */
@GameTestHolder(SuccsClaims.MODID)
@PrefixGameTestTemplate(false)
public final class ClaimsGameTests {
    private static final String EMPTY = "empty";

    private ClaimsGameTests() {}

    // ---------------------------------------------------------------- helpers

    /** Relative x of the last block before a chunk border (absolute x % 16 == 15), away from the edges. */
    private static int borderX(GameTestHelper helper) {
        int origin = helper.absolutePos(BlockPos.ZERO).getX();
        for (int x = 8; x < 24; x++) if (((origin + x) & 15) == 15) return x;
        throw new IllegalStateException("no chunk border");
    }

    /** A team for a made-up player who is never online, owning the chunk at the relative position. */
    private static Team claimFor(GameTestHelper helper, String name, BlockPos relative) {
        MinecraftServer server = helper.getLevel().getServer();
        Team team = ClaimsData.get(server).onPlayerJoin(UUID.randomUUID(), name);
        ChunkPos chunk = new ChunkPos(helper.absolutePos(relative));
        ClaimManager.Result result = ClaimManager.claim(server, helper.getLevel().dimension(), chunk, team);
        if (result != ClaimManager.Result.SUCCESS) throw new IllegalStateException("couldn't claim: " + result);
        return team;
    }

    /** Claims every chunk touched by the relative box from..to for one new team. */
    private static Team claimArea(GameTestHelper helper, String name, BlockPos from, BlockPos to) {
        Team team = claimFor(helper, name, from);
        MinecraftServer server = helper.getLevel().getServer();
        for (int x = from.getX(); x <= to.getX(); x++) {
            for (int z = from.getZ(); z <= to.getZ(); z++) {
                ClaimManager.claim(server, helper.getLevel().dimension(), new ChunkPos(helper.absolutePos(new BlockPos(x, 0, z))), team);
            }
        }
        return team;
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static void assertNoFluid(GameTestHelper helper, BlockPos pos, String what) {
        if (!helper.getBlockState(pos).getFluidState().isEmpty()) helper.fail(what, pos);
    }

    // ---------------------------------------------------------------- protection

    @GameTest(template = EMPTY, batch = "fluids", timeoutTicks = 200)
    public static void waterStopsAtClaimBorder(GameTestHelper helper) {
        floor(helper);
        int bx = borderX(helper);
        Team team = claimFor(helper, "FluidOwner", new BlockPos(bx + 1, 1, 8));
        helper.setBlock(new BlockPos(bx - 1, 1, 8), Blocks.WATER); // two blocks from the claim
        helper.runAfterDelay(60, () -> {
            assertNoFluid(helper, new BlockPos(bx + 1, 1, 8), "water flowed into the claim");
            if (helper.getBlockState(new BlockPos(bx, 1, 8)).getFluidState().isEmpty()) {
                helper.fail("control: water didn't flow up to the border", new BlockPos(bx, 1, 8));
            }
            if (helper.getBlockState(new BlockPos(bx - 3, 1, 8)).getFluidState().isEmpty()) {
                helper.fail("control: water didn't flow away from the claim", new BlockPos(bx - 3, 1, 8));
            }
            ClaimManager.unclaimAll(helper.getLevel().getServer(), team);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "dispensers", timeoutTicks = 100)
    public static void dispenserCantDispenseIntoClaim(GameTestHelper helper) {
        floor(helper);
        int bx = borderX(helper);
        Team team = claimFor(helper, "DispenserOwner", new BlockPos(bx + 1, 1, 8));
        // Facing into the claim, and a control facing away from it
        BlockPos into = new BlockPos(bx, 1, 8), away = new BlockPos(bx - 2, 1, 8);
        helper.setBlock(into, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        helper.setBlock(away, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.WEST));
        for (BlockPos pos : new BlockPos[]{into, away}) {
            ((DispenserBlockEntity) helper.getBlockEntity(pos)).setItem(0, new ItemStack(Items.WATER_BUCKET));
        }
        helper.runAfterDelay(2, () -> {
            helper.setBlock(into.above(), Blocks.REDSTONE_BLOCK);
            helper.setBlock(away.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(20, () -> {
            assertNoFluid(helper, new BlockPos(bx + 1, 1, 8), "dispenser put water into the claim");
            if (!((DispenserBlockEntity) helper.getBlockEntity(into)).getItem(0).is(Items.WATER_BUCKET)) {
                helper.fail("dispenser facing the claim used its bucket", into);
            }
            if (helper.getBlockState(away.west()).getFluidState().isEmpty()) {
                helper.fail("control: the other dispenser didn't place water", away.west());
            }
            ClaimManager.unclaimAll(helper.getLevel().getServer(), team);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "fire", timeoutTicks = 12000)
    public static void fireCantSpreadIntoClaim(GameTestHelper helper) {
        floor(helper);
        int bx = borderX(helper);
        Team team = claimArea(helper, "FireOwner", new BlockPos(bx + 1, 1, 4), new BlockPos(bx + 4, 1, 12));
        // Fire that never goes out (on netherrack) two blocks from the claim, wool between it and the
        // claim and inside the claim. The fire keeps igniting the outside wool, which keeps trying to
        // spread into the claim.
        for (int z = 4; z <= 12; z++) {
            helper.setBlock(new BlockPos(bx - 1, 0, z), Blocks.NETHERRACK);
            helper.setBlock(new BlockPos(bx - 1, 1, z), Blocks.FIRE);
            for (int x = bx; x <= bx + 4; x++) helper.setBlock(new BlockPos(x, 1, z), Blocks.WHITE_WOOL);
        }
        // The GameTest server turns fire spread off; this batch runs alone, so turn it on for this test
        GameRules.BooleanValue fireTick = helper.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        fireTick.set(true, helper.getLevel().getServer());

        helper.onEachTick(() -> {
            for (int x = bx + 1; x <= bx + 4; x++) {
                for (int z = 4; z <= 12; z++) {
                    for (int y = 1; y <= 3; y++) {
                        if (helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.FIRE)) {
                            fireTick.set(false, helper.getLevel().getServer());
                            helper.fail("fire spread into the claim", new BlockPos(x, y, z));
                        }
                    }
                    if (!helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.WHITE_WOOL)) {
                        fireTick.set(false, helper.getLevel().getServer());
                        helper.fail("wool in the claim burned", new BlockPos(x, 1, z));
                    }
                }
            }
        });
        // Control: all the wool right outside the claim burned, so fire sat next to the claim for a while
        helper.succeedWhen(() -> {
            for (int z = 4; z <= 12; z++) {
                if (helper.getBlockState(new BlockPos(bx, 1, z)).is(Blocks.WHITE_WOOL)) {
                    helper.fail("waiting for the wool next to the claim to burn", new BlockPos(bx, 1, z));
                }
            }
            // Give the fire some more time to try to cross
            if (helper.getTick() < 3000) helper.fail("letting the fire burn a while longer");
            ClaimManager.unclaimAll(helper.getLevel().getServer(), team);
            fireTick.set(false, helper.getLevel().getServer());
        });
    }

    /** A placed Create drill can't drill into another team's claim (skipped without Create). */
    @GameTest(template = EMPTY, batch = "create", timeoutTicks = 2400)
    public static void createDrillCantDrillIntoClaim(GameTestHelper helper) {
        var drill = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:mechanical_drill"));
        var motor = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:creative_motor"));
        if (drill.isEmpty() || motor.isEmpty()) {
            helper.succeed();
            return;
        }
        floor(helper);
        int bx = borderX(helper);
        Team team = claimFor(helper, "DrillOwner", new BlockPos(bx + 1, 2, 8));
        BlockPos target = new BlockPos(bx + 1, 2, 8), control = new BlockPos(bx - 4, 2, 8);
        helper.setBlock(target, Blocks.STONE);
        helper.setBlock(control, Blocks.STONE);
        // Drill at the border pointing into the claim, and a control drill pointing away; each with its own motor behind it
        helper.setBlock(new BlockPos(bx - 1, 2, 8), facing(motor.get(), Direction.EAST));
        helper.setBlock(new BlockPos(bx, 2, 8), facing(drill.get(), Direction.EAST));
        helper.setBlock(new BlockPos(bx - 2, 2, 8), facing(motor.get(), Direction.WEST));
        helper.setBlock(new BlockPos(bx - 3, 2, 8), facing(drill.get(), Direction.WEST));

        helper.onEachTick(() -> {
            if (!helper.getBlockState(target).is(Blocks.STONE)) helper.fail("drill broke a block in the claim", target);
        });
        helper.succeedWhen(() -> {
            if (helper.getBlockState(control).is(Blocks.STONE)) helper.fail("control: waiting for the other drill to break its block", control);
            ClaimManager.unclaimAll(helper.getLevel().getServer(), team);
        });
    }

    private static BlockState facing(net.minecraft.world.level.block.Block block, Direction direction) {
        BlockState state = block.defaultBlockState();
        if (block.getStateDefinition().getProperty("facing") instanceof DirectionProperty facing) state = state.setValue(facing, direction);
        return state;
    }

    // ---------------------------------------------------------------- teams

    /** Promote, demote, transfer ownership and kick, through the real commands. */
    @GameTest(template = EMPTY, batch = "teams")
    public static void ranksThroughCommands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ClaimsData data = ClaimsData.get(server);
        // The test world is kept between runs, so use fresh names each time
        String run = Integer.toHexString(helper.getLevel().random.nextInt(0xFFFF));
        String aliceName = "Alice" + run, bobName = "Bob" + run, teamName = "Rank" + run;
        FakePlayer alice = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), aliceName));
        FakePlayer bob = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), bobName));
        data.onPlayerJoin(alice.getUUID(), aliceName);
        data.onPlayerJoin(bob.getUUID(), bobName);

        run(server, alice, "teams create " + teamName);
        Team team = data.teamOf(alice.getUUID());
        check(helper, team != null && !team.isPersonal() && team.name().equals(teamName), "team wasn't created");
        team.invites().add(bob.getUUID());
        run(server, bob, "teams join " + teamName);
        check(helper, team.isMember(bob.getUUID()), "bob didn't join");
        check(helper, team.rank(bob.getUUID()) == TeamRank.MEMBER, "bob should start as member");

        run(server, alice, "teams promote " + bobName);
        check(helper, team.rank(bob.getUUID()) == TeamRank.OFFICER, "promote didn't make bob officer");
        run(server, bob, "teams demote " + aliceName);
        check(helper, team.rank(alice.getUUID()) == TeamRank.OWNER, "an officer demoted the owner");
        run(server, alice, "teams demote " + bobName);
        check(helper, team.rank(bob.getUUID()) == TeamRank.MEMBER, "demote didn't make bob member");
        run(server, bob, "teams kick " + aliceName);
        check(helper, team.isMember(alice.getUUID()), "a member kicked the owner");

        run(server, alice, "teams transfer " + bobName);
        check(helper, team.rank(bob.getUUID()) == TeamRank.OWNER, "transfer didn't make bob owner");
        check(helper, team.rank(alice.getUUID()) == TeamRank.OFFICER, "old owner should become officer");
        check(helper, team.members().values().stream().filter(r -> r == TeamRank.OWNER).count() == 1, "more than one owner");

        run(server, bob, "teams kick " + aliceName);
        check(helper, !team.isMember(alice.getUUID()), "owner couldn't kick an officer");
        check(helper, data.teamOf(alice.getUUID()).isPersonal(), "kicked player should be back in their personal team");

        run(server, bob, "teams disband");
        check(helper, data.partyByName(teamName) == null, "disband didn't remove the team");
        helper.succeed();
    }

    /** Forceloaded chunks are only kept loaded while offline when the config allows it. */
    @GameTest(template = EMPTY, batch = "forceload")
    public static void forceloadFollowsOfflineSetting(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        boolean original = Config.FORCELOAD_WHILE_OFFLINE.get();
        try {
            BlockPos pos = new BlockPos(16, 1, 16);
            Team team = claimFor(helper, "ForceOwner", pos); // its only member is never online
            ChunkPos chunk = new ChunkPos(helper.absolutePos(pos));

            Config.FORCELOAD_WHILE_OFFLINE.set(false);
            ClaimManager.setForceLoaded(server, level.dimension(), chunk, team, true);
            check(helper, ClaimsData.get(server).claim(level.dimension(), chunk).isForceLoaded(), "chunk not marked forceloaded");
            check(helper, !hasTicket(level, chunk), "offline team's chunk was forceloaded with forceloadWhileOffline=false");

            Config.FORCELOAD_WHILE_OFFLINE.set(true);
            ForceloadManager.refreshTeam(server, team, null);
            check(helper, hasTicket(level, chunk), "chunk not forceloaded with forceloadWhileOffline=true");

            ClaimManager.unclaim(server, level.dimension(), chunk, team);
            check(helper, !hasTicket(level, chunk), "unclaiming didn't stop forceloading");
            helper.succeed();
        } finally {
            Config.FORCELOAD_WHILE_OFFLINE.set(original);
        }
    }

    private static boolean hasTicket(ServerLevel level, ChunkPos chunk) {
        ForcedChunksSavedData data = level.getDataStorage().get(ForcedChunksSavedData.factory(), ForcedChunksSavedData.FILE_ID);
        if (data == null) return false;
        // Only this test's team has a ticket on this chunk (the ticket owner type isn't public)
        return data.getEntityForcedChunks().getTickingChunks().values().stream()
                .anyMatch(chunks -> chunks.contains(chunk.toLong()));
    }

    private static void run(MinecraftServer server, FakePlayer player, String command) {
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) helper.fail(message);
    }
}
