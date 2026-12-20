package com.cbcatfix.munitions;

import com.cbcatfix.config.CbcatFixConfig;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketPayloadAccess;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.CreateBigCannons;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** The fuze decides when and where each shell or rocket opens. */
public final class FlakEffect {
    private FlakEffect() {}

    public static void detonateSmall(AbstractCannonProjectile source, Position pos, int payloadCount) {
        release(source, pos, payloadCount, FlakCaliber.SMALL);
    }

    public static void detonateHeavyAutocannon(AbstractCannonProjectile source, Position pos, int payloadCount) {
        release(source, pos, payloadCount, FlakCaliber.MEDIUM);
    }

    public static void detonate(AbstractCannonProjectile source, Position pos, int payloadCount) {
        release(source, pos, payloadCount, FlakCaliber.LARGE);
    }

    /** One basis per burst, including vertical shots. Uniform solid angle within each band. */
    private record Pattern(Vec3 forward, Vec3 right, Vec3 up, double cone, double speed) {
        static Pattern of(Vec3 direction) {
            Vec3 forward = direction.lengthSqr() > 1e-8 ? direction.normalize() : new Vec3(0, 0, 1);
            Vec3 reference = Math.abs(forward.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            Vec3 right = forward.cross(reference).normalize();
            return new Pattern(forward, right, right.cross(forward),
                Math.cos(Math.toRadians(CbcatFixConfig.value(CbcatFixConfig.FLAK_CONE))),
                CbcatFixConfig.value(CbcatFixConfig.FLAK_FRAGMENT_SPEED));
        }

        Vec3 sample(double radial, double azimuth) {
            // 60% forward, 30% between the cone and the side plane, 10% behind.
            double cosine;
            if (radial < .6) cosine = 1 - radial / .6 * (1 - cone);
            else if (radial < .9) cosine = (.9 - radial) / .3 * cone;
            else cosine = (.9 - radial) / .1;
            double sine = Math.sqrt(Math.max(0, 1 - cosine * cosine));
            double angle = azimuth * Math.PI * 2;
            return forward.scale(cosine).add(right.scale(sine * Math.cos(angle)))
                .add(up.scale(sine * Math.sin(angle))).scale(speed);
        }
    }

    public static Vec3 fragmentVelocity(Vec3 direction, double radialSample, double azimuthSample) {
        return Pattern.of(direction).sample(radialSample, azimuthSample);
    }

    private static void release(AbstractCannonProjectile source, Position pos, int charges, FlakCaliber caliber) {
        if (!(source.level() instanceof ServerLevel level)) return;
        Vec3 direction = source.getDeltaMovement();
        if (direction.lengthSqr() < 1e-8) direction = source.getOrientation();
        float scale = source instanceof RocketPayloadAccess rocket ? RocketBalance.payloadScale(rocket) : 1.0f;
        var explosion = new AirburstExplosion(level, source, source.indirectArtilleryFire(false),
            pos.x(), pos.y(), pos.z(), caliber.blockPower() * scale, caliber.entityPower() * scale,
            CBCConfigs.server().munitions.damageRestriction.get().explosiveInteraction());
        CreateBigCannons.handleCustomExplosion(level, explosion);
        if (!explosion.wasExecuted()) return;
        var burst = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        if (burst == null) return;
        burst.setPos(pos.x(), pos.y(), pos.z());
        burst.setCaliber(caliber);
        int total = caliber.fragments(charges);
        Pattern pattern = Pattern.of(direction);
        double phase = level.getRandom().nextDouble();
        for (int i = 0; i < total; i++) {
            Vec3 v = pattern.sample((i + .5) / total, (phase + i * .6180339887498949) % 1);
            burst.addSubProjectile(0, 0, 0, v.x, v.y, v.z);
        }
        level.addFreshEntity(burst);
    }
}
