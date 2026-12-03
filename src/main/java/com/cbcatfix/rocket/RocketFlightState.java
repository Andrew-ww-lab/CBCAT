package com.cbcatfix.rocket;

import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** Per-projectile state; no global entity caches and no second authoritative orientation. */
public final class RocketFlightState {
    public boolean activeRadarEquipped;
    public ItemStack controlModule = ItemStack.EMPTY;
    public int propellantCount;
    private CompoundTag legacySeeker;

    public void saveEquipment(CompoundTag tag, HolderLookup.Provider registries) {
        saveClearance(tag);
        if (propellantCount > 0) tag.putInt("CbcatFixPropellantCount", propellantCount);
        if (!controlModule.isEmpty()) tag.put("CbcatFixControlModule", controlModule.save(registries));
        if (legacySeeker != null) tag.put("CbcatFixSeeker", legacySeeker.copy());
        tag.putBoolean("CbcatFixActiveRadarEquipped", activeRadarEquipped);
    }

    public void loadEquipment(CompoundTag tag, HolderLookup.Provider registries) {
        loadClearance(tag);
        propellantCount = Math.clamp(tag.getInt("CbcatFixPropellantCount"), 0, 7);
        controlModule = ItemStack.parseOptional(registries, tag.getCompound("CbcatFixControlModule"));
        activeRadarEquipped = controlModule.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
        legacySeeker = tag.contains("CbcatFixSeeker", net.minecraft.nbt.Tag.TAG_COMPOUND) ? tag.getCompound("CbcatFixSeeker").copy() : null;
    }

    public record SavedDurability(float maximum, float current) {}

    /** Before version 2 durability was relative to the old maximum. Version 3 persists the maximum itself. */
    public static SavedDurability readDurability(CompoundTag tag, float classDefault) {
        int version = tag.getInt("CbcatFixMechanicsVersion");
        float savedMaximum = tag.getFloat("CbcatFixMaximumDurability");
        float maximum = version >= 3 && Float.isFinite(savedMaximum) && savedMaximum > 0 ? savedMaximum : classDefault;
        if (!tag.contains("CbcatFixDurability")) return new SavedDurability(maximum, maximum);
        float saved = tag.getFloat("CbcatFixDurability");
        float current = version < 2
            ? maximum * Math.clamp(saved / Math.max(1.0f, savedMaximum), 0.0f, 1.0f)
            : Math.clamp(saved, 0.0f, maximum);
        return new SavedDurability(maximum, current);
    }

    public void readMotorMass(CompoundTag tag, int payloadCount) {
        double saved = tag.getDouble("CbcatFixMotorMassScale");
        motorMassScale = Double.isFinite(saved) && saved > 0
            ? Math.clamp(saved, 0.1, 2.0) : RocketBalance.legacyPayloadScale(payloadCount);
    }

    public void writeSpawnFields(RegistryFriendlyByteBuf buffer) {
        buffer.writeDouble(motorMassScale);
        buffer.writeFloat(launchMass);
        buffer.writeBoolean(activeRadarEquipped);
    }

    public void readSpawnFields(RegistryFriendlyByteBuf buffer) {
        motorMassScale = buffer.readDouble();
        launchMass = buffer.readFloat();
        activeRadarEquipped = buffer.readBoolean();
    }

    public double angularSpeed;
    public float launchMass;
    public double motorMassScale = 1.0;
    private double clearanceRemaining;
    private Vec3 clearanceAxis = Vec3.ZERO;
    private Vec3 clearanceCarrierVelocity = Vec3.ZERO;
    private Vec3 clearancePreviousPosition;

    public void beginClearance(Vec3 position, Vec3 axis, Vec3 carrierVelocity, double distance) {
        clearanceRemaining = Math.max(0, distance);
        clearanceAxis = axis.normalize();
        clearanceCarrierVelocity = carrierVelocity;
        clearancePreviousPosition = position;
    }

    public boolean hasClearedLauncher() { return clearanceRemaining <= 0; }

    public void saveClearance(CompoundTag tag) {
        tag.remove("CbcatFixClearance");
        if (hasClearedLauncher() || clearancePreviousPosition == null) return;
        var saved = new CompoundTag();
        saved.putDouble("Remaining", clearanceRemaining);
        saveVector(saved, "Axis", clearanceAxis);
        saveVector(saved, "Carrier", clearanceCarrierVelocity);
        saveVector(saved, "Position", clearancePreviousPosition);
        tag.put("CbcatFixClearance", saved);
    }

    public void loadClearance(CompoundTag tag) {
        var saved = tag.getCompound("CbcatFixClearance");
        clearanceRemaining = 0;
        double remaining = saved.getDouble("Remaining");
        if (Double.isFinite(remaining) && remaining > 0) {
            Vec3 axis = loadVector(saved, "Axis");
            if (axis.lengthSqr() > 0) beginClearance(loadVector(saved, "Position"), axis, loadVector(saved, "Carrier"), remaining);
        }
    }

    private static void saveVector(CompoundTag tag, String key, Vec3 vector) {
        tag.putDouble(key + "X", vector.x);
        tag.putDouble(key + "Y", vector.y);
        tag.putDouble(key + "Z", vector.z);
    }

    private static Vec3 loadVector(CompoundTag tag, String key) {
        double x = tag.getDouble(key + "X"), y = tag.getDouble(key + "Y"), z = tag.getDouble(key + "Z");
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) ? new Vec3(x, y, z) : Vec3.ZERO;
    }

    public float flightMass(AbstractCannonProjectile rocket) {
        // Never use the eroded CBC penetration budget for steering inertia.
        if (launchMass <= 0) launchMass = Math.max(0.25f, rocket.getProjectileMass());
        return launchMass;
    }
    private Vec3 previousForward;
    Vec3 previousRear;

    public void beginTick(AbstractCannonProjectile rocket) {
        if (!hasClearedLauncher() && clearancePreviousPosition != null) {
            // Project actual displacement onto the launch axis, relative to the carrier's launch velocity.
            // No permanent launcher reference or arbitrary timer; reverse travel cannot grant clearance.
            clearanceRemaining -= rocket.position().subtract(clearancePreviousPosition)
                .subtract(rocket.tickCount == 0 ? Vec3.ZERO : clearanceCarrierVelocity).dot(clearanceAxis);
            clearancePreviousPosition = rocket.position();
        }
        previousForward = RocketFlightEffects.forward(rocket);
        rocket.yRotO = rocket.getYRot();
        rocket.xRotO = rocket.getXRot();
    }

    public Vec3 interpolatedForward(AbstractCannonProjectile rocket, float partialTick) {
        Vec3 current = RocketFlightEffects.forward(rocket);
        if (previousForward == null) return current;
        var rotation = new Quaternionf().rotationTo(previousForward.toVector3f(), current.toVector3f());
        return new Vec3(new Quaternionf().slerp(rotation, Math.clamp(partialTick, 0, 1))
            .transform(previousForward.toVector3f())).normalize();
    }
}
