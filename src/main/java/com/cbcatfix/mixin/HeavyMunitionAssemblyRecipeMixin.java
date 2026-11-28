package com.cbcatfix.mixin;

import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectileItem;
import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.HeavyAutocannonCartridgeItem;
import com.dsvv.cbcat.crafting.HAMunitionAssemblyRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the recipe's charge selection, but insert the actual input projectile. */
@Mixin(value = HAMunitionAssemblyRecipe.class, remap = false)
public class HeavyMunitionAssemblyRecipeMixin {
    private static ItemStack filledResult(CraftingInput input, HolderLookup.Provider registries) {
        var items = input.items().stream().filter(stack -> !stack.isEmpty()).toList();
        if (items.size() != 2) return ItemStack.EMPTY;
        boolean firstIsCase = items.get(0).is(com.cbcatfix.munitions.CbcatFixMunitions.INCOMPLETE_HEAVY_CARTRIDGE.get());
        return com.cbcatfix.munitions.loading.HeavyCartridgeDeployment.assembleFilled(
            items.get(firstIsCase ? 0 : 1), items.get(firstIsCase ? 1 : 0), registries);
    }

    @Inject(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$requireFilledCase(CraftingInput input, net.minecraft.world.level.Level level, CallbackInfoReturnable<Boolean> callback) {
        if (input.items().stream().anyMatch(com.dsvv.cbcat.registry.ItemRegister.HEAVY_AUTOCANNON_EMPTY_CARTRIDGE::isIn)) {
            callback.setReturnValue(false);
        } else if (input.items().stream().anyMatch(stack -> stack.is(com.cbcatfix.munitions.CbcatFixMunitions.INCOMPLETE_HEAVY_CARTRIDGE.get()))) {
            callback.setReturnValue(!filledResult(input, level.registryAccess()).isEmpty());
        }
    }

    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$assembleFilledCase(CraftingInput input, HolderLookup.Provider registries, CallbackInfoReturnable<ItemStack> callback) {
        if (input.items().stream().anyMatch(stack -> stack.is(com.cbcatfix.munitions.CbcatFixMunitions.INCOMPLETE_HEAVY_CARTRIDGE.get()))) {
            callback.setReturnValue(filledResult(input, registries));
        }
    }

    @Inject(method = "assemble", at = @At("RETURN"), cancellable = true)
    private void cbcatfix$preserveProjectile(CraftingInput input, HolderLookup.Provider registries,
        CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result.isEmpty()) return;
        for (ItemStack stack : input.items()) {
            if (stack.getItem() instanceof HeavyAutocannonCartridgeItem) {
                var strong = result.get(com.dsvv.cbcat.registry.DataComponentRegistry.HA_STRONG_ROUND);
                result.applyComponents(stack.getComponentsPatch());
                result.set(com.dsvv.cbcat.registry.DataComponentRegistry.HA_STRONG_ROUND, strong);
                break;
            }
        }
        for (ItemStack stack : input.items()) {
            if (stack.getItem() instanceof AbstractHeavyAutocannonProjectileItem) {
                HeavyAutocannonCartridgeItem.writeProjectile(stack.copyWithCount(1), result);
                cir.setReturnValue(result);
                return;
            }
        }
    }
}
