package com.cbcatfix.mixin;

import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketFlightEffects;
import com.cbcatfix.compat.RadarFuzes;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumFuzedRocket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.cbcatfix.rocket.RocketFlightState;
import com.cbcatfix.rocket.RocketSteering;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;
import rbasamoyai.createbigcannons.munitions.fuzes.FuzeItem;

@Mixin(value = AbstractMediumRocket.class, remap = false)
public abstract class AbstractMediumRocketFlightMixin extends rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile implements RocketPayloadAccess {
    protected AbstractMediumRocketFlightMixin(net.minecraft.world.entity.EntityType<? extends rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile> type, Level level) {
        super(type, level);
    }

    @Shadow private byte fuel;

    @Unique private final RocketFlightState cbcatfix$flightState = new RocketFlightState();

    @Override
    public RocketFlightState cbcatfix$flightState() { return this.cbcatfix$flightState; }

    @Unique private int cbcatfix$payloadCount = 1;
    @Unique private ItemStack cbcatfix$universalFuze = ItemStack.EMPTY;
    @Unique private double cbcatfix$maxPoweredSpeed = RocketBalance.maxSpeed(RocketBalance.Tier.MEDIUM);
    @Unique private float cbcatfix$legacyTurnRate;
    @Unique private int cbcatfix$poweredFlightTicks = -1;
    @Unique private float cbcatfix$maximumDurability = RocketBalance.maximumDurability(RocketBalance.Tier.MEDIUM);
    @Unique private float cbcatfix$durability = this.cbcatfix$maximumDurability;
    @Unique private boolean cbcatfix$armorPiercing;
    @Unique private boolean cbcatfix$guidanceBroken;

    @Override
    public void cbcatfix$configurePayload(int payloadCount, ItemStack fuze, boolean armorPiercing) {
        this.cbcatfix$payloadCount = Math.clamp(payloadCount, 1, 3);
        // Explosive rockets already own a mutable fuze in the native superclass.
        this.cbcatfix$universalFuze = (Object) this instanceof AbstractMediumFuzedRocket<?> ? ItemStack.EMPTY : fuze.copy();
        this.cbcatfix$armorPiercing = armorPiercing;
        this.cbcatfix$guidanceBroken = false;
    }

    @Override
    public int cbcatfix$getPayloadCount() {
        return this.cbcatfix$payloadCount;
    }

    @Override
    public void cbcatfix$configureFlight(double maxPoweredSpeed) {
        this.cbcatfix$maxPoweredSpeed = maxPoweredSpeed;
    }

    @Override
    public void cbcatfix$setPoweredFlightTicks(int poweredFlightTicks) {
        this.cbcatfix$poweredFlightTicks = Math.max(0, poweredFlightTicks);
    }

    @Override
    public double cbcatfix$getMaxPoweredSpeed() {
        return this.cbcatfix$maxPoweredSpeed;
    }

    @Override
    public int cbcatfix$getPoweredFlightTicks() {
        if (((com.cbcatfix.rocket.RocketEngineAccess) this).cbcatfix$isEngineDisabled()) return 0;
        return this.cbcatfix$poweredFlightTicks >= 0 ? this.cbcatfix$poweredFlightTicks : this.fuel;
    }

    @Override
    public void cbcatfix$configureDurability(float maximumDurability) {
        this.cbcatfix$maximumDurability = Math.max(1.0f, maximumDurability);
        this.cbcatfix$durability = this.cbcatfix$maximumDurability;
    }

    @Override
    public boolean cbcatfix$damageDurability(float damage) {
        this.cbcatfix$durability = Math.max(0.0f, this.cbcatfix$durability - Math.max(0.0f, damage));
        return this.cbcatfix$durability > 0.0f;
    }

    @Override public float cbcatfix$getDurability() { return this.cbcatfix$durability; }
    @Override public float cbcatfix$getMaximumDurability() { return this.cbcatfix$maximumDurability; }
    @Override public boolean cbcatfix$isArmorPiercing() {
        return this.cbcatfix$armorPiercing || com.cbcatfix.rocket.RocketBallistics.isApProjectile(
            (rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile) (Object) this);
    }

    @Inject(method = "getForces", at = @At("HEAD"), cancellable = true, remap = false)
    private void cbcatfix$flyStraightWhileFueled(Vec3 position, Vec3 velocity, CallbackInfoReturnable<Vec3> cir) {
        if (this.cbcatfix$getPoweredFlightTicks() <= 0) {
            cir.setReturnValue(super.getForces(position, velocity));
            return;
        }
        cir.setReturnValue(RocketSteering.poweredForces((AbstractMediumRocket<?>) (Object) this,
            velocity, this.cbcatfix$maxPoweredSpeed));
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE",
        target = "Lcom/dsvv/cbcat/cannon/medium_rocketpod/munitions/AbstractMediumRocket;expireProjectile()V"))
    private void cbcatfix$keepBallisticFlight(AbstractMediumRocket<?> rocket) {
        // Includes large rockets, which inherit this flight loop. Keep legitimate removal.
    }

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void cbcatfix$prepareExtendedFuel(CallbackInfo ci) {
        AbstractMediumRocket<?> rocket = (AbstractMediumRocket<?>) (Object) this;
        RocketFlightEffects.initializeOrientation(rocket);
        this.cbcatfix$flightState.beginTick(rocket);
        if (!this.cbcatfix$guidanceBroken) RocketSteering.tick(rocket);
        if (((com.cbcatfix.rocket.RocketEngineAccess) this).cbcatfix$isEngineDisabled()) {
            this.cbcatfix$poweredFlightTicks = 0;
            this.fuel = 0;
            this.cbcatfix$guidanceBroken = true;
        }
        if (this.cbcatfix$poweredFlightTicks >= 0) {
            this.fuel = (byte) (this.cbcatfix$poweredFlightTicks > 0 ? 2 : 0);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"), remap = false)
    private void cbcatfix$tickUniversalFuze(CallbackInfo ci) {
        RocketFlightEffects.spawnExhaust((AbstractMediumRocket<?>) (Object) this);
        if (this.cbcatfix$poweredFlightTicks > 0) {
            this.cbcatfix$poweredFlightTicks--;
        }
        AbstractMediumRocket<?> rocket = (AbstractMediumRocket<?>) (Object) this;
        if (!(rocket instanceof AbstractMediumFuzedRocket<?>)
            && !rocket.level().isClientSide()
            && this.cbcatfix$universalFuze.getItem() instanceof FuzeItem fuze
            && !RadarFuzes.isGuidedFuze(this.cbcatfix$universalFuze)
            && fuze.onProjectileTick(this.cbcatfix$universalFuze, rocket)) {
            com.cbcatfix.rocket.RocketDamage.disableEngine(rocket);
        }
    }

    @Redirect(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V",
            remap = true
        ),
        remap = false
    )
    private void cbcatfix$replaceOriginalRocketTrail(
        Level level,
        ParticleOptions particle,
        boolean force,
        double x,
        double y,
        double z,
        double velocityX,
        double velocityY,
        double velocityZ
    ) {
        // One rear emitter is added at TAIL from the shared rocket transform.
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"), remap = false)
    private void cbcatfix$saveBalancedPayload(CompoundTag tag, CallbackInfo ci) {
        tag.putInt("CbcatFixMechanicsVersion", 3);
        this.cbcatfix$flightState.saveEquipment(tag, this.registryAccess());
        tag.putFloat("CbcatFixMaximumDurability", this.cbcatfix$maximumDurability);
        tag.putDouble("CbcatFixMotorMassScale", this.cbcatfix$flightState.motorMassScale);
        tag.putInt("CbcatFixPayloadCount", this.cbcatfix$payloadCount);
        tag.putDouble("CbcatFixMaxPoweredSpeed", this.cbcatfix$maxPoweredSpeed);
        tag.putFloat("CbcatFixGuidanceTurnRate", this.cbcatfix$legacyTurnRate);
        tag.putInt("CbcatFixPoweredFlightTicks", this.cbcatfix$getPoweredFlightTicks());
        tag.putFloat("CbcatFixDurability", this.cbcatfix$durability);
        tag.putBoolean("CbcatFixArmorPiercing", this.cbcatfix$armorPiercing);
        tag.putBoolean("CbcatFixGuidanceBroken", this.cbcatfix$guidanceBroken);
        if (!this.cbcatfix$universalFuze.isEmpty()) {
            tag.put("CbcatFixUniversalFuze", this.cbcatfix$universalFuze.saveOptional(((AbstractMediumRocket<?>) (Object) this).level().registryAccess()));
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"), remap = false)
    private void cbcatfix$loadBalancedPayload(CompoundTag tag, CallbackInfo ci) {
        this.cbcatfix$flightState.loadEquipment(tag, this.registryAccess());
        this.fuel = tag.getByte("Fuel");
        this.cbcatfix$payloadCount = Math.clamp(tag.getInt("CbcatFixPayloadCount"), 1, 3);
        if (tag.contains("CbcatFixMaxPoweredSpeed")) {
            this.cbcatfix$maxPoweredSpeed = tag.getDouble("CbcatFixMaxPoweredSpeed");
        }
        if (tag.contains("CbcatFixGuidanceTurnRate")) {
            this.cbcatfix$legacyTurnRate = tag.getFloat("CbcatFixGuidanceTurnRate");
        }
        this.cbcatfix$poweredFlightTicks = tag.contains("CbcatFixPoweredFlightTicks")
            ? Math.max(0, tag.getInt("CbcatFixPoweredFlightTicks"))
            : Math.max(0, this.fuel);
        RocketBalance.Tier tier = (Object) this instanceof com.cbcatfix.munitions.BigAPRocketProjectile
            || (Object) this instanceof com.cbcatfix.munitions.BigHERocketProjectile
            || (Object) this instanceof com.cbcatfix.munitions.BigHEATRocketProjectile
            ? RocketBalance.Tier.BIG : RocketBalance.Tier.MEDIUM;
        var condition = RocketFlightState.readDurability(tag, RocketBalance.maximumDurability(tier));
        this.cbcatfix$maximumDurability = condition.maximum();
        this.cbcatfix$durability = condition.current();
        this.cbcatfix$flightState.readMotorMass(tag, this.cbcatfix$payloadCount);
        this.cbcatfix$armorPiercing = tag.getBoolean("CbcatFixArmorPiercing");
        this.cbcatfix$guidanceBroken = tag.getBoolean("CbcatFixGuidanceBroken");
        this.cbcatfix$universalFuze = ItemStack.EMPTY;
        if (!((Object) this instanceof AbstractMediumFuzedRocket<?>) && tag.contains("CbcatFixUniversalFuze", Tag.TAG_COMPOUND)) {
            this.cbcatfix$universalFuze = ItemStack.parseOptional(
                ((AbstractMediumRocket<?>) (Object) this).level().registryAccess(),
                tag.getCompound("CbcatFixUniversalFuze")
            );
        }
    }

    @Inject(method = "baseWriteSpawnData", at = @At("TAIL"), remap = false)
    private void cbcatfix$writeBalancedFlight(RegistryFriendlyByteBuf buffer, CallbackInfo ci) {
        buffer.writeVarInt(this.cbcatfix$getPoweredFlightTicks());
        buffer.writeDouble(this.cbcatfix$maxPoweredSpeed);
        buffer.writeFloat(this.cbcatfix$legacyTurnRate);
        buffer.writeFloat(this.cbcatfix$durability);
        buffer.writeFloat(this.cbcatfix$maximumDurability);
        buffer.writeBoolean(this.cbcatfix$armorPiercing);
        buffer.writeBoolean(this.cbcatfix$guidanceBroken);
        this.cbcatfix$flightState.writeSpawnFields(buffer);
    }

    @Inject(method = "baseReadSpawnData", at = @At("TAIL"), remap = false)
    private void cbcatfix$readBalancedFlight(RegistryFriendlyByteBuf buffer, CallbackInfo ci) {
        this.cbcatfix$poweredFlightTicks = buffer.readVarInt();
        this.cbcatfix$maxPoweredSpeed = buffer.readDouble();
        this.cbcatfix$legacyTurnRate = buffer.readFloat();
        this.cbcatfix$durability = buffer.readFloat();
        this.cbcatfix$maximumDurability = buffer.readFloat();
        this.cbcatfix$armorPiercing = buffer.readBoolean();
        this.cbcatfix$guidanceBroken = buffer.readBoolean();
        this.cbcatfix$flightState.readSpawnFields(buffer);
    }

    @Inject(method = "onTickRotate", at = @At("HEAD"), cancellable = true, remap = false)
    private void cbcatfix$alignFlightOrientation(CallbackInfo ci) {
        RocketSteering.alignToVelocity((AbstractMediumRocket<?>) (Object) this);
        ci.cancel();
    }
}
