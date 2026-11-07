package com.cbcatfix.mixin;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Treat retained AP registry tombstones as empty in inventories and saved launcher data. */
@Mixin(ItemStack.class)
public abstract class RemovedApRocketStackMixin implements com.cbcatfix.rocket.RemovedRocketStack {
    @Shadow @Final private Item item;
    public boolean cbcatfix$isRemovedRocket() {
        return item != null && com.cbcatfix.rocket.RemovedApRockets.removed(
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item));
    }
    @Inject(method = "isEmpty", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$removeAp(CallbackInfoReturnable<Boolean> cir) {
        if (cbcatfix$isRemovedRocket()) cir.setReturnValue(true);
    }
}
