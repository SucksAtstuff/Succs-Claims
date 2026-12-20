package net.succ.succsclaims.mixin.create;

import com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.succ.succsclaims.protection.Protection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Placed (not moving) mechanical drills and saws can't break into another team's claim. */
@Mixin(value = BlockBreakingKineticBlockEntity.class, remap = false)
public abstract class BlockBreakingKineticBlockEntityMixin {
    @Shadow
    protected BlockPos breakingPos;

    @Inject(method = "canBreak", at = @At("HEAD"), cancellable = true)
    private void succsclaims$noBreakingIntoOtherClaims(BlockState state, float hardness, CallbackInfoReturnable<Boolean> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (breakingPos != null && self.getLevel() != null
                && Protection.crossesIntoOtherClaim(self.getLevel(), self.getBlockPos(), breakingPos)) {
            cir.setReturnValue(false);
        }
    }
}
