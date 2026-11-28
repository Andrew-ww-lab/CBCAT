package com.cbcatfix.mixin;

import com.dsvv.cbcat.registry.DataComponentRegistry;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedAutocannonContraption;

@Mixin(value = MountedAutocannonContraption.class, remap = false)
public class RegularAutocannonChargeMixin {
    @ModifyArg(method = "fireShot", index = 3, at = @At(value = "INVOKE",
        target = "Lrbasamoyai/createbigcannons/munitions/autocannon/AbstractAutocannonProjectile;shoot(DDDFF)V"))
    private float cbcatfix$applyCharge(float speed, @Local(name = "foundProjectile") ItemStack cartridge) {
        return cartridge.getOrDefault(DataComponentRegistry.HA_STRONG_ROUND, false) ? speed * 1.5F : speed;
    }
}
