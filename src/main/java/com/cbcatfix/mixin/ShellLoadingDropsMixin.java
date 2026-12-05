package com.cbcatfix.mixin;

import com.cbcatfix.munitions.loading.ShellLoading;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(BlockBehaviour.class)
public abstract class ShellLoadingDropsMixin {
    @Inject(method = "getDrops", at = @At("RETURN"), cancellable = true)
    private void cbcatfix$restoreLoading(BlockState state, LootParams.Builder builder,
                                         CallbackInfoReturnable<List<ItemStack>> callback) {
        List<ItemStack> drops = callback.getReturnValue();
        if (drops.isEmpty()) return;
        ItemStack base = ShellLoading.base(state.getBlock());
        boolean cluster = state.is(com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.get());
        if (base.isEmpty() && !cluster) return;

        BlockPos pos = BlockPos.containing(builder.getParameter(LootContextParams.ORIGIN));
        ItemStack shell = state.getBlock().getCloneItemStack(builder.getLevel(), pos, state);
        List<ItemStack> result = new ArrayList<>(drops.size());
        for (ItemStack drop : drops) {
            if (drop.is(base.getItem()) || drop.is(state.getBlock().asItem())) {
                ItemStack loaded = shell.copyWithCount(drop.getCount());
                loaded.applyComponents(drop.getComponentsPatch());
                ItemStack resultShell = cluster ? loaded : ShellLoading.withMode(loaded, ShellLoading.mode(base));
                resultShell.setCount(drop.getCount());
                result.add(com.cbcatfix.munitions.ClusterPayload.identify(resultShell));
            } else {
                result.add(drop);
            }
        }
        callback.setReturnValue(result);
    }
}
