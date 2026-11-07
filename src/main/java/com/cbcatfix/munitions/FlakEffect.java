package com.cbcatfix.munitions;

import com.cbcatfix.config.CbcatFixConfig;
import net.minecraft.core.Position;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.CreateBigCannons;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.index.CBCEntityTypes;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.ShellExplosion;

/** Fuze-triggered forward airburst, shared by shells and their rocket carriers. */
public final class FlakEffect {
    private FlakEffect() {}

    public static void detonate(AbstractCannonProjectile source, Position pos, int payloadCount) {
        int count = CbcatFixConfig.value(CbcatFixConfig.FLAK_FRAGMENT_COUNT);
        release(source, pos, payloadCount, count, CbcatFixConfig.value(CbcatFixConfig.FLAK_ENTITY_POWER).floatValue());
    }

    public static void detonateHeavyAutocannon(AbstractCannonProjectile source, Position pos, int payloadCount) {
        release(source, pos, payloadCount, CbcatFixConfig.value(CbcatFixConfig.HEAVY_FLAK_FRAGMENT_COUNT),
            CbcatFixConfig.value(CbcatFixConfig.HEAVY_FLAK_ENTITY_POWER).floatValue());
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

    private static void release(AbstractCannonProjectile source, Position pos, int payloadCount, int count, float power) {
        if (!(source.level() instanceof ServerLevel level)) return;
        // The opening charge is local; the forward CBC fragments provide the main effect.
        CreateBigCannons.handleCustomExplosion(level, new ShellExplosion(level, source,
            source.indirectArtilleryFire(false), pos.x(), pos.y(), pos.z(), 0, power * com.cbcatfix.rocket.RocketBalance.payloadScale(payloadCount),
            false, CBCConfigs.server().munitions.damageRestriction.get().explosiveInteraction()));
        var burst = CBCEntityTypes.SHRAPNEL_BURST.get().create(level);
        if (burst != null) {
            burst.setPos(pos.x(), pos.y(), pos.z());
            Vec3 direction = source.getDeltaMovement();
            if (direction.lengthSqr() < 1e-8) direction = source.getOrientation();
            var random = level.getRandom();
            for (int i = 0; i < count * Math.clamp(payloadCount, 1, 2); i++) {
                Vec3 velocity = fragmentVelocity(direction, random.nextDouble(), random.nextDouble());
                burst.addSubProjectile(0, 0, 0, velocity.x, velocity.y, velocity.z);
            }
            level.addFreshEntity(burst);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, pos.x(), pos.y(), pos.z(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SMOKE, pos.x(), pos.y(), pos.z(), 12, 0.2, 0.2, 0.2, 0.02);
    }
}
