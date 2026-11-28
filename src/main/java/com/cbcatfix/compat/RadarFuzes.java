package com.cbcatfix.compat;

import net.minecraft.world.item.ItemStack;

/** Identifies the optional fuze without resolving Radars classes. */
public final class RadarFuzes {
    private RadarFuzes() {}

    public static boolean isGuidedFuze(ItemStack stack) {
        return !stack.isEmpty()
            && "com.happysg.radar.item.GuidedFuzeItem".equals(stack.getItem().getClass().getName());
    }

}
