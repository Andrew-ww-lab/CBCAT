package com.cbcatfix.mixin;

import static com.dsvv.cbcat.registry.DataComponentRegistry.HA_STRONG_ROUND;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.crafting.munition_assembly.CartridgeAssemblyDeployerRecipe;

@Mixin(value = CartridgeAssemblyDeployerRecipe.class, remap = false)
public class RegularCartridgeDeployerMixin {
    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void cbcatfix$copyCharge(RecipeInput input, HolderLookup.Provider registries, CallbackInfoReturnable<ItemStack> callback) {
        if (callback.getReturnValue().isEmpty()) return;
        if (input.getItem(0).getOrDefault(HA_STRONG_ROUND, false)) {
            callback.getReturnValue().set(HA_STRONG_ROUND, true);
        }
    }
}
