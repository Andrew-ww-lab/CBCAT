package com.cbcatfix.rocket;

import com.cbcatfix.balance.BalanceDefaults;
import com.cbcatfix.config.CbcatFixConfig;
import com.cbcatfix.munitions.BigAPRocketProjectile;
import com.dsvv.cbcat.cannon.rocketpod.munitions.ap_rocket.AP_Rocket;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_ap_rocket.MediumAPRocket;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.config.components.BallisticPropertiesComponent;

public final class RocketBallistics {
    private RocketBallistics() {}

    public static boolean isApProjectile(AbstractCannonProjectile rocket) {
        return rocket instanceof AP_Rocket || rocket instanceof MediumAPRocket || rocket instanceof BigAPRocketProjectile;
    }

    static BalanceDefaults.Airframe airframe(RocketBalance.Tier tier) {
        return switch (tier) {
            case SMALL -> BalanceDefaults.SMALL_AIRFRAME;
            case MEDIUM -> BalanceDefaults.MEDIUM_AIRFRAME;
            case BIG -> BalanceDefaults.BIG_AIRFRAME;
        };
    }

    static double gravity() {
        return BalanceDefaults.ROCKET_GRAVITY * CbcatFixConfig.value(CbcatFixConfig.GRAVITY_MULTIPLIER);
    }

    static double drag(RocketBalance.Tier tier, double loadoutMass) {
        var frame = airframe(tier);
        // CBC asks for properties during construction, before the item has configured the entity.
        double mass = Double.isFinite(loadoutMass) && loadoutMass > 0 ? loadoutMass : frame.mass(1, 1);
        return BalanceDefaults.ROCKET_DRAG * frame.dragScale() / mass;
    }

    static double motorResponse(RocketBalance.Tier tier, double massScale) {
        return Math.max(1.0, RocketBalance.responseTicks(tier)
            / CbcatFixConfig.value(CbcatFixConfig.ACCELERATION_MULTIPLIER) * massScale);
    }

    static double thrust(double speed, double cruiseSpeed, double response) {
        double error = cruiseSpeed - speed;
        return error >= 0 ? Math.min(error / response, cruiseSpeed / response)
            : error * BalanceDefaults.CARRIER_OVERSPEED_DRAG;
    }

    static Vec3 poweredForces(Vec3 forward, Vec3 velocity, double cruiseSpeed, double response) {
        double speed = velocity.dot(forward);
        Vec3 crossflow = velocity.subtract(forward.scale(speed));
        return forward.scale(thrust(speed, cruiseSpeed, response)).subtract(crossflow.scale(1.0 / response));
    }

    public static BallisticPropertiesComponent properties(AbstractCannonProjectile rocket,
                                                          BallisticPropertiesComponent original) {
        var state = rocket instanceof RocketPayloadAccess payload ? payload.cbcatfix$flightState() : null;
        double drag = drag(RocketBalance.tierForProjectile(rocket), state == null ? 0 : state.loadoutMass);
        return new BallisticPropertiesComponent(gravity(), drag, false, original.durabilityMass(),
            original.penetration() * CbcatFixConfig.value(CbcatFixConfig.PENETRATION_MULTIPLIER).floatValue(),
            original.toughness(), original.deflection());
    }
}
