package com.cbcatfix.audit;

import com.happysg.radar.api.weapon.WeaponShotContext;
import com.happysg.radar.api.weapon.WeaponShotProfile;
import com.happysg.radar.compat.cbc.CannonMountContext;
import com.happysg.radar.compat.cbc.CbcRadarWeaponAdapter;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Optional runtime regression: actual transformed Kaboom adapter, no saved blocks or entities. */
final class KaboomRadarBridgeChecks {
    static int run(ServerLevel level, CannonMountBlockEntity mount,
                   PitchOrientedContraptionEntity original, Field mountedField) throws Exception {
        var pod = (AbstractMountedCannonContraption) Class.forName(
            "com.happysg.kaboom.block.rocketpod.RocketPodContraption").getConstructor().newInstance();
        pod.bounds = original.getContraption().bounds;
        var entity = PitchOrientedContraptionEntity.create(level, pod, Direction.NORTH, mount);
        mountedField.set(mount, entity);
        try {
            var adapter = new CbcRadarWeaponAdapter(level, CannonMountContext.of(mount));
            var context = new WeaponShotContext(level, adapter.createContext(level));
            var target = Class.forName("com.happysg.kaboom.compat.radars.RocketPodWeaponShotAdapter");
            var resolve = target.getDeclaredMethod("resolve", WeaponShotContext.class);
            resolve.setAccessible(true);
            var profile = (WeaponShotProfile) resolve.invoke(null, context);
            require(profile != null && !profile.canTriggerFire()
                && profile.fingerprint().equals("create_kaboom:rocket_pod_empty"), "empty Kaboom pod profile");
            require(bridge(target, "$weapon").invoke(null, context) == pod, "actual Kaboom contraption identity");
            require(bridge(target, "$entity").invoke(null, context) == entity, "actual mounted entity identity");
            require(bridge(target, "$mount").invoke(null, context) == adapter.legacyCbcContext(), "actual CBC mount identity");
            var nonCbc = new WeaponShotContext(level, context.mountPos(), context.mount(), null);
            require(resolve.invoke(null, nonCbc) == null, "non-CBC adapter ignored");
            mountedField.set(mount, null);
            require(resolve.invoke(null, context) == null, "detached Kaboom pod ignored");
            System.out.println("KABOOM RADARS FIX PASSED: 6 assertions; transformed adapter and empty pod");
            return 6;
        } finally {
            mountedField.set(mount, original);
        }
    }

    private static Method bridge(Class<?> target, String suffix) {
        for (var method : target.getDeclaredMethods()) {
            if (method.getName().contains("kaboomRadarsFix" + suffix)) {
                method.setAccessible(true);
                return method;
            }
        }
        throw new AssertionError("Missing transformed bridge: " + suffix);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
