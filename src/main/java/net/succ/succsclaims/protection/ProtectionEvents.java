package net.succ.succsclaims.protection;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.succ.succsclaims.Config;
import net.succ.succsclaims.SuccsClaims;
import net.succ.succsclaims.team.Team;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Hooks every way of changing the world that claims protect against. */
@EventBusSubscriber(modid = SuccsClaims.MODID)
public final class ProtectionEvents {
    private ProtectionEvents() {}

    // ---------------------------------------------------------------- blocks

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof Level level)) return;
        if (!Protection.canAccess(e.getPlayer(), level, e.getPos(), s -> s.blockEdit)) {
            e.setCanceled(true);
            Protection.notifyDenied(e.getPlayer(), level, e.getPos());
        }
    }

    /** Also receives EntityMultiPlaceEvent (beds, doors). Non-player placers are covered by mob griefing. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof Level level) || !(e.getEntity() instanceof Player player)) return;
        if (!Protection.canAccess(player, level, e.getPos(), s -> s.blockEdit)) {
            e.setCanceled(true);
            Protection.notifyDenied(player, level, e.getPos());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTrample(BlockEvent.FarmlandTrampleEvent e) {
        if (e.getLevel() instanceof Level level && e.getEntity() instanceof Player player
                && !Protection.canAccess(player, level, e.getPos(), s -> s.blockEdit)) {
            e.setCanceled(true);
        }
    }

    /** Right-clicking a block: using the block (chests, doors) and using the held item on it (hoes, bone meal, placing). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        Player player = e.getEntity();
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        boolean denied = false;

        if (!Config.isInteractWhitelisted(level.getBlockState(pos))
                && !Protection.canAccess(player, level, pos, s -> s.blockInteract)) {
            e.setUseBlock(TriState.FALSE);
            denied = true;
        }
        // The item may change the clicked block or the one next to it (placing)
        BlockPos placePos = pos.relative(e.getFace() != null ? e.getFace() : e.getHitVec().getDirection());
        if (!e.getItemStack().isEmpty() && (!Protection.canAccess(player, level, pos, s -> s.blockEdit)
                || !Protection.canAccess(player, level, placePos, s -> s.blockEdit))) {
            e.setUseItem(TriState.FALSE);
            denied = true;
        }
        if (denied) Protection.notifyDenied(player, level, pos);
    }

    /** Buckets work by ray-tracing in use(), not through RightClickBlock, so check where they're aimed. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getItemStack().getItem() instanceof BucketItem bucket)) return;
        Player player = e.getEntity();
        boolean empty = bucket.content == Fluids.EMPTY;
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, empty);
        if (!(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) return;
        Level level = e.getLevel();
        BlockPos pos = bhr.getBlockPos();
        if (!Protection.canAccess(player, level, pos, s -> s.blockEdit)
                || !Protection.canAccess(player, level, pos.relative(bhr.getDirection()), s -> s.blockEdit)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            Protection.notifyDenied(player, level, pos);
        }
    }

    // ---------------------------------------------------------------- entities

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (denyEntityInteract(e.getEntity(), e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** Fires before EntityInteract for armor stands and other entities with clickable parts. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (denyEntityInteract(e.getEntity(), e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static boolean denyEntityInteract(Player player, Entity target) {
        if (target instanceof Player || Config.isEntityInteractWhitelisted(target)) return false;
        if (Protection.canAccess(player, target.level(), target.blockPosition(), s -> s.entityInteract)) return false;
        Protection.notifyDenied(player, target.level(), target.blockPosition());
        return true;
    }

    /** Melee hits on any entity, including non-living ones like item frames and minecarts. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(AttackEntityEvent e) {
        if (denyAttack(e.getEntity(), e.getTarget())) e.setCanceled(true);
    }

    /** Projectiles and other indirect damage from a player. Melee is already handled by onAttack. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent e) {
        var source = e.getSource();
        if (source.getEntity() instanceof Player attacker && source.getDirectEntity() != attacker
                && denyAttack(attacker, e.getEntity())) {
            e.setCanceled(true);
        }
    }

    private static boolean denyAttack(Player attacker, Entity target) {
        if (target instanceof Player victim) {
            if (Protection.isBypassing(attacker)) return false;
            Team at = Protection.owner(victim.level(), victim.blockPosition());
            Team from = Protection.owner(attacker.level(), attacker.blockPosition());
            boolean blocked = (at != null && !at.settings().pvp) || (from != null && !from.settings().pvp);
            if (blocked) Protection.notifyDenied(attacker, victim.level(), victim.blockPosition());
            return blocked;
        }
        if (target instanceof Enemy) return false; // hostile mobs can always be fought
        if (Protection.canAccess(attacker, target.level(), target.blockPosition(), s -> s.attackEntities)) return false;
        Protection.notifyDenied(attacker, target.level(), target.blockPosition());
        return true;
    }

    // ---------------------------------------------------------------- world

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onExplosion(ExplosionEvent.Detonate e) {
        Level level = e.getLevel();
        e.getAffectedBlocks().removeIf(pos -> {
            Team team = Protection.owner(level, pos);
            return team != null && !team.settings().explosions;
        });
        // Protect animals, item frames, armor stands etc. Players and hostile mobs still take damage.
        e.getAffectedEntities().removeIf(entity -> {
            if (entity instanceof Player || entity instanceof Enemy) return false;
            Team team = Protection.owner(level, entity.blockPosition());
            return team != null && !team.settings().explosions;
        });
    }

    /** Endermen, ravagers, withers, creeper block damage, mobs trampling farmland... */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMobGriefing(EntityMobGriefingEvent e) {
        Entity entity = e.getEntity();
        if (entity instanceof Player) return;
        Team team = Protection.owner(entity.level(), entity.blockPosition());
        if (team != null && !team.settings().mobGriefing) e.setCanGrief(false);
    }

    /**
     * Blocks a fluid creates: lava setting things on fire, and cobblestone/obsidian/basalt where
     * lava meets water. Not allowed across a claim border.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onFluidPlaceBlock(BlockEvent.FluidPlaceBlockEvent e) {
        if (Protection.crossesIntoOtherClaim(e.getLevel(), e.getLiquidPos(), e.getPos())) e.setNewState(e.getOriginalState());
    }

    /** Stops pistons pushing or pulling blocks into, out of, or inside another team's claim. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPiston(PistonEvent.Pre e) {
        if (!(e.getLevel() instanceof Level level)) return;
        Team pistonTeam = Protection.owner(level, e.getPos());
        List<BlockPos> touched = new ArrayList<>();
        touched.add(e.getFaceOffsetPos());
        PistonStructureResolver resolver = e.getStructureHelper();
        if (resolver != null && resolver.resolve()) {
            for (BlockPos pos : resolver.getToPush()) {
                touched.add(pos);
                touched.add(pos.relative(resolver.getPushDirection()));
            }
            touched.addAll(resolver.getToDestroy());
        }
        for (BlockPos pos : touched) {
            Team team = Protection.owner(level, pos);
            if (team != null && !Objects.equals(team, pistonTeam)) {
                e.setCanceled(true);
                return;
            }
        }
    }
}
