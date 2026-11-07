package com.cbcatfix.munitions;

import com.cbcatfix.config.CbcatFixConfig;
import com.dsvv.cbcat.registry.ExtraDataRegister;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** Shared cluster release, used by shells and rockets. */
public final class ClusterEffect {
    private ClusterEffect() {}
    public static void release(AbstractCannonProjectile source, String type, ItemStack[] fuzes) {
        release(source, type, fuzes, false);
    }
    public static void releaseRocket(AbstractCannonProjectile source, String type, ItemStack[] fuzes) {
        release(source, type, fuzes, true);
    }
    private static void release(AbstractCannonProjectile source, String type, ItemStack[] fuzes, boolean rocket) {
        if (source.level().isClientSide()) return;
        var entry = ExtraDataRegister.clusterParts(type);
        if (entry == null) return;
        Vec3 forward = source.getDeltaMovement().lengthSqr() > 1e-8
            ? source.getDeltaMovement().normalize() : source.getOrientation().normalize();
        if (forward.lengthSqr() < 1e-8) forward = new Vec3(0, -1, 0);
        Vec3 right = forward.cross(Math.abs(forward.y) > .99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(forward).normalize();
        double cone = Math.tan(Math.toRadians(CbcatFixConfig.value(CbcatFixConfig.CLUSTER_ROCKET_CONE)));
        for (int i = 0; i < fuzes.length; i++) {
            var created = entry.get().getAutocannonProjectile(entry.asStack(), source.level());
            if (!(created instanceof com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractFuzedHeavyAutocannonProjectile part)) continue;
            Vec3 direction = source.getOrientation().normalize().scale(2).add(i % 2 == 0 ? 1 : -1, 0, i % 4 > 1 ? 1 : -1);
            if (rocket) {
                // Even disk in the carrier's local cone, without random wide-angle tails.
                double radius = Math.sqrt((i + .5) / fuzes.length) * cone;
                double angle = i * Math.PI * (3 - Math.sqrt(5));
                direction = forward.add(right.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
            }
            part.setPos(source.position());
            part.setTracer(false);
            part.setFuze(fuzes[i].copy());
            part.setLifetime(CbcatFixConfig.value(rocket ? CbcatFixConfig.CLUSTER_ROCKET_LIFETIME : CbcatFixConfig.CLUSTER_SUBMUNITION_LIFETIME));
            part.setOwner(source.getOwner());
            double speed = rocket
                ? Math.min(CbcatFixConfig.value(CbcatFixConfig.CLUSTER_ROCKET_MAX_SPEED),
                    Math.max(.5, source.getDeltaMovement().length() * CbcatFixConfig.value(CbcatFixConfig.CLUSTER_ROCKET_SPEED_SCALE)))
                : source.getDeltaMovement().length() * CbcatFixConfig.value(CbcatFixConfig.CLUSTER_SUBMUNITION_SPEED_SCALE);
            part.shoot(direction.x, direction.y, direction.z, (float)speed,
                rocket ? 0 : CbcatFixConfig.value(CbcatFixConfig.CLUSTER_SUBMUNITION_INACCURACY).floatValue());
            source.level().addFreshEntity(part);
        }
    }
}
