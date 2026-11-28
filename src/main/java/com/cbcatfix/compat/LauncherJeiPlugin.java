package com.cbcatfix.compat;

import com.cbcatfix.rocket.LegacySmallLaunchers;
import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.munitions.loading.ShellLoading;
import com.dsvv.cbcat.registry.DataComponentRegistry;
import java.util.function.Function;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

/** Discovered only by JEI; no common initializer references optional JEI types. */
@JeiPlugin
public final class LauncherJeiPlugin implements IModPlugin {
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("cbcatfix", "launcher_progression");
    }

    @Override public void registerRecipes(mezz.jei.api.registration.IRecipeRegistration registration) {
        var propellant = com.cbcatfix.munitions.CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get().getDefaultInstance();
        registration.addItemStackInfo(propellant, net.minecraft.network.chat.Component.translatable(
            "jei.cbcatfix.configurable_rocket", com.cbcatfix.rocket.RocketStackFactory.capacity(com.cbcatfix.rocket.RocketBalance.Tier.SMALL),
            com.cbcatfix.rocket.RocketStackFactory.capacity(com.cbcatfix.rocket.RocketBalance.Tier.MEDIUM),
            com.cbcatfix.rocket.RocketStackFactory.capacity(com.cbcatfix.rocket.RocketBalance.Tier.BIG)));
    }

    @Override public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(CbcatFixMunitions.INCOMPLETE_HEAVY_CARTRIDGE.get(),
            new StackSubtype(LauncherJeiPlugin::cartridgeSubtype));
        var shells = new StackSubtype(stack -> ShellLoading.mode(stack) + ":"
            + stack.getOrDefault(DataComponentRegistry.CLUSTER_PROJECTILE, ""));
        for (var item : BuiltInRegistries.ITEM) {
            if (ShellLoading.eligible(item.getDefaultInstance()))
                registration.registerSubtypeInterpreter(item, shells);
        }
    }

    private static String cartridgeSubtype(ItemStack stack) {
        var contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).stream().toList();
        if (contents.size() != 2) return "";
        var powder = contents.get(1);
        return BuiltInRegistries.ITEM.getKey(powder.getItem()) + "/" + powder.getCount();
    }

    /** Preserve historical JEI bookmark strings and its null representation for an unconfigured item. */
    private record StackSubtype(Function<ItemStack, String> key) implements ISubtypeInterpreter<ItemStack> {
        @Override public Object getSubtypeData(ItemStack stack, UidContext context) {
            String value = key.apply(stack);
            return value.isEmpty() ? null : value;
        }

        @Override public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            return key.apply(stack);
        }
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        HeavyCartridgeJei.addRecipes(runtime);
        var ingredients = runtime.getIngredientManager();
        var currentClusters = com.cbcatfix.munitions.ClusterPayload.catalogShells();
        var clusterItems = currentClusters.stream().map(net.minecraft.world.item.ItemStack::getItem).collect(java.util.stream.Collectors.toSet());
        var oldClusters = ingredients.getAllIngredients(VanillaTypes.ITEM_STACK).stream().filter(stack -> clusterItems.contains(stack.getItem())).toList();
        if (!oldClusters.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, oldClusters);
        ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, currentClusters);
        var legacyShells = ingredients.getAllIngredients(VanillaTypes.ITEM_STACK).stream()
            .filter(stack -> stack.getItem() instanceof net.minecraft.world.item.BlockItem block && !com.cbcatfix.munitions.loading.ShellLoading.base(block.getBlock()).isEmpty()).toList();
        if(!legacyShells.isEmpty())ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,legacyShells);
        ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK,com.cbcatfix.munitions.loading.ShellLoading.catalog());
        var hidden = ingredients.getAllIngredients(VanillaTypes.ITEM_STACK).stream()
            .filter(stack -> LegacySmallLaunchers.isLegacy(stack) || com.cbcatfix.rocket.RocketStackFactory.isLegacyIngredient(stack) || (!com.cbcatfix.rocket.RocketControlModule.integrationAvailable()
                && stack.is(com.cbcatfix.munitions.CbcatFixMunitions.ROCKET_CONTROL_MODULE.get()))).toList();
        // JEI normally omits them already because the creative entries were removed.
        if (!hidden.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
    }
}
