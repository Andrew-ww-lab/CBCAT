package com.cbcatfix.rocket;

import com.cbcatfix.CbcatFix;
import com.happysg.radar.api.weapon.WeaponFirePreparation;
import com.happysg.radar.api.weapon.WeaponShotAdapterRegistry;
import com.happysg.radar.api.weapon.WeaponShotContext;
import com.happysg.radar.api.weapon.WeaponShotProfile;
import com.happysg.radar.compat.cbc.CbcRadarWeaponAdapter;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import net.minecraft.world.phys.Vec3;

/** Optional Radars 5 API bridge. Loaded only after the mod-presence check. */
public final class RadarLauncherCompat {
    // Same physical elevation tolerance as the Radars 5.1 big cannon alignment check.
    private static final double ARTILLERY_PITCH_TOLERANCE_DEG = 0.15;

    private RadarLauncherCompat() {}

    public static boolean artilleryPitchAligned(Vec3 worldDirection, double requestedPitchDeg) {
        if (worldDirection.lengthSqr() < 1.0e-12) return false;
        double pitch = Math.toDegrees(Math.atan2(worldDirection.y, worldDirection.horizontalDistance()));
        return Math.abs(pitch - requestedPitchDeg) <= ARTILLERY_PITCH_TOLERANCE_DEG;
    }

    public static void register() {
        WeaponShotAdapterRegistry.register("cbcatfix:rocket_launchers", RadarLauncherCompat::resolve);
        CbcatFix.LOGGER.info("Radars 5 rocket launcher adapter registered (accelerating projectile model).");
    }

    private static WeaponShotProfile resolve(WeaponShotContext context) {
        if (!(context.weapon() instanceof CbcRadarWeaponAdapter adapter)) return null;
        var entity = adapter.legacyCbcContext().getContraption();
        if (entity == null || !(entity.getContraption() instanceof AbstractMountedCannonContraption weapon)
            || !(weapon instanceof LauncherShotView view)) return null;
        if (!(weapon instanceof LauncherReadiness readiness)) return null;
        var lane = view.cbcatfix$nextLoadedLane();
        if (lane == null || weapon.disassembled) {
            var fallback = RocketSableCompat.launchFrame(context.level(), entity.position(), Vec3.ZERO);
            String reason = weapon.disassembled || !entity.isAlive() ? "rocket_launcher_invalid"
                : readiness.cbcatfix$hasRockets() ? "rocket_launcher_arming" : "rocket_launcher_empty";
            return WeaponShotProfile.disabled(fallback.center(), fallback.inheritedVelocity(), "cbcatfix:" + reason, reason);
        }
        var breech = weapon.presentBlockEntities.get(lane);
        if (!(breech instanceof MountedRocketStorage storage)) return null;
        int slot = readiness.cbcatfix$armedSlot(lane, storage);
        if (slot < 0) return null;
        var mount = RocketMounts.transform(breech, slot);
        Vec3 local = Vec3.atLowerCornerOf(lane).add(mount.center());
        Vec3 center = entity.toGlobalVector(local, 1.0f);
        Vec3 forward = entity.toGlobalVector(local.add(mount.forward()), 1.0f).subtract(center).normalize();
        var frame = RocketSableCompat.launchFrame(context.level(), center, forward);
        var rocket = storage.cbcatfix$rocketInSlot(slot);
        var model = RadarRocketModel.from(context.level(), rocket);
        String fingerprint = "cbcatfix:" + Integer.toHexString(java.util.Objects.hash(
            lane, slot, rocket.getItem(), rocket.getComponents(), model));
        String reason = !entity.isAlive() ? "rocket_launcher_invalid"
            : LauncherTransfer.isLocked(breech) || LauncherTransfer.isLocked(context.level(), entity.blockPosition())
                ? "rocket_launcher_blocked"
            : RocketMounts.length(weapon, lane) < mount.length() || !(breech instanceof LauncherCooldown)
                ? "rocket_launcher_invalid"
            : ((LauncherCooldown) breech).cbcatfix$getCooldown() > 0 ? "rocket_launcher_cooldown"
            : "cbcatfix_rocket_ballistic";
        boolean ready = "cbcatfix_rocket_ballistic".equals(reason);
        return WeaponShotProfile.ballistic(model, frame.center(), frame.inheritedVelocity(),
            RadarRocketModel.MAX_SIMULATION_TICKS, fingerprint, ready, WeaponFirePreparation.READY, reason);
    }
}
