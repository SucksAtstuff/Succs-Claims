package net.succ.succsclaims.mixin.create;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drills, saws and ploughs on moving contraptions: breaking starts when they reach a new block. */
@Mixin(value = BlockBreakingMovementBehaviour.class, remap = false)
public abstract class BlockBreakingMovementBehaviourMixin {
    @Inject(method = "visitNewPosition", at = @At("HEAD"), cancellable = true)
    private void succsclaims$noBreakingInOtherClaims(MovementContext context, BlockPos pos, CallbackInfo ci) {
        if (CreateProtection.deniedForContraption(context, pos)) ci.cancel();
    }
}
