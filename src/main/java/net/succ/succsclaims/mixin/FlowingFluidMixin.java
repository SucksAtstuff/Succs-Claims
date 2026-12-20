package net.succ.succsclaims.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.succ.succsclaims.protection.Protection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stops water, lava and modded fluids flowing into a claim from outside it or from another team's claim. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    /** Every spread, sideways and downwards, ends here. pos is the block the fluid flows into. */
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void succsclaims$stopAtClaimBorder(LevelAccessor level, BlockPos pos, BlockState state, Direction direction,
                                               FluidState fluid, CallbackInfo ci) {
        if (Protection.crossesIntoOtherClaim(level, pos.relative(direction.getOpposite()), pos)) ci.cancel();
    }
}
