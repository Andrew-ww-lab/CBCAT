package com.cbcatfix.compat;

import com.cbcatfix.rocket.LegacySmallLaunchers;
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

    @Override public void registerItemSubtypes(mezz.jei.api.registration.ISubtypeRegistration registration) {
        for(var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if(!com.cbcatfix.munitions.loading.ShellLoading.eligible(item.getDefaultInstance()))continue;
            registration.registerSubtypeInterpreter(item,
                (mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter<net.minecraft.world.item.ItemStack>)
                (stack, context) -> com.cbcatfix.munitions.loading.ShellLoading.mode(stack) + ":" + stack.getOrDefault(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE, ""));
        }
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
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
            .filter(LegacySmallLaunchers::isLegacy).toList();
        // JEI normally omits them already because the creative entries were removed.
        if (!hidden.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
    }
}
