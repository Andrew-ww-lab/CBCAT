package com.cbcatfix.mixin;

import com.cbcatfix.rocket.PodWelds;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "rbasamoyai.createbigcannons.compat.simulated.SimulatedCompat", remap = false)
public class SimulatedPodAttachmentMixin {
    @Inject(method = "attachedCheckCannons", at = @At("HEAD"), cancellable = true)
    private static void cbcatfix$attachPods(BlockState state, Level level, BlockPos pos, BlockPos offset,
                                            CallbackInfoReturnable<CheckResult> callback) {
        Direction face = Direction.fromDelta(offset.getX(), offset.getY(), offset.getZ());
        if (face == null) return;
        CheckResult result = PodWelds.attached(state, level, pos, face);
        if (result != CheckResult.PASS) callback.setReturnValue(result);
    }
}
