package com.cbcatfix.mixin;

import com.cbcatfix.rocket.LauncherShotView;
import com.cbcatfix.rocket.RadarLauncherCompat;
import com.cbcatfix.rocket.RadarRocketModel;
import com.happysg.radar.block.behavior.networks.config.TargetingConfig;
import com.happysg.radar.targeting.ProjectileModel;
import com.happysg.radar.targeting.ProjectileModelBridge;
import com.happysg.radar.targeting.TargetingResult;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;

/** Radars 5.1 uses constant muzzle speed for the mount's turn-time estimate,
 * even when the trajectory solver has a custom flight model. Earlier builds lack this pass. */
@Mixin(targets = "com.happysg.radar.block.behavior.networks.WeaponFiringControl", remap = false)
public class RadarLauncherTimingMixin {
    @Shadow public TargetingConfig targetingConfig;

    private static final String FORWARD_WORLD =
        "Lcom/happysg/radar/compat/cbc/CBCMuzzleUtil;getForwardWorld(Lrbasamoyai/createbigcannons/cannon_control/contraption/PitchOrientedContraptionEntity;)Lnet/minecraft/world/phys/Vec3;";

    // Check the same rotation as RocketMountLaunchMixin. The native CBC helper samples
    // partial tick 0, which can approve a shot after the launcher has rotated past the target.
    @WrapOperation(method = "checkImmediateLaunchForFire", require = 0,
        at = @At(value = "INVOKE", target = FORWARD_WORLD))
    private Vec3 cbcatfix$launcherDirection(PitchOrientedContraptionEntity entity, Operation<Vec3> original) {
        if (entity != null && entity.getContraption() instanceof LauncherShotView) {
            return entity.applyRotation(Vec3.atLowerCornerOf(entity.getInitialOrientation().getNormal()), 1.0f).normalize();
        }
        return original.call(entity);
    }

    // Radars can accept a different trajectory that passes close to the same target.
    // Check the physical direction after any Sable transform, before the native path checks.
    @WrapOperation(method = "checkImmediateLaunchForFire", require = 0,
        slice = @Slice(from = @At(value = "INVOKE", target = FORWARD_WORLD)),
        at = @At(value = "INVOKE", ordinal = 0, target =
            "Lcom/happysg/radar/block/behavior/networks/WeaponFiringControl;finite(Lnet/minecraft/world/phys/Vec3;)Z"))
    private boolean cbcatfix$artilleryElevation(Vec3 direction, Operation<Boolean> original,
            @Local(argsOnly = true) AbstractMountedCannonContraption cannon,
            @Local(argsOnly = true) TargetingResult solution) {
        if (!original.call(direction)) return false;
        if (!(cannon instanceof LauncherShotView) || !targetingConfig.preferHighArc()) return true;
        return solution.hasShot() && RadarLauncherCompat.artilleryPitchAligned(direction, solution.desiredPitchDeg());
    }

    @ModifyArg(method = "chooseReachableLaunchDelayTicks", require = 0, at = @At(value = "INVOKE",
        target = "Ljava/lang/Math;ceil(D)D", ordinal = 0))
    private double cbcatfix$rocketFlightTime(double constantSpeedTicks, @Local(argsOnly = true) ProjectileModel model) {
        if (model.usesCustomDynamics() && ProjectileModelBridge.toApi(model) instanceof RadarRocketModel rocket) {
            double distance = constantSpeedTicks * rocket.muzzleSpeed();
            return rocket.estimateFlightTicks(distance);
        }
        return constantSpeedTicks;
    }
}
