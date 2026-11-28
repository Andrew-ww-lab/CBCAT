package com.cbcatfix.mixin;

import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(targets = "com.dsvv.cbcat.crafting.jei.CBCATJEI", remap = false)
public class CBCATJEIMixin {
    @Inject(method = "getMunitionAssemblyRecipes", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$omitObsoleteRawCasingRecipes(CallbackInfoReturnable<List<RecipeHolder<CraftingRecipe>>> callback) {
        callback.setReturnValue(List.of());
    }

    @Inject(method="getCaselessMunitionAssemblyRecipes",at=@At("HEAD"),cancellable=true)
    private void cbcatfix$loadedShellRecipes(CallbackInfoReturnable<List<RecipeHolder<CraftingRecipe>>> cir) {
        var result=new java.util.ArrayList<RecipeHolder<CraftingRecipe>>();int index=0;
        for(var output:com.cbcatfix.munitions.loading.ShellLoading.catalog()) {
            var ingredients=net.minecraft.core.NonNullList.<net.minecraft.world.item.crafting.Ingredient>create();
            var shell = output.getItem().getDefaultInstance();
            if (output.has(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE)) {
                shell.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE,
                    output.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE));
                shell.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES,
                    output.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES));
            }
            ingredients.add(net.minecraft.world.item.crafting.Ingredient.of(shell));
            boolean charged=com.cbcatfix.munitions.loading.ShellLoading.mode(output).equals("charged");
            for(int i=0;i<(charged?1:3);i++)ingredients.add(net.minecraft.world.item.crafting.Ingredient.of(charged?rbasamoyai.createbigcannons.index.CBCBlocks.POWDER_CHARGE.asItem():rbasamoyai.createbigcannons.index.CBCItems.NITROPOWDER.get()));
            result.add(new RecipeHolder<>(net.minecraft.resources.ResourceLocation.parse("cbcatfix:display/shell_loading_"+index++),new net.minecraft.world.item.crafting.ShapelessRecipe("",net.minecraft.world.item.crafting.CraftingBookCategory.MISC,output,ingredients)));
        }
        cir.setReturnValue(result);
    }

    @Inject(method = "getClusterMunitionAssemblyRecipes", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$useRealClusterRecipes(CallbackInfoReturnable<List<RecipeHolder<CraftingRecipe>>> cir) {
        cir.setReturnValue(List.of());
    }
    @Inject(method = "getRocketAssemblyRecipes", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$getSmallRocketRecipes(CallbackInfoReturnable<List<RecipeHolder<CraftingRecipe>>> cir) {
        // Create registers the real mechanical recipes in its own JEI category.
        cir.setReturnValue(List.of());
    }

    @Inject(method = "getMediumRocketAssemblyRecipes", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$getMediumAndBigRocketRecipes(CallbackInfoReturnable<List<RecipeHolder<CraftingRecipe>>> cir) {
        cir.setReturnValue(List.of());
    }
}
