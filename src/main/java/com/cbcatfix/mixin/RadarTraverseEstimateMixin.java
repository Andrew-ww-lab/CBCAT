package com.cbcatfix.mixin;

import com.cbcatfix.balance.BalanceDefaults;
import com.cbcatfix.rocket.LauncherModuleBlock;
import com.cbcatfix.rocket.RadarTraverseContext;
import com.cbcatfix.rocket.SmallLauncherStructure;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;

@Mixin(targets = "com.happysg.radar.block.behavior.networks.WeaponFiringControl", remap = false)
public class RadarTraverseEstimateMixin {
    @WrapMethod(method = "estimateSlewTicks")
    private int cbcatfix$estimateTraverse(AbstractMountedCannonContraption cannon, double pitch, double yaw,
                                         Operation<Integer> original) {
        double previous = RadarTraverseContext.MULTIPLIER.get();
        try {
            RadarTraverseContext.MULTIPLIER.set(cannon != null && SmallLauncherStructure.module(cannon) == LauncherModuleBlock.Module.TRAVERSE
                ? BalanceDefaults.TRAVERSE_GEAR_SPEED : 1.0);
            return original.call(cannon, pitch, yaw);
        } finally {
            RadarTraverseContext.MULTIPLIER.set(previous);
        }
    }
}
