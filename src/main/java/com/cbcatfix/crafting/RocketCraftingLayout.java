package com.cbcatfix.crafting;

import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** The two required loadout ingredients mark opposite corners of the compartment. */
public record RocketCraftingLayout(int width, int left, int right, int top, int bottom) {
    public static RocketCraftingLayout of(ShapedRecipe recipe, ItemStack charge) {
        var fuel = CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get().getDefaultInstance();
        var ingredients = recipe.getIngredients();
        int fuelSlot = -1;
        int chargeSlot = -1;
        for (int slot = 0; slot < ingredients.size(); slot++) {
            var ingredient = ingredients.get(slot);
            if (ingredient.test(fuel)) fuelSlot = slot;
            if (ingredient.test(charge)) chargeSlot = slot;
        }
        if (fuelSlot < 0 || chargeSlot < 0) return null;
        int width = recipe.getWidth();
        return new RocketCraftingLayout(width, Math.min(fuelSlot % width, chargeSlot % width),
            Math.max(fuelSlot % width, chargeSlot % width), Math.min(fuelSlot / width, chargeSlot / width),
            Math.max(fuelSlot / width, chargeSlot / width));
    }

    public boolean contains(int slot) {
        int column = slot % width;
        int row = slot / width;
        return column >= left && column <= right && row >= top && row <= bottom;
    }
}
