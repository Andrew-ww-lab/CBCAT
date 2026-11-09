package com.cbcatfix.munitions;

import com.cbcatfix.config.CbcatFixConfig;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.CreateBigCannons;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** Fuze-triggered forward airburst, shared by shells and their rocket carriers. */
public final class FlakEffect {
    private FlakEffect() {}

    public static void detonate(AbstractCannonProjectile source, Position pos, int payloadCount) {
        int count = CbcatFixConfig.value(CbcatFixConfig.FLAK_FRAGMENT_COUNT);
        release(source, pos, payloadCount, count, CbcatFixConfig.value(CbcatFixConfig.FLAK_ENTITY_POWER).floatValue(), CbcatFixConfig.value(CbcatFixConfig.LARGE_FLAK_MAX_DISTANCE), CbcatFixConfig.value(CbcatFixConfig.LARGE_FLAK_BLOCK_POWER).floatValue());
    }

    public static void detonateHeavyAutocannon(AbstractCannonProjectile source, Position pos, int payloadCount) {
        release(source, pos, payloadCount, CbcatFixConfig.value(CbcatFixConfig.HEAVY_FLAK_FRAGMENT_COUNT),
            CbcatFixConfig.value(CbcatFixConfig.HEAVY_FLAK_ENTITY_POWER).floatValue(), CbcatFixConfig.value(CbcatFixConfig.MEDIUM_FLAK_MAX_DISTANCE), CbcatFixConfig.value(CbcatFixConfig.MEDIUM_FLAK_BLOCK_POWER).floatValue());
    }

    public static void detonateSmall(AbstractCannonProjectile source, Position pos, int payloadCount) {
        release(source, pos, payloadCount, CbcatFixConfig.value(CbcatFixConfig.SMALL_FLAK_FRAGMENT_COUNT),
            CbcatFixConfig.value(CbcatFixConfig.SMALL_FLAK_ENTITY_POWER).floatValue(), CbcatFixConfig.value(CbcatFixConfig.SMALL_FLAK_MAX_DISTANCE), CbcatFixConfig.value(CbcatFixConfig.SMALL_FLAK_BLOCK_POWER).floatValue());
    }

    /** Uniform solid-angle sample; launch speed does not magnify fragment speed or cone. */
    public static Vec3 fragmentVelocity(Vec3 direction, double radialSample, double azimuthSample) {
        Vec3 forward = direction.lengthSqr() > 1e-8 ? direction.normalize() : new Vec3(0, 0, 1);
        Vec3 reference = Math.abs(forward.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 right = forward.cross(reference).normalize();
        Vec3 up = right.cross(forward).normalize();
        double cosine = 1 - radialSample * (1 - Math.cos(Math.toRadians(CbcatFixConfig.value(CbcatFixConfig.FLAK_CONE))));
        double sine = Math.sqrt(Math.max(0, 1 - cosine * cosine));
        double angle = azimuthSample * Math.PI * 2;
        return forward.scale(cosine).add(right.scale(sine * Math.cos(angle)))
            .add(up.scale(sine * Math.sin(angle))).scale(CbcatFixConfig.value(CbcatFixConfig.FLAK_FRAGMENT_SPEED));
    }

    private static void release(AbstractCannonProjectile source, Position pos, int payloadCount, int count, float power, double maximumDistance, float blockPower) {
        if (!(source.level() instanceof ServerLevel level)) return;
        Vec3 direction = source.getDeltaMovement();
        if (direction.lengthSqr() < 1e-8) direction = source.getOrientation();
        // The opening charge is local; the forward CBC fragments provide the main effect.
        var explosion = new AirburstExplosion(level, source, source.indirectArtilleryFire(false),
            pos.x(), pos.y(), pos.z(), blockPower * com.cbcatfix.rocket.RocketBalance.payloadScale(payloadCount), power * com.cbcatfix.rocket.RocketBalance.payloadScale(payloadCount),
            CBCConfigs.server().munitions.damageRestriction.get().explosiveInteraction());
        CreateBigCannons.handleCustomExplosion(level, explosion);
        if (!explosion.wasExecuted()) return; // Respect native explosion cancellation for the whole payload.
        var burst = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        if (burst != null) {
            burst.setPos(pos.x(), pos.y(), pos.z());
            burst.setMaximumTravelDistance(maximumDistance);
            int total = count * Math.clamp(payloadCount, 1, 2);
            double phase = level.getRandom().nextDouble();
            for (int i = 0; i < total; i++) {
                Vec3 velocity = fragmentVelocity(direction, (i + 0.5) / total,
                    (phase + i * 0.6180339887498949) % 1);
                burst.addSubProjectile(0, 0, 0, velocity.x, velocity.y, velocity.z);
            }
            level.addFreshEntity(burst);
        }
    }
}
