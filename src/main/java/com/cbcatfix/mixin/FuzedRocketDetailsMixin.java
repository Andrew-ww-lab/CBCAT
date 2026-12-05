package com.cbcatfix.mixin;

import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractFuzedMediumRocketItem;
import com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractFuzedRocketItem;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = {AbstractFuzedRocketItem.class, AbstractFuzedMediumRocketItem.class}, remap = false)
public abstract class FuzedRocketDetailsMixin {
    // Keep the parent summary and let CBCAT append the actual fuze settings on the equipment page.
    @Inject(method = "appendHoverText", at = @At(value = "FIELD",
        target = "Lrbasamoyai/createbigcannons/index/CBCDataComponents;FUZE:Lnet/minecraft/core/component/DataComponentType;"), cancellable = true)
    private void cbcatfix$gateFuzeDetails(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                          TooltipFlag flag, CallbackInfo ci) {
        if (Screen.hasShiftDown() || !Screen.hasControlDown()) ci.cancel();
    }
}
