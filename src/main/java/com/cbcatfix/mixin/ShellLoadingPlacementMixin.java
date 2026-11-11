package com.cbcatfix.mixin;

import com.cbcatfix.munitions.loading.ShellLoading;
import com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlockEntity;
import com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class ShellLoadingPlacementMixin {
    @Inject(method = "getPlacementState", at = @At("RETURN"), cancellable = true)
    private void cbcatfix$placementState(BlockPlaceContext context, CallbackInfoReturnable<BlockState> callback) {
        Block backend = ShellLoading.backend(context.getItemInHand());
        BlockState original = callback.getReturnValue();
        if (backend != null && original != null) callback.setReturnValue(backend.withPropertiesOf(original));
    }

    // CBCAT reads the held stack after placement. Placing the last shell consumes that stack.
    @Inject(method = "updateBlockEntityComponents", at = @At("RETURN"))
    private static void cbcatfix$placeCluster(Level level, BlockPos pos, ItemStack stack, CallbackInfo callback) {
        if (stack.getItem() instanceof FuzedClusterProjectileBlockItem item
                && level.getBlockEntity(pos) instanceof FuzedClusterProjectileBlockEntity cluster) {
            cluster.setProjectile(item.getProjectileFromStack(stack));
            cluster.setSecondaryFuzes(item.getFuzesFromStack(stack));
            cluster.setChanged();
        }
    }
}
