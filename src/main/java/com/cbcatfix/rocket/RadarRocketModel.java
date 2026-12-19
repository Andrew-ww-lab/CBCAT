package com.cbcatfix.rocket;

import com.cbcatfix.balance.BalanceDefaults;
import com.happysg.radar.api.weapon.ballistics.RadarProjectileDynamics;
import com.happysg.radar.api.weapon.ballistics.RadarProjectileModel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.config.DimensionMunitionPropertiesHandler;

/** Immutable launch snapshot. Radars can evaluate many directions concurrently without
 * accessing a live stack, entity, controller or server configuration on the worker thread. */
public record RadarRocketModel(double cruiseSpeed, double responseTicks, int fuelTicks,
                               double gravity, double drag, double dragDensity) implements RadarProjectileModel {
    // Radars' prediction horizon includes unpowered flight after motor burnout.
    static final int MAX_SIMULATION_TICKS = 2400;

    static RadarRocketModel from(ServerLevel level, ItemStack rocket) {
        var tier = RocketBalance.tierForRocketItem(rocket.getItem());
        var motor = RocketBalance.motor(rocket);
        var dimension = DimensionMunitionPropertiesHandler.getProperties(level);
        return new RadarRocketModel(RocketBalance.maxSpeed(tier), RocketBallistics.motorResponse(tier, motor.massScale()),
            motor.fuelTicks(), RocketBallistics.gravity() * dimension.gravityMultiplier(),
            RocketBallistics.drag(tier, motor.loadoutMass()), dimension.dragMultiplier());
    }

    @Override public double muzzleSpeed() { return BalanceDefaults.EJECTION_SPEED; }
    @Override public boolean usesCustomDynamics() { return true; }
    @Override public boolean cbcPhysics() { return true; }
    @Override public boolean quadraticDrag() { return false; }

    @Override
    public RadarProjectileDynamics createDynamics(Vec3 origin, Vec3 aimDirection, Vec3 inheritedVelocity) {
        // The simulator already includes the carrier velocity in the initial velocity.
        // Keep the bore direction fixed during prediction, even with sideways carrier motion.
        Vec3 forward = aimDirection.normalize();
        double resistance = Math.min(1.0, drag * dragDensity);
        return (tick, x, y, z, vx, vy, vz, level, output) -> {
            Vec3 velocity = new Vec3(vx, vy, vz);
            Vec3 force = tick < fuelTicks
                ? RocketBallistics.poweredForces(forward, velocity, cruiseSpeed, responseTicks)
                : velocity.scale(-resistance).add(0, gravity, 0);
            // Match AbstractCannonProjectile.tick, including the first and last motor ticks.
            output.set(x + vx + force.x * 0.5, y + vy + force.y * 0.5, z + vz + force.z * 0.5,
                vx + force.x, vy + force.y, vz + force.z);
        };
    }

    @Override
    public double estimateFlightTicks(double distance) {
        if (!Double.isFinite(distance) || distance <= 0) return 0;
        double speed = muzzleSpeed();
        double remaining = distance;
        double resistance = Math.min(1.0, drag * dragDensity);
        for (int tick = 0; tick < MAX_SIMULATION_TICKS; tick++) {
            double acceleration = tick < fuelTicks
                ? RocketBallistics.thrust(speed, cruiseSpeed, responseTicks) : -speed * resistance;
            double travel = speed + acceleration * 0.5;
            if (remaining <= travel) return tick + remaining / travel;
            remaining -= travel;
            speed += acceleration;
            if (tick >= fuelTicks && speed < 1.0e-6) break;
        }
        return MAX_SIMULATION_TICKS;
    }
}
