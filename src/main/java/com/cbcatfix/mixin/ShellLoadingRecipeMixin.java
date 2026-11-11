package com.cbcatfix.mixin;

import com.cbcatfix.munitions.loading.ShellLoading;
import com.dsvv.cbcat.crafting.CaselessMunitionAssemblyRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.index.CBCBlocks;
import rbasamoyai.createbigcannons.index.CBCItems;

@Mixin(value = CaselessMunitionAssemblyRecipe.class, remap = false)
public abstract class ShellLoadingRecipeMixin {
    @Unique
    private static ItemStack cbcatfix$result(CraftingInput input) {
        ItemStack shell = ItemStack.EMPTY;
        int powderCharges = 0;
        int nitropowder = 0;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.is(CBCBlocks.POWDER_CHARGE.asItem())) {
                powderCharges++;
            } else if (stack.is(CBCItems.NITROPOWDER.get())) {
                nitropowder++;
            } else if (shell.isEmpty() && ShellLoading.mode(stack).isEmpty() && ShellLoading.eligible(stack)) {
                shell = stack;
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (shell.isEmpty()) return ItemStack.EMPTY;
        if (powderCharges == 1 && nitropowder == 0) return ShellLoading.withMode(shell, "charged");
        if (powderCharges == 0 && nitropowder == 3) return ShellLoading.withMode(shell, "caseless");
        return ItemStack.EMPTY;
    }

    @Inject(method = "matches", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$matches(CraftingInput input, Level level, CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(!cbcatfix$result(input).isEmpty());
    }

    @Inject(method = "assemble", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$assemble(CraftingInput input, HolderLookup.Provider registries, CallbackInfoReturnable<ItemStack> callback) {
        callback.setReturnValue(cbcatfix$result(input));
    }
}
