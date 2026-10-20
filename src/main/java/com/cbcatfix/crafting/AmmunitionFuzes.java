package com.cbcatfix.crafting;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

/** Reads the native fuze containers, including ammunition nested inside a cartridge. */
public final class AmmunitionFuzes {
    private AmmunitionFuzes() {}

    public static boolean hasFuze(ItemStack stack) {
        return stack.getOrDefault(CBCDataComponents.FUZE, ItemContainerContents.EMPTY)
            .nonEmptyItems().iterator().hasNext();
    }

}
