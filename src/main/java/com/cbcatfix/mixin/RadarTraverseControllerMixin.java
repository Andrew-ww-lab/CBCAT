package com.cbcatfix.mixin;

import com.cbcatfix.balance.BalanceDefaults;
import com.cbcatfix.rocket.LauncherModuleBlock;
import com.cbcatfix.rocket.RadarTraverseContext;
import com.cbcatfix.rocket.SmallLauncherStructure;
import com.happysg.radar.compat.cbc.CannonMountContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;

@Pseudo
@Mixin(targets = {"com.happysg.radar.block.controller.pitch.CannonMountPitch",
    "com.happysg.radar.block.controller.yaw.CannonMountYaw"}, remap = false)
public abstract class RadarTraverseControllerMixin {
    @WrapMethod(method = "rotateCBC")
    private void cbcatfix$traverseStep(CannonMountContext mount, Operation<Void> original) {
        var entity = mount == null ? null : mount.getContraption();
        double previous = RadarTraverseContext.MULTIPLIER.get();
        double multiplier = entity != null && entity.getContraption() instanceof AbstractMountedCannonContraption cannon
            && SmallLauncherStructure.module(cannon) == LauncherModuleBlock.Module.TRAVERSE
            ? BalanceDefaults.TRAVERSE_GEAR_SPEED : 1;
        try {
            RadarTraverseContext.MULTIPLIER.set(multiplier);
            original.call(mount);
        } finally {
            RadarTraverseContext.MULTIPLIER.set(previous);
        }
    }
}
