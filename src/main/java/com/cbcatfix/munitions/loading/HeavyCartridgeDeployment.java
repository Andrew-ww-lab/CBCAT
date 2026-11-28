package com.cbcatfix.munitions.loading;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.dsvv.cbcat.crafting.HAMunitionAssemblyRecipe;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerRecipeSearchEvent;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipeParams;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import rbasamoyai.createbigcannons.index.CBCItems;

@EventBusSubscriber(modid = "cbcatfix")
public final class HeavyCartridgeDeployment {
    private static final ResourceLocation ID = ResourceLocation.parse("cbcatfix:heavy_cartridge_deploying");

    public static ResourceLocation fillingRecipeId(String powderName) {
        return ResourceLocation.fromNamespaceAndPath("cbcatfix", "sequenced_assembly/heavy_cartridge_" + powderName);
    }

    @SubscribeEvent
    public static void search(DeployerRecipeSearchEvent event) {
        var inventory = event.getInventory();
        event.addRecipe(() -> recipe(inventory.getItem(0), inventory.getItem(1), event.getBlockEntity().getLevel()), 25);
    }

    public static Optional<RecipeHolder<DeployerApplicationRecipe>> recipe(ItemStack base, ItemStack held, Level level) {
        if (level == null || held.isEmpty()) return Optional.empty();
        ItemStack result = ItemStack.EMPTY;
        boolean powder = held.is(Items.GUNPOWDER) || held.is(CBCItems.NITROPOWDER.get());
        if (!base.is(CbcatFixMunitions.INCOMPLETE_HEAVY_CARTRIDGE.get())
            || base.has(AllDataComponents.SEQUENCED_ASSEMBLY)) return Optional.empty();
        var contents = base.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).stream().toList();
        if (contents.size() != 2) return Optional.empty();
        var casing = contents.get(0);
        var charge = contents.get(1);
        // Finish partial cases from versions released before the Create sequence.
        if (charge.getCount() == 1 && powder && ItemStack.isSameItem(charge, held)) {
            result = intermediate(casing, charge, 2);
        } else if (charge.getCount() == 2) {
            result = assembleFilled(base, held, level.registryAccess());
        }
        if (result.isEmpty()) return Optional.empty();
        var recipe = new DeployerApplicationRecipe(new Step(base, held, result));
        return Optional.of(new RecipeHolder<>(ID, recipe));
    }

    public static ItemStack assembleFilled(ItemStack base, ItemStack projectile, net.minecraft.core.HolderLookup.Provider registries) {
        if (!base.is(CbcatFixMunitions.INCOMPLETE_HEAVY_CARTRIDGE.get()) || base.has(AllDataComponents.SEQUENCED_ASSEMBLY)
            || !(projectile.getItem() instanceof com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectileItem)) return ItemStack.EMPTY;
        var contents = base.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).stream().toList();
        if (contents.size() != 2 || contents.get(1).getCount() != 2
            || !com.dsvv.cbcat.registry.ItemRegister.HEAVY_AUTOCANNON_EMPTY_CARTRIDGE.isIn(contents.get(0))) return ItemStack.EMPTY;
        var powder = contents.get(1).copyWithCount(1);
        if (!powder.is(Items.GUNPOWDER) && !powder.is(CBCItems.NITROPOWDER.get())) return ItemStack.EMPTY;
        var input = CraftingInput.of(2, 2, List.of(contents.get(0), powder, powder, projectile.copyWithCount(1)));
        return new HAMunitionAssemblyRecipe().assemble(input, registries);
    }

    private static ItemStack intermediate(ItemStack casing, ItemStack powder, int amount) {
        var stack = new ItemStack(CbcatFixMunitions.INCOMPLETE_HEAVY_CARTRIDGE.get());
        stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(casing.copyWithCount(1), powder.copyWithCount(amount))));
        return stack;
    }

    private static final class Step extends ItemApplicationRecipeParams {
        Step(ItemStack base, ItemStack held, ItemStack output) {
            ingredients.add(net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, base));
            ingredients.add(Ingredient.of(held));
            results.add(new ProcessingOutput(output, 1));
        }
    }
}
