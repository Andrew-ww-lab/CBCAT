package com.cbcatfix.rocket;

import com.cbcatfix.config.CbcatFixConfig;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** Game motor forces and visual orientation for the CBC projectile movement cycle. */
public final class RocketSteering {
    private RocketSteering() {}

    /** CBC integrates this acceleration into the existing velocity, in blocks/tick. */
    public static Vec3 poweredForces(AbstractCannonProjectile rocket, Vec3 velocity, double cruiseSpeed) {
        Vec3 forward = RocketFlightEffects.forward(rocket);
        double forwardSpeed = velocity.dot(forward);
        Vec3 crossflow = velocity.subtract(forward.scale(forwardSpeed));
        double responseTicks = RocketBalance.responseTicks(RocketBalance.tierForProjectile(rocket))
            / CbcatFixConfig.value(CbcatFixConfig.ACCELERATION_MULTIPLIER);
        if (rocket instanceof RocketPayloadAccess payload) {
            responseTicks *= payload.cbcatfix$flightState().motorMassScale;
        }
        responseTicks = Math.max(1.0, responseTicks);
        // Strong short acceleration, but gentle deceleration for a faster carrier.
        double error = cruiseSpeed - forwardSpeed;
        double acceleration = error >= 0
            ? Math.min(error / responseTicks, cruiseSpeed / responseTicks)
            : error * com.cbcatfix.balance.BalanceDefaults.CARRIER_OVERSPEED_DRAG;
        return forward.scale(acceleration).subtract(crossflow.scale(1.0 / responseTicks));
    }

    public static void tick(AbstractCannonProjectile rocket) {
        if (rocket.level().isClientSide() || rocket.isInGround()
            || !(rocket instanceof RocketPayloadAccess payload)
            || payload.cbcatfix$getPoweredFlightTicks() <= 0
            || !RocketControlModule.integrationAvailable()) return;
        RocketFlightState state = payload.cbcatfix$flightState();
        if (!state.hasClearedLauncher()
            || !state.controlModule.is(com.cbcatfix.munitions.CbcatFixMunitions.ROCKET_CONTROL_MODULE.get())) return;
        Vec3 desired;
        Integer channel = state.controlModule.get(RocketComponents.RADIO_CHANNEL.get());
        if (channel != null) {
            var command = ModuleRadio.command(ModuleRadio.receive(rocket.level(), rocket.blockPosition(), channel));
            desired = command == null ? null : command.direction(rocket.getXRot(), rocket.getYRot());
        } else if (state.controlModule.has(RocketComponents.COMPUTER_BINDING.get())) {
            desired = computerDirection(rocket, state.controlModule.get(RocketComponents.COMPUTER_BINDING.get()));
        } else {
            var aim = net.neoforged.fml.ModList.get().isLoaded("create_radar")
                ? com.cbcatfix.compat.RadarModuleTarget.aimPoint(rocket, state.controlModule) : null;
            desired = aim == null ? null : aim.subtract(rocket.position()).normalize();
        }
        if (desired == null || desired.lengthSqr() < 1.0e-8) {
            state.angularSpeed = 0;
            return;
        }
        Vec3 current = RocketFlightEffects.forward(rocket);
        double angle = Math.acos(Math.clamp(current.dot(desired), -1.0, 1.0));
        double speed = rocket.getDeltaMovement().length();
        double inertia = Math.sqrt(state.flightMass(rocket) * Math.max(0.25, speed));
        double rateLimit = Math.toRadians(turnRate(RocketBalance.tierForProjectile(rocket))) / inertia;
        double requestedRate = Math.min(angle, rateLimit);
        double acceleration = rateLimit * com.cbcatfix.balance.BalanceDefaults.ANGULAR_RESPONSE;
        state.angularSpeed += Math.clamp(requestedRate - state.angularSpeed, -acceleration, acceleration);
        double turn = Math.min(angle, state.angularSpeed);
        if (turn < 1.0e-8 || angle < 1.0e-8) return;
        var rotation = new Quaternionf().rotationTo(current.toVector3f(), desired.toVector3f());
        Vec3 steered = new Vec3(new Quaternionf().slerp(rotation, (float) (turn / angle))
            .transform(current.toVector3f())).normalize();
        double loss = Math.min(0.15,
            Math.toDegrees(turn) * 0.003);
        // Do not erase inherited crossflow when the seeker changes attitude.
        rocket.setDeltaMovement(rocket.getDeltaMovement().scale(1.0 - loss));
        RocketFlightEffects.setForward(rocket, steered);
    }

    private static Vec3 computerDirection(AbstractCannonProjectile rocket, net.minecraft.core.GlobalPos binding) {
        var level = rocket.level();
        if (!level.dimension().equals(binding.dimension()) || !level.hasChunkAt(binding.pos())) return null;
        var block = level.getBlockState(binding.pos());
        if (!RocketControlModule.COMPUTER.equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.getBlock()))) return null;
        int strongest = 0;
        net.minecraft.core.Direction selected = null;
        for (var face : net.minecraft.core.Direction.values()) {
            // Minecraft queries from the neighbour; the graph names the computer's outward face.
            int strength = block.getSignal(level, binding.pos(), face.getOpposite());
            if (strength > strongest) {
                strongest = strength;
                selected = face;
            } else if (strength == strongest) {
                selected = null;
            }
        }
        return selected == null ? null : Vec3.atLowerCornerOf(selected.getNormal());
    }

    // Class turn rates from the previous guidance implementation, in degrees per tick.
    private static double turnRate(RocketBalance.Tier tier) {
        return switch (tier) {
            case SMALL -> 36.0;
            case MEDIUM -> 18.0;
            case BIG -> 4.0;
        };
    }

    /** The same orientation follows velocity in ballistic flight, even on vertical trajectories. */
    public static void alignToVelocity(AbstractCannonProjectile rocket) {
        if (!rocket.isInGround() && !rocket.level().isClientSide()
            && (!(rocket instanceof RocketPayloadAccess payload) || payload.cbcatfix$getPoweredFlightTicks() <= 0)) {
            RocketFlightEffects.setForward(rocket, rocket.getDeltaMovement());
        }
    }
}
