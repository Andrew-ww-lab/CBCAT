package com.cbcatfix.rocket;

import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** Per-projectile state; no global entity caches and no second authoritative orientation. */
public final class RocketFlightState {
    public boolean activeRadarEquipped;
    public ItemStack controlModule = ItemStack.EMPTY;
    public int propellantCount;
    private CompoundTag legacySeeker;
    ModuleProgram program;
    ModuleGraph graph;
    int programAge;
    double programMemory;

    public void saveEquipment(CompoundTag tag, HolderLookup.Provider registries) {
        saveClearance(tag);
        if (programAge > 0) {
            tag.putInt("CbcatFixProgramAge", programAge);
            tag.putDouble("CbcatFixProgramMemory", programMemory);
        }
        if (propellantCount > 0) tag.putInt("CbcatFixPropellantCount", propellantCount);
        if (!controlModule.isEmpty()) tag.put("CbcatFixControlModule", controlModule.save(registries));
        if (legacySeeker != null) tag.put("CbcatFixSeeker", legacySeeker.copy());
        tag.putBoolean("CbcatFixActiveRadarEquipped", activeRadarEquipped);
    }

    public void loadEquipment(CompoundTag tag, HolderLookup.Provider registries) {
        loadClearance(tag);
        program = null;
        graph = null;
        programAge = Math.max(0, tag.getInt("CbcatFixProgramAge"));
        programMemory = tag.getDouble("CbcatFixProgramMemory");
        if (!Double.isFinite(programMemory)) programMemory = 0;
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

    public void readMotorMass(CompoundTag tag, RocketBalance.Tier tier, int payloadCount) {
        // Both counts are already saved, including after burnout.
        loadoutMass = RocketLoadout.launchMass(tier, payloadCount, propellantCount);
        double saved = tag.getDouble("CbcatFixMotorMassScale");
        motorMassScale = Double.isFinite(saved) && saved > 0
            ? Math.clamp(saved, 0.1, 2.0) : RocketBalance.legacyPayloadScale(payloadCount);
    }

    public void writeSpawnFields(RegistryFriendlyByteBuf buffer) {
        buffer.writeDouble(motorMassScale);
        buffer.writeFloat(launchMass);
        buffer.writeBoolean(activeRadarEquipped);
        buffer.writeVarInt(rack == null ? 0 : rack.length());
        if (rack != null) {
            buffer.writeBlockPos(rack.origin());
            buffer.writeEnum(rack.facing());
            buffer.writeVec3(clearancePreviousPosition);
            buffer.writeVec3(clearanceAxis);
            buffer.writeVec3(clearanceCarrierVelocity);
            buffer.writeDouble(clearanceRemaining);
        }
        buffer.writeFloat((float) loadoutMass);
    }

    public void readSpawnFields(RegistryFriendlyByteBuf buffer) {
        motorMassScale = buffer.readDouble();
        launchMass = buffer.readFloat();
        activeRadarEquipped = buffer.readBoolean();
        int length = buffer.readVarInt();
        if (length > 0) {
            var origin = buffer.readBlockPos();
            var facing = buffer.readEnum(Direction.class);
            beginClearance(buffer.readVec3(), buffer.readVec3(), buffer.readVec3(), buffer.readDouble());
            rack = new RackPath(origin, facing, length);
        }
        loadoutMass = buffer.readFloat();
    }

    // Payload and propellant weight at launch. CBC can spend its own mass during collisions.
    double loadoutMass;
    public double angularSpeed;
    public float launchMass;
    public double motorMassScale = 1.0;
    private double clearanceRemaining;
    private Vec3 clearanceAxis = Vec3.ZERO;
    private Vec3 clearanceCarrierVelocity = Vec3.ZERO;
    private Vec3 clearancePreviousPosition;
    private RackPath rack;
    private double releaseFraction;
    private BlockPos releasedFrom;

    // Section coordinates are local to the rack, even if Sable transforms its launch into world space.
    private record RackPath(BlockPos origin, Direction facing, int length) {}

    void beginRackTravel(RocketSableCompat.LaunchFrame frame, BlockPos origin, Direction facing, int length) {
        beginClearance(frame.center(), frame.forward(), frame.velocity(), length);
        rack = new RackPath(origin.immutable(), facing, length);
    }

    public boolean isOnRack() { return rack != null; }

    /** The renderer interpolates between tick positions, including on the tick that crosses the end. */
    public boolean isOnRack(float partialTick) {
        return rackOrigin(partialTick) != null;
    }

    @Nullable
    public BlockPos rackOrigin(float partialTick) {
        if (rack != null) return rack.origin();
        return partialTick < releaseFraction ? releasedFrom : null;
    }

    boolean passesRackSection(BlockPos pos, BlockState state) {
        if (rack == null || state.getValue(RocketRackBlock.FACING) != rack.facing()) return false;
        int offset = pos.distManhattan(rack.origin());
        return offset < rack.length() && (offset == 0) == (state.getValue(RocketRackBlock.PART) == 0)
            && rack.origin().relative(rack.facing(), offset).equals(pos);
    }

    public void beginClearance(Vec3 position, Vec3 axis, Vec3 carrierVelocity, double distance) {
        rack = null;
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
        if (rack != null) {
            saved.putLong("RackOrigin", rack.origin().asLong());
            saved.putInt("RackFacing", rack.facing().get3DDataValue());
            saved.putInt("RackLength", rack.length());
        }
        tag.put("CbcatFixClearance", saved);
    }

    public void loadClearance(CompoundTag tag) {
        var saved = tag.getCompound("CbcatFixClearance");
        rack = null;
        clearanceRemaining = 0;
        double remaining = saved.getDouble("Remaining");
        if (Double.isFinite(remaining) && remaining > 0) {
            Vec3 axis = loadVector(saved, "Axis");
            if (axis.lengthSqr() == 0) return;
            beginClearance(loadVector(saved, "Position"), axis, loadVector(saved, "Carrier"), remaining);
            if (saved.contains("RackOrigin") && saved.getInt("RackLength") > 0) {
                rack = new RackPath(BlockPos.of(saved.getLong("RackOrigin")),
                    Direction.from3DDataValue(saved.getInt("RackFacing")), saved.getInt("RackLength"));
            }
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
        releaseFraction = 0;
        releasedFrom = null;
        if (isOnRack() && previousRear == null && rocket.level().isClientSide()) {
            previousRear = RocketFlightEffects.rearPosition(rocket);
        }
        previousForward = RocketFlightEffects.forward(rocket);
        rocket.yRotO = rocket.getYRot();
        rocket.xRotO = rocket.getXRot();
    }

    public void endTick(AbstractCannonProjectile rocket) {
        if (hasClearedLauncher() || clearancePreviousPosition == null) return;
        // Account for the movement CBC actually applied, before rendering or saving this tick.
        double travel = rocket.position().subtract(clearancePreviousPosition)
            .subtract(clearanceCarrierVelocity).dot(clearanceAxis);
        if (rack != null && travel >= clearanceRemaining) {
            releaseFraction = clearanceRemaining / travel;
            releasedFrom = rack.origin();
            rack = null;
        }
        clearanceRemaining -= travel;
        clearancePreviousPosition = rocket.position();
    }

    public Vec3 interpolatedForward(AbstractCannonProjectile rocket, float partialTick) {
        Vec3 current = RocketFlightEffects.forward(rocket);
        if (previousForward == null) return current;
        var rotation = new Quaternionf().rotationTo(previousForward.toVector3f(), current.toVector3f());
        return new Vec3(new Quaternionf().slerp(rotation, Math.clamp(partialTick, 0, 1))
            .transform(previousForward.toVector3f())).normalize();
    }
}
