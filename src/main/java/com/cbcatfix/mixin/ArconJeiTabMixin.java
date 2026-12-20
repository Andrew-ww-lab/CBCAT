package com.cbcatfix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;

/** Arcon uses empty slots between sections. Only JEI's ingredient list needs to skip them. */
@Pseudo
@Mixin(targets = "mezz.jei.library.plugins.vanilla.ingredients.ItemStackListFactory", remap = false)
public abstract class ArconJeiTabMixin {
    @WrapOperation(method = "create", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayItems()Ljava/util/Collection;"))
    private static Collection<ItemStack> cbcatfix$skipArconSpacers(CreativeModeTab tab, Operation<Collection<ItemStack>> original) {
        var items = original.call(tab);
        if (!ResourceLocation.fromNamespaceAndPath("arcon", "arcon_tab").equals(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab)))
            return items;
        return items.stream().filter(stack -> !stack.isEmpty()).toList();
    }
}
