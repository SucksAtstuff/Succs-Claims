package net.succ.succsclaims.mixin.create;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import net.minecraft.core.BlockPos;
import net.succ.succsclaims.protection.Protection;

/** Shared checks for the Create mixins. Only loaded when Create is installed. */
public final class CreateProtection {
    private CreateProtection() {}

    /**
     * A moving contraption may break/harvest a block only if the block is unclaimed or claimed by
     * the same team as where the contraption was assembled. Its anchor is that assembly position.
     */
    public static boolean deniedForContraption(MovementContext context, BlockPos target) {
        if (context.world == null) return false;
        BlockPos from = context.contraption != null && context.contraption.anchor != null
                ? context.contraption.anchor
                : BlockPos.containing(context.position);
        return Protection.crossesIntoOtherClaim(context.world, from, target);
    }
}
