package com.cbcatfix.compat;

import com.cbcatfix.munitions.loading.HeavyCartridgeDeployment;
import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectileItem;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import rbasamoyai.createbigcannons.index.CBCItems;

final class HeavyCartridgeJei {
    static void addRecipes(IJeiRuntime runtime) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var rows = new ArrayList<RecipeHolder<DeployerApplicationRecipe>>();
        for (var powder : List.of(Items.GUNPOWDER, CBCItems.NITROPOWDER.get())) {
            var name = BuiltInRegistries.ITEM.getKey(powder).getPath();
            var prefix = "heavy_cartridge/" + name + "/";
            var holder = level.getRecipeManager().byKey(HeavyCartridgeDeployment.fillingRecipeId(name));
            if (holder.isEmpty()) continue;
            var filled = holder.get().value().getResultItem(level.registryAccess());
            for (var item : BuiltInRegistries.ITEM) {
                if (item instanceof AbstractHeavyAutocannonProjectileItem) {
                    var id = BuiltInRegistries.ITEM.getKey(item);
                    addStep(rows, prefix + id.getNamespace() + "/" + id.getPath(), filled, item.getDefaultInstance(), level);
                }
            }
        }
        RecipeType<RecipeHolder<DeployerApplicationRecipe>> type =
            RecipeType.createRecipeHolderType(ResourceLocation.parse("create:deploying"));
        runtime.getRecipeManager().addRecipes(type, rows);
        var crafting = new ArrayList<RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>>();
        for (var row : rows) {
            var step = row.value();
            var manual = new net.minecraft.world.item.crafting.ShapelessRecipe("",
                net.minecraft.world.item.crafting.CraftingBookCategory.MISC,
                step.getResultItem(level.registryAccess()), step.getIngredients());
            crafting.add(new RecipeHolder<>(row.id().withPrefix("crafting/"), manual));
        }
        runtime.getRecipeManager().addRecipes(mezz.jei.api.constants.RecipeTypes.CRAFTING, crafting);
    }

    private static ItemStack addStep(List<RecipeHolder<DeployerApplicationRecipe>> rows, String path,
                                    ItemStack base, ItemStack held, Level level) {
        var step = HeavyCartridgeDeployment.recipe(base, held, level);
        if (step.isEmpty()) return ItemStack.EMPTY;
        var recipe = step.get().value();
        rows.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("cbcatfix", path), recipe));
        return recipe.getResultItem(level.registryAccess());
    }
}
