package com.cbcatfix.munitions;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.ParticleOptions;
import rbasamoyai.createbigcannons.munitions.autocannon.flak.FlakBurst;

/** CBC fragment collisions and armor rules, with an isolated FLAK balance profile. */
public final class FlakFragmentBurst extends FlakBurst implements net.neoforged.neoforge.entity.IEntityWithComplexSpawn {
    // Terrain balance shared by all FLAK sizes, including existing worlds.
    private static final double BLOCK_ENERGY_COST_SCALE = 4.0;
    private static final double BLOCK_DAMAGE_SCALE = 0.25;

    private static final int MAX_CONTACTS_PER_TICK = 128;
    private final java.util.Map<rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile, Double> traveledDistances = new java.util.IdentityHashMap<>();

    private double maximumTravelDistance = com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.LARGE_FLAK_MAX_DISTANCE);

    public double getMaximumTravelDistance() { return maximumTravelDistance; }
    public void setMaximumTravelDistance(double distance) {
        if (!Double.isFinite(distance) || distance < 1 || distance > 512)
            throw new IllegalArgumentException("Invalid FLAK range: " + distance);
        maximumTravelDistance = distance;
    }
    private double maximumDistance() { return maximumTravelDistance; }
    private double initialSpeed() { return com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_FRAGMENT_SPEED); }
    private double initialEnergy() { return getProperties().ballistics().durabilityMass() * initialSpeed(); }
    private double stoppingToughness() { return com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_STRONG_ARMOR); }
    private double minimumSpeed() { return initialSpeed() * com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_MIN_ENERGY); }

    public FlakFragmentBurst(EntityType<? extends FlakFragmentBurst> type, Level level) {
        super(type, level);
    }

    /** Include fragments in entity spawn: RPL's first periodic sync can precede tracking. */
    @Override public void writeSpawnData(net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(age);
        buffer.writeDouble(maximumTravelDistance);
        buffer.writeVarInt(getInitialFragmentCount());
        buffer.writeVarInt(getSubProjectileCount());
        for (var fragment : getSubProjectiles()) {
            for (double value : fragment.displacement()) buffer.writeDouble(value);
            for (double value : fragment.velocity()) buffer.writeDouble(value);
            buffer.writeDouble(traveledDistances.getOrDefault(fragment, 0.0));
        }
    }

    @Override public void readSpawnData(net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        age = buffer.readVarInt();
        setMaximumTravelDistance(buffer.readDouble());
        initialFragmentCount = buffer.readVarInt();
        int count = buffer.readVarInt();
        if (count < 0 || count > 1024) throw new IllegalArgumentException("Invalid FLAK fragment count: " + count);
        getSubProjectiles().clear();
        traveledDistances.clear();
        for (int i = 0; i < count; i++) {
            addSubProjectile(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
            traveledDistances.put(getSubProjectiles().getLast(), buffer.readDouble());
        }
    }

    @Override protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        var distances = new net.minecraft.nbt.ListTag();
        for (var fragment : getSubProjectiles()) distances.add(net.minecraft.nbt.DoubleTag.valueOf(
            traveledDistances.getOrDefault(fragment, new net.minecraft.world.phys.Vec3(
                fragment.displacement()[0], fragment.displacement()[1], fragment.displacement()[2]).length())));
        tag.put("AirburstTravelDistances", distances);
        tag.putInt("AirburstInitialCount", getInitialFragmentCount());
        tag.putDouble("AirburstMaximumDistance", maximumTravelDistance);
        tag.putBoolean("AirburstSpawnTickPassed", spawnTickPassed);
    }

    @Override protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        traveledDistances.clear();
        initialFragmentCount = tag.getInt("AirburstInitialCount");
        spawnTickPassed = tag.getBoolean("AirburstSpawnTickPassed");
        if (tag.contains("AirburstMaximumDistance", net.minecraft.nbt.Tag.TAG_DOUBLE))
            setMaximumTravelDistance(tag.getDouble("AirburstMaximumDistance"));
        var distances = tag.getList("AirburstTravelDistances", net.minecraft.nbt.Tag.TAG_DOUBLE);
        for (int i = 0; i < Math.min(distances.size(), getSubProjectileCount()); i++)
            traveledDistances.put(getSubProjectiles().get(i), distances.getDouble(i));
    }

    @Override public void updateClientData(int updatedAge, java.util.List<rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile> fragments) {
        traveledDistances.clear();
        super.updateClientData(updatedAge, fragments);
    }

    @Override protected void syncAllDataToServer() {
        // Spawn data already supplies the initial state, including for late trackers.
        if (tickCount > 1) super.syncAllDataToServer();
    }

    /** Clip the actual swept segment to the remaining path budget before asking CBC for hits. */
    @Override protected net.minecraft.world.phys.HitResult clipAndDamage(
            rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile fragment) {
        double[] velocity = fragment.velocity(), displacement = fragment.displacement();
        if (level().isClientSide()) visualSegmentStart = position().add(displacement[0], displacement[1], displacement[2]);
        double traveled = traveledDistances.getOrDefault(fragment,
            new net.minecraft.world.phys.Vec3(displacement[0], displacement[1], displacement[2]).length());
        double remainingTime = 1;
        // Safety bound on collision work, not a limit on penetrable layers over the fragment's life.
        for (int contact = 0; contact < MAX_CONTACTS_PER_TICK; contact++) {
            var start = position().add(displacement[0], displacement[1], displacement[2]);
            var fullVelocity = new net.minecraft.world.phys.Vec3(velocity[0], velocity[1], velocity[2]);
            double speed = fullVelocity.length();
            if (speed < minimumSpeed() || traveled >= maximumDistance() - 1e-7) return terminate(fragment, start);
            double time = Math.min(remainingTime, (maximumDistance() - traveled) / speed);
            var end = start.add(fullVelocity.scale(time));
            int steps = Math.max(1, (int) Math.ceil(speed * time));
            for (int step = 0; step <= steps; step++) {
                if (!level().hasChunkAt(net.minecraft.core.BlockPos.containing(start.lerp(end, (double) step / steps))))
                    return terminate(fragment, start);
            }
            for (int axis = 0; axis < 3; axis++) velocity[axis] *= time;
            net.minecraft.world.phys.HitResult hit;
            try { hit = super.clipAndDamage(fragment); }
            finally { velocity[0] = fullVelocity.x; velocity[1] = fullVelocity.y; velocity[2] = fullVelocity.z; }
            double segment = start.distanceTo(hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? end : hit.getLocation());
            traveled += segment;
            traveledDistances.put(fragment, traveled);
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                if (traveled >= maximumDistance() - 1e-7) return terminate(fragment, end);
                // RPL advances by full velocity after this method returns.
                var corrected = end.subtract(position()).subtract(fullVelocity);
                displacement[0] = corrected.x; displacement[1] = corrected.y; displacement[2] = corrected.z;
                return hit;
            }
            if (!(hit instanceof net.minecraft.world.phys.BlockHitResult blockHit) || level().isClientSide()) return hit;
            var pos = blockHit.getBlockPos();
            var state = level().getBlockState(pos);
            var armor = rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesHandler.getProperties(state);
            var ballistics = getProperties().ballistics();
            double toughness = armor.toughness(level(), state, pos, true);
            double hardnessPenalty = Math.max(0, armor.hardness(level(), state, pos, true) - ballistics.penetration());
            double incidence = Math.max(0.05, -fullVelocity.normalize().dot(net.minecraft.world.phys.Vec3.atLowerCornerOf(blockHit.getDirection().getNormal())));
            double energy = ballistics.durabilityMass() * speed;
            // CBC big-cannon durability loss expressed in momentum units, with the approved cover multiplier.
            double cost = BLOCK_ENERGY_COST_SCALE * (1 + hardnessPenalty) * toughness / incidence
                * com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_ENERGY_LOSS);
            applyBlockImpact(blockHit, fragment);
            if (!level().getBlockState(pos).isAir() || toughness >= stoppingToughness()
                    || !rbasamoyai.createbigcannons.munitions.ProjectileDamageHooks.canDamageTerrain(level(), pos))
                return terminate(fragment, hit.getLocation());
            fragmentStateChanged = true;
            var reduced = fullVelocity.scale(Math.max(0, (energy - cost) / energy));
            velocity[0] = reduced.x; velocity[1] = reduced.y; velocity[2] = reduced.z;
            if (reduced.length() < minimumSpeed()) return terminate(fragment, hit.getLocation());
            remainingTime = Math.max(0, remainingTime - segment / speed);
            double offset = Math.min(0.001, maximumDistance() - traveled);
            var next = hit.getLocation().add(reduced.normalize().scale(offset)).subtract(position());
            traveled += offset;
            traveledDistances.put(fragment, traveled);
            displacement[0] = next.x; displacement[1] = next.y; displacement[2] = next.z;
        }
        return terminate(fragment, position().add(displacement[0], displacement[1], displacement[2]));
    }

    /** RPL removes non-MISS fragments. Mark this synthetic stop to suppress damage and fake impacts. */
    private net.minecraft.world.phys.BlockHitResult terminate(
            rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile fragment,
            net.minecraft.world.phys.Vec3 point) {
        processedImpact = fragment;
        traveledDistances.remove(fragment);
        return new net.minecraft.world.phys.BlockHitResult(point, net.minecraft.core.Direction.UP,
            net.minecraft.core.BlockPos.containing(point), false);
    }

    @Override protected void onSubProjectileHitEntity(net.minecraft.world.phys.EntityHitResult hit,
            rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile fragment) {
        traveledDistances.remove(fragment);
        if (level().isClientSide()) return;
        var v = fragment.velocity();
        double energy = getProperties().ballistics().durabilityMass() * new net.minecraft.world.phys.Vec3(v[0], v[1], v[2]).length();
        double fraction = Math.clamp(energy / Math.max(1e-9, initialEnergy()), 0, 1);
        var properties = getProperties().damage();
        var target = hit.getEntity();
        if (properties.ignoresInvulnerability()) target.invulnerableTime = 0;
        target.hurt(getDamageSource(), (float) (properties.entityDamage() * fraction));
        if (!properties.rendersInvulnerable()) target.invulnerableTime = 0;
    }

    private rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile processedImpact;

    @Override protected void onSubProjectileHit(net.minecraft.world.phys.HitResult hit,
            rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile fragment) {
        if (level().isClientSide() && visualSegmentStart != null) {
            var end = hit.getLocation().subtract(position());
            var segment = hit.getLocation().subtract(visualSegmentStart);
            if (segment.lengthSqr() > 1e-8) completedVisualSegments.add(
                new rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile(
                    new double[]{end.x, end.y, end.z}, new double[]{segment.x, segment.y, segment.z}));
        }
        if (processedImpact == fragment) { processedImpact = null; return; }
        super.onSubProjectileHit(hit, fragment);
    }

    @Override protected void onSubProjectileHitBlock(net.minecraft.world.phys.BlockHitResult hit,
            rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile fragment) {
        if (processedImpact==fragment) { processedImpact=null; return; }
        traveledDistances.remove(fragment);
        applyBlockImpact(hit, fragment);
    }

    /** CBC armor and partial block damage; uncapped momentum only on penetrable materials. */
    private void applyBlockImpact(net.minecraft.world.phys.BlockHitResult hit,
            rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile fragment) {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel server)) return;
        var pos = hit.getBlockPos();
        var state = level().getBlockState(pos);
        var armor = rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesHandler.getProperties(state);
        var ballistics = getProperties().ballistics();
        double hardness = armor.hardness(level(), state, pos, true);
        double toughness = armor.toughness(level(), state, pos, true);
        var v = fragment.velocity();
        double momentum = ballistics.durabilityMass() * new net.minecraft.world.phys.Vec3(v[0], v[1], v[2]).length();
        double penalty = Math.max(hardness - ballistics.penetration(), 0);
        double damage = momentum * (penalty <= 0.01 ? 1 :
            ballistics.toughness() < 0.01 ? 0 : Math.max(0.25, 1 - penalty / ballistics.toughness()));
        // High CBC toughness absorbs most fragment momentum; modded armor uses the same provider.
        if (toughness >= stoppingToughness()) damage = Math.min(damage * com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_ARMOR_TRANSFER), toughness);
        else if (penalty > 0.01) damage = Math.min(damage, toughness);
        if (state.getDestroySpeed(level(), pos) != -1 && canDestroyBlock(state)
                && rbasamoyai.createbigcannons.munitions.ProjectileDamageHooks.canDamageTerrain(level(), pos)) {
            rbasamoyai.createbigcannons.CreateBigCannons.BLOCK_DAMAGE.damageBlock(pos.immutable(),
                (float) (damage * BLOCK_DAMAGE_SCALE), state, level(), rbasamoyai.createbigcannons.base.PartialBlockDamageManager::voidBlock);
        }
        // One native CBC impact event for this real collision, using the pre-destruction material.
        var point = hit.getLocation();
        var packet = new rbasamoyai.createbigcannons.network.ClientboundPlayBlockHitEffectPacket(
            state, getType(), false, false, point.x, point.y, point.z,
            (float)-v[0], (float)-v[1], (float)-v[2]);
        rbasamoyai.createbigcannons.multiloader.NetworkPlatform.sendToClientTracking(packet, this);
        if (!state.isAir() && level().getBlockState(pos).isAir()) {
            // Destruction debris is separate from the native impact burst and has no extra sound.
            server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                net.minecraft.core.particles.ParticleTypes.BLOCK, state), point.x, point.y, point.z,
                12, .2, .2, .2, .15);
        }
    }

    @Override protected int getLifetime() {
        // Only server removal ends the client burst; otherwise a late RPL correction can
        // arrive after local expiry and target an entity that has already disappeared.
        return level().isClientSide() ? Integer.MAX_VALUE : super.getLifetime();
    }

    private final java.util.List<rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile> completedVisualSegments = new java.util.ArrayList<>();
    private net.minecraft.world.phys.Vec3 visualSegmentStart;
    private boolean spawnTickPassed;

    public java.util.List<rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile> getCompletedVisualSegments() {
        return completedVisualSegments;
    }

    private int clientEffectAge;
    private boolean fragmentStateChanged;
    private int initialFragmentCount;

    public int getInitialFragmentCount() { return initialFragmentCount > 0 ? initialFragmentCount : getSubProjectileCount(); }

    @Override public void tick() {
        if (!level().hasChunkAt(blockPosition())) {
            getSubProjectiles().clear(); traveledDistances.clear(); discard(); return;
        }
        if (initialFragmentCount == 0) initialFragmentCount = getSubProjectileCount();
        // Let entity tracking send the initial fragments before a sub-tick range can consume them.
        if (!level().isClientSide() && !spawnTickPassed) { spawnTickPassed = true; return; }
        completedVisualSegments.clear();
        if (level().isClientSide()) com.cbcatfix.client.FlakBurstEffects.tick(this, clientEffectAge++);
        int previousCount = getSubProjectileCount();
        fragmentStateChanged = false;
        super.tick();
        // Send one correction per changed burst, not one packet per impact. Spawn data
        // handles the first tick; do not send to an already removed entity.
        if (!level().isClientSide() && !isRemoved() && tickCount > 1
                && (fragmentStateChanged || previousCount != getSubProjectileCount())) super.syncAllDataToServer();
    }

    @Override public ParticleOptions getTrailParticle() { return null; }
    @Override public double getSubProjectileWidth() { return 0.35; }
    @Override public double getSubProjectileHeight() { return 0.35; }
}
