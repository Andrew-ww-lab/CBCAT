package com.cbcatfix.mixin;

import com.cbcatfix.rocket.LegacySmallLaunchers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
abstract class FrozenRailPlacementMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$preventRailPlacement(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> result) {
        if (LegacySmallLaunchers.isFrozenRail(context.getItemInHand())) result.setReturnValue(InteractionResult.FAIL);
    }
}
