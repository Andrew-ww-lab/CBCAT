package com.cbcatfix.mixin;

import com.cbcatfix.munitions.ClusterPayload;
import com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FuzedClusterProjectileBlock.class, remap = false)
public abstract class ClusterShellPickMixin {
    @Inject(method = "getCloneItemStack", at = @At("RETURN"), cancellable = true)
    private void cbcatfix$identifyShell(LevelReader level, BlockPos pos, BlockState state,
                                        CallbackInfoReturnable<ItemStack> callback) {
        callback.setReturnValue(ClusterPayload.identify(callback.getReturnValue()));
    }
}
