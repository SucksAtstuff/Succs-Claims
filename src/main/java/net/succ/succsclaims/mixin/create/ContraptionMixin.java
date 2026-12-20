package net.succ.succsclaims.mixin.create;

import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.succ.succsclaims.protection.Protection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Pistons, bearings, gantries, minecart contraptions etc. can't pick up blocks from another
 * team's claim. Create shows the exception's message on the block, like other assembly errors.
 */
@Mixin(value = Contraption.class, remap = false)
public abstract class ContraptionMixin {
    @Shadow
    public BlockPos anchor;
    @Shadow
    protected Map<BlockPos, StructureTemplate.StructureBlockInfo> blocks;

    @Inject(method = "searchMovedStructure", at = @At("RETURN"))
    private void succsclaims$noAssemblingClaimedBlocks(Level level, BlockPos pos, Direction direction,
                                                       CallbackInfoReturnable<Boolean> cir) throws AssemblyException {
        if (!cir.getReturnValueZ() || anchor == null || blocks == null) return;
        for (BlockPos local : blocks.keySet()) {
            BlockPos world = anchor.offset(local);
            if (Protection.crossesIntoOtherClaim(level, pos, world)) {
                throw new AssemblyException(Component.literal("Some of these blocks are in another team's claim"));
            }
        }
    }
}
