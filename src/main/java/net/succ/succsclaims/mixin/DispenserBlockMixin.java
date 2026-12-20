package net.succ.succsclaims.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.succ.succsclaims.protection.Protection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dispensers and droppers outside a claim can't dispense into it (buckets of water or lava,
 * fire charges, bone meal...). Also covers droppers, which extend DispenserBlock.
 */
@Mixin(DispenserBlock.class)
public abstract class DispenserBlockMixin {
    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void succsclaims$stopDispensingIntoClaims(ServerLevel level, BlockState state, BlockPos pos, CallbackInfo ci) {
        BlockPos front = pos.relative(state.getValue(DispenserBlock.FACING));
        if (Protection.crossesIntoOtherClaim(level, pos, front)) ci.cancel();
    }
}
