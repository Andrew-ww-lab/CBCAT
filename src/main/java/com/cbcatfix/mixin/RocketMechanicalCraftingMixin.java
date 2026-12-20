package com.cbcatfix.mixin;

import com.cbcatfix.rocket.RocketGroundPlacement;
import com.cbcatfix.rocket.RocketStackFactory;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

import java.util.List;

/** Keep Create's consumption while resolving the extra inputs and the real output components. */
@Mixin(value = MechanicalCraftingRecipe.class, remap = false)
public abstract class RocketMechanicalCraftingMixin extends ShapedRecipe {
    protected RocketMechanicalCraftingMixin(String group, CraftingBookCategory category,
        ShapedRecipePattern pattern, ItemStack result) {
        super(group, category, pattern, result);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        if (cbcatfix$isConfiguredRocket(result)) return cbcatfix$assembleConfigured(input, result);
        if (com.cbcatfix.munitions.ClusterPayload.isAssembly(result))
            return com.cbcatfix.munitions.ClusterPayload.assemble(input, result);
        if (cbcatfix$isWarheadAssembly(result) && input.items().stream()
            .anyMatch(stack -> !com.cbcatfix.crafting.AmmunitionFuzes.isCleanPayload(stack))) return ItemStack.EMPTY;
        if (!cbcatfix$isRocketAssembly(result)) return result;
        ItemStack template = result.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY).copyOne();
        ItemStack payload = cbcatfix$payload(input, template);
        if (payload.isEmpty()) return ItemStack.EMPTY;
        result.set(CBCDataComponents.PROJECTILE,
            ItemContainerContents.fromItems(List.of(payload.copyWithCount(template.getCount()))));
        return result;
    }

    @Inject(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
        at = @At("HEAD"), cancellable = true)
    private void cbcatfix$matchConfigured(CraftingInput input, Level level, CallbackInfoReturnable<Boolean> cir) {
        ItemStack result = getResultItem(level.registryAccess());
        if (cbcatfix$isConfiguredRocket(result)) {
            cir.setReturnValue(!cbcatfix$assembleConfigured(input, result.copy()).isEmpty());
        }
    }

    @Unique
    private ItemStack cbcatfix$assembleConfigured(CraftingInput input, ItemStack result) {
        if (input.width() != getWidth() || input.height() != getHeight()) return ItemStack.EMPTY;
        var fuel = com.cbcatfix.munitions.CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get();
        ItemStack template = result.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY).copyOne();
        if (template.isEmpty()) return ItemStack.EMPTY;
        var layout = com.cbcatfix.crafting.RocketCraftingLayout.of(this, template);
        if (layout == null) return ItemStack.EMPTY;
        int charges = 0;
        int propellant = 0;
        var ingredients = getIngredients();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            var expected = ingredients.get(i);
            if (!expected.isEmpty() && !expected.test(stack)) return ItemStack.EMPTY;
            if (stack.isEmpty()) continue;
            if (expected.isEmpty() && !layout.contains(i)) return ItemStack.EMPTY;
            // Each occupied crafter supplies one item. The stack count belongs to its inventory.
            if (stack.is(fuel)) propellant++;
            else if (cbcatfix$matchesCharge(stack, template)) charges++;
            else if (expected.isEmpty()) return ItemStack.EMPTY;
        }
        int capacity = RocketStackFactory.capacity(com.cbcatfix.rocket.RocketBalance.tierForRocketItem(result.getItem()));
        if (charges < RocketStackFactory.MIN_CHARGES || charges > RocketStackFactory.MAX_CHARGES
            || propellant < RocketStackFactory.MIN_PROPELLANT || charges + propellant > capacity) return ItemStack.EMPTY;
        ItemStack payload = cbcatfix$payload(input, template);
        if (payload.isEmpty()) return ItemStack.EMPTY;
        result.set(CBCDataComponents.PROJECTILE, ItemContainerContents.fromItems(List.of(payload.copyWithCount(charges))));
        result.set(com.cbcatfix.rocket.RocketComponents.PROPELLANT.get(), propellant);
        return result;
    }

    @Inject(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
        at = @At("RETURN"), cancellable = true)
    private void cbcatfix$requireCompatiblePayloads(CraftingInput input, Level level,
        CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        ItemStack result = this.getResultItem(level.registryAccess());
        if (com.cbcatfix.munitions.ClusterPayload.isAssembly(result)) {
            if (com.cbcatfix.munitions.ClusterPayload.assemble(input, result.copy()).isEmpty()) cir.setReturnValue(false);
            return;
        }
        if (cbcatfix$isWarheadAssembly(result) && input.items().stream()
            .anyMatch(stack -> !com.cbcatfix.crafting.AmmunitionFuzes.isCleanPayload(stack))) {
            cir.setReturnValue(false);
            return;
        }
        if (!cbcatfix$isRocketAssembly(result)) return;
        ItemStack template = result.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY).copyOne();
        if (cbcatfix$payload(input, template).isEmpty()) cir.setReturnValue(false);
    }

    @Unique
    private static boolean cbcatfix$isConfiguredRocket(ItemStack result) {
        return result.has(com.cbcatfix.rocket.RocketComponents.PROPELLANT.get()) && RocketGroundPlacement.isRocket(result);
    }

    @Unique
    private static boolean cbcatfix$isRocketAssembly(ItemStack result) {
        return RocketGroundPlacement.isRocket(result) && RocketStackFactory.usesConfiguredFuel(result);
    }

    @Unique
    private static boolean cbcatfix$isWarheadAssembly(ItemStack result) {
        // These combine several shells into one new warhead, which cannot retain several main fuzes.
        return result.is(com.cbcatfix.munitions.CbcatFixMunitions.HEAVY_HE_SHELL_ITEM.get())
            || result.is(com.cbcatfix.munitions.CbcatFixMunitions.HEAT_SHELL_ITEM.get())
            || result.is(com.cbcatfix.munitions.CbcatFixMunitions.FLAK_SHELL_ITEM.get());
    }

    @Unique
    private static boolean cbcatfix$matchesCharge(ItemStack stack, ItemStack template) {
        return ItemStack.isSameItem(stack, template) || (com.cbcatfix.munitions.ClusterPayload.isAssembly(template)
            && com.cbcatfix.munitions.ClusterPayload.isAssembly(stack));
    }

    @Unique
    private static ItemStack cbcatfix$payload(CraftingInput input, ItemStack template) {
        ItemStack selected = ItemStack.EMPTY;
        var clusterFuzes = new java.util.ArrayList<ItemStack>();
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (!cbcatfix$matchesCharge(stack, template)) continue;
            if (com.cbcatfix.munitions.ClusterPayload.isAssembly(stack)) {
                String type = stack.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE);
                if (type == null || com.cbcatfix.munitions.ClusterPayload.part(type) == null) return ItemStack.EMPTY;
            }
            if (com.cbcatfix.munitions.ClusterPayload.isAssembly(stack)
                ? com.cbcatfix.crafting.AmmunitionFuzes.hasFuze(stack)
                : !com.cbcatfix.crafting.AmmunitionFuzes.isCleanPayload(stack)) return ItemStack.EMPTY;
            // Native unfuzing can leave an empty container. It is equivalent to an absent fuze.
            ItemStack clean = stack.copy();
            clean.remove(CBCDataComponents.FUZE);
            if (com.cbcatfix.munitions.ClusterPayload.isAssembly(clean)) {
                // Matching submunition types can carry different secondary fuzes.
                // Preserve each set in crafter order, including unoccupied fuze positions.
                var component = com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES;
                var originals = clean.getOrDefault(component, ItemContainerContents.EMPTY).stream().toList();
                for (int index = 0; index < com.cbcatfix.munitions.ClusterPayload.SUBMUNITION_COUNT; index++)
                    clusterFuzes.add(index < originals.size() ? originals.get(index).copy() : ItemStack.EMPTY);
                clean.remove(component);
            }
            if (!selected.isEmpty() && !ItemStack.isSameItemSameComponents(selected, clean)) return ItemStack.EMPTY;
            selected = clean;
        }
        if (!selected.isEmpty() && com.cbcatfix.munitions.ClusterPayload.isAssembly(selected))
            selected.set(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES,
                ItemContainerContents.fromItems(clusterFuzes));
        return selected;
    }
}
