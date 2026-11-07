package com.cbcatfix.mixin;

@org.spongepowered.asm.mixin.Mixin(targets = "net.minecraft.world.item.CreativeModeTab$ItemDisplayBuilder")
public abstract class RemovedApCreativeMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method = "accept", at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true)
    private void cbcatfix$skipRemoved(net.minecraft.world.item.ItemStack stack,
        net.minecraft.world.item.CreativeModeTab.TabVisibility visibility,
        org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (((com.cbcatfix.rocket.RemovedRocketStack)(Object)stack).cbcatfix$isRemovedRocket()) ci.cancel();
    }
}
