package com.cbcatfix.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Display attribution only: registry identity and saved stacks remain unchanged. */
@Mixin(value = CommonHooks.class, remap = false)
public abstract class AmmunitionCreatorModMixin {
    @Inject(method = "getDefaultCreatorModId", at = @At("HEAD"), cancellable = true)
    private static void cbcatfix$ammunitionSource(ItemStack stack, CallbackInfoReturnable<String> cir) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals("cbcatfix")) return;
        String path = id.getPath();
        if (path.contains("rocket") && !path.contains("rail") || path.endsWith("_shell") || path.equals("ha_flak_item"))
            cir.setReturnValue("cbc_at");
    }
}
