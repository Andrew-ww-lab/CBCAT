package com.cbcatfix.mixin;

import static com.dsvv.cbcat.registry.DataComponentRegistry.HA_STRONG_ROUND;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.crafting.munition_assembly.CartridgeAssemblyRecipe;
import rbasamoyai.createbigcannons.index.CBCItems;

@Mixin(value = CartridgeAssemblyRecipe.class, remap = false)
public class RegularCartridgeAssemblyMixin {
    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void cbcatfix$copyCharge(CraftingInput input, HolderLookup.Provider registries, CallbackInfoReturnable<ItemStack> callback) {
        if (callback.getReturnValue().isEmpty()) return;
        for (ItemStack stack : input.items()) {
            if (CBCItems.FILLED_AUTOCANNON_CARTRIDGE.isIn(stack) && stack.getOrDefault(HA_STRONG_ROUND, false)) {
                callback.getReturnValue().set(HA_STRONG_ROUND, true);
                return;
            }
        }
    }
}
