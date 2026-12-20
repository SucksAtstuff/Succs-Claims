package net.succ.succsclaims.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.succ.succsclaims.protection.Protection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fire outside a claim can't burn or spread into it. Fire spreads two ways during its tick:
 * burning a neighbor (checkBurnOut, which says which side the fire is on), and lighting new fire
 * up to a few blocks away (only where getIgniteOdds is above 0). The fire's position is kept for
 * the length of the tick so getIgniteOdds knows where the fire is.
 */
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Unique
    private static BlockPos succsclaims$tickingFire;

    @Inject(method = "tick", at = @At("HEAD"))
    private void succsclaims$startTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        succsclaims$tickingFire = pos;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void succsclaims$endTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        succsclaims$tickingFire = null;
    }

    /** Burning (destroying or igniting) the block next to the fire. face points from that block to the fire. */
    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
    private void succsclaims$noBurningAcrossBorder(Level level, BlockPos pos, int chance, RandomSource random, int age,
                                                   Direction face, CallbackInfo ci) {
        if (Protection.crossesIntoOtherClaim(level, pos.relative(face), pos)) ci.cancel();
    }

    /** New fire is only placed where this is above 0. */
    @Inject(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I",
            at = @At("HEAD"), cancellable = true)
    private void succsclaims$noIgnitingAcrossBorder(LevelReader level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        BlockPos fire = succsclaims$tickingFire;
        if (fire != null && Protection.crossesIntoOtherClaim(level, fire, pos)) cir.setReturnValue(0);
    }
}
