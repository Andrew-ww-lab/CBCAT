package com.cbcatfix.compat;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.munitions.ClusterPayload;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketGroundPlacement;
import com.cbcatfix.rocket.RocketStackFactory;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;

/** Examples for Create's native category. The server still owns exactly one recipe per family. */
final class ConfiguredRocketsJei {
    private static final RecipeType<RecipeHolder<CraftingRecipe>> CATEGORY =
        RecipeType.createRecipeHolderType(ResourceLocation.parse("create:mechanical_crafting"));

    private ConfiguredRocketsJei() {}

    static void registerInfo(IRecipeRegistration registration) {
        var propellant = CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get().getDefaultInstance();
        registration.addItemStackInfo(propellant, Component.translatable("jei.cbcatfix.configurable_rocket",
            RocketStackFactory.capacity(RocketBalance.Tier.SMALL), RocketStackFactory.capacity(RocketBalance.Tier.MEDIUM),
            RocketStackFactory.capacity(RocketBalance.Tier.BIG)));
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        for (var holder : level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.MECHANICAL_CRAFTING.<CraftingInput, CraftingRecipe>getType())) {
            ItemStack result = holder.value().getResultItem(level.registryAccess());
            if (!isConfiguredRocket(result)) continue;
            ItemStack charge = result.get(CBCDataComponents.PROJECTILE).copyOne();
            var tier = RocketBalance.tierForRocketItem(result.getItem());
            var rules = Component.translatable("jei.cbcatfix.rocket_rules",
                Component.translatable("tooltip.cbcatfix.rocket.class." + tier.name().toLowerCase(Locale.ROOT)),
                charge.getHoverName(), RocketStackFactory.MIN_CHARGES, RocketStackFactory.MAX_CHARGES,
                RocketStackFactory.MIN_PROPELLANT, RocketStackFactory.capacity(tier));
            if (ClusterPayload.isAssembly(charge)) {
                registration.addItemStackInfo(result, rules, Component.translatable("jei.cbcatfix.cluster_charge_rules"));
            } else {
                registration.addItemStackInfo(result, rules);
            }
        }
    }

    static void addExamples(IJeiRuntime runtime) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var manager = runtime.getRecipeManager();
        if (manager.createRecipeCategoryLookup().get().noneMatch(category -> CATEGORY.equals(category.getRecipeType()))) return;
        var examples = new ArrayList<RecipeHolder<CraftingRecipe>>();
        var replaced = new ArrayList<RecipeHolder<CraftingRecipe>>();
        for (var holder : level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.MECHANICAL_CRAFTING.<CraftingInput, CraftingRecipe>getType())) {
            if (!(holder.value() instanceof MechanicalCraftingRecipe recipe)) continue;
            ItemStack result = recipe.getResultItem(level.registryAccess());
            if (!isConfiguredRocket(result)) continue;
            ItemStack charge = result.get(CBCDataComponents.PROJECTILE).copyOne();
            var charges = ClusterPayload.isAssembly(charge) ? ClusterPayload.catalogShells().stream()
                .filter(stack -> com.cbcatfix.munitions.loading.ShellLoading.mode(stack).isEmpty()).toList() : java.util.List.of(charge);
            for (var prepared : charges) {
                var exampleId = charges.size() == 1 ? holder.id() : holder.id().withSuffix("/" +
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(prepared.getItem()).getPath());
                int maxPropellant = RocketStackFactory.maxPropellant(RocketBalance.tierForRocketItem(result.getItem()));
                int minimum = RocketStackFactory.MIN_PROPELLANT;
                int maxCharges = RocketStackFactory.MAX_CHARGES;
                var example = example(level, exampleId, recipe, prepared, RocketStackFactory.MIN_CHARGES, minimum);
                if (example == null) continue;
                examples.add(example);
                if (!replaced.contains(holder)) replaced.add(holder);
                example = example(level, exampleId, recipe, prepared, maxCharges, minimum);
                if (example != null) examples.add(example);
                example = example(level, exampleId, recipe, prepared, RocketStackFactory.MIN_CHARGES, maxPropellant);
                if (example != null) examples.add(example);
                // Demonstrate that trading one fuel slot for a charge still fits at the limit.
                example = example(level, exampleId, recipe, prepared, RocketStackFactory.MIN_CHARGES + 1, maxPropellant - 1);
                if (example != null) examples.add(example);
            }
        }
        manager.addRecipes(CATEGORY, examples);
        manager.hideRecipes(CATEGORY, replaced);
    }

    private static boolean isConfiguredRocket(ItemStack result) {
        return result.has(RocketComponents.PROPELLANT.get()) && result.has(CBCDataComponents.PROJECTILE)
            && RocketGroundPlacement.isRocket(result);
    }

    private static RecipeHolder<CraftingRecipe> example(Level level, ResourceLocation id, MechanicalCraftingRecipe recipe,
                                                       ItemStack charge, int charges, int propellant) {
        if (charge.isEmpty()) return null;
        var layout = com.cbcatfix.crafting.RocketCraftingLayout.of(recipe, charge);
        if (layout == null) return null;
        var fuel = CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get().getDefaultInstance();
        var source = recipe.getIngredients();
        var display = NonNullList.withSize(source.size(), Ingredient.EMPTY);
        var inputs = NonNullList.withSize(source.size(), ItemStack.EMPTY);
        for (int i = 0; i < source.size(); i++) {
            var ingredient = source.get(i);
            if (ingredient.isEmpty()) continue;
            ItemStack stack = ingredient.test(charge) ? charge.copy() : ingredient.getItems()[0].copyWithCount(1);
            inputs.set(i, stack);
            if (ItemStack.isSameItem(stack, charge)) charges--;
            if (ItemStack.isSameItem(stack, fuel)) propellant--;
        }
        for (int i = 0; i < source.size(); i++) {
            if (!source.get(i).isEmpty() || !layout.contains(i)) continue;
            if (charges > 0) {
                inputs.set(i, charge.copy());
                charges--;
            } else if (propellant > 0) {
                inputs.set(i, fuel.copy());
                propellant--;
            }
        }
        if (charges != 0 || propellant != 0) return null;
        // The recipe itself validates these examples, so JEI never advertises an impossible combination.
        var input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), inputs);
        ItemStack output = recipe.assemble(input, level.registryAccess());
        if (output.isEmpty()) return null;
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack stack = inputs.get(i);
            if (stack.isEmpty()) continue;
            display.set(i, ClusterPayload.isAssembly(stack) ? DataComponentIngredient.of(false, stack)
                : source.get(i).isEmpty() ? Ingredient.of(stack) : source.get(i));
        }
        int outputCharges = output.get(CBCDataComponents.PROJECTILE).copyOne().getCount();
        int outputFuel = output.get(RocketComponents.PROPELLANT.get());
        var pattern = new ShapedRecipePattern(recipe.getWidth(), recipe.getHeight(), display, Optional.empty());
        var preview = new MechanicalCraftingRecipe(recipe.getGroup(), recipe.category(), pattern, output, recipe.acceptsMirrored());
        return new RecipeHolder<>(id.withSuffix("/jei_" + outputCharges + "_" + outputFuel), preview);
    }
}
