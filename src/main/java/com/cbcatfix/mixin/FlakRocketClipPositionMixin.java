package com.cbcatfix.mixin;

import com.cbcatfix.munitions.BigFlakRocketProjectile;
import com.cbcatfix.munitions.MediumFlakRocketProjectile;
import com.dsvv.cbcat.cannon.rocketpod.munitions.flak_rocket.Flak_Rocket;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Position;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import rbasamoyai.createbigcannons.munitions.ProjectileContext;

/** Preserve CBCAT fuze lifecycle, correcting only FLAK's discarded CBC detonation position. */
@Mixin(targets = {
    "com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractFuzedRocket",
    "com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumFuzedRocket"
}, remap = false)
public abstract class FlakRocketClipPositionMixin {
    @ModifyArg(method = "onClip", at = @At(value = "INVOKE",
        target = "Lcom/dsvv/cbcat/cannon/rocketpod/munitions/AbstractFuzedRocket;detonate(Lnet/minecraft/core/Position;)V"), index = 0, require = 0)
    private Position cbcatfix$smallFlakPosition(Position original, @Local(argsOnly = true) ProjectileContext context) {
        return (Object)this instanceof Flak_Rocket ? context.getDetonationPositionForClip() : original;
    }

    @ModifyArg(method = "onClip", at = @At(value = "INVOKE",
        target = "Lcom/dsvv/cbcat/cannon/medium_rocketpod/munitions/AbstractMediumFuzedRocket;detonate(Lnet/minecraft/core/Position;)V"), index = 0, require = 0)
    private Position cbcatfix$mediumFlakPosition(Position original, @Local(argsOnly = true) ProjectileContext context) {
        return (Object)this instanceof MediumFlakRocketProjectile || (Object)this instanceof BigFlakRocketProjectile
            ? context.getDetonationPositionForClip() : original;
    }
}
