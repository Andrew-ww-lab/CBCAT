package com.cbcatfix.mixin;

@org.spongepowered.asm.mixin.Mixin(value = net.neoforged.neoforge.event.EventHooks.class, remap = false)
public abstract class RemovedApNeoForgeCreativeMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method = "lambda$onCreativeModeTabBuildContents$0", at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true)
    private static void cbcatfix$skipRemoved(
        net.neoforged.neoforge.common.util.InsertableLinkedOpenCustomHashSet<net.minecraft.world.item.ItemStack> parent,
        net.neoforged.neoforge.common.util.InsertableLinkedOpenCustomHashSet<net.minecraft.world.item.ItemStack> search,
        net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.CreativeModeTab.TabVisibility visibility,
        org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (((com.cbcatfix.rocket.RemovedRocketStack)(Object)stack).cbcatfix$isRemovedRocket()) ci.cancel();
    }
}
