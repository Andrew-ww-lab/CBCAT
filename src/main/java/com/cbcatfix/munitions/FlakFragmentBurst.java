package com.cbcatfix.munitions;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.ParticleOptions;
import rbasamoyai.createbigcannons.munitions.autocannon.flak.FlakBurst;

/** CBC fragment collisions and armor rules, with an isolated FLAK balance profile. */
public final class FlakFragmentBurst extends FlakBurst implements net.neoforged.neoforge.entity.IEntityWithComplexSpawn {
    // Terrain balance shared by all FLAK sizes, including existing worlds.
    private static final double BLOCK_ENERGY_COST_SCALE = 4.0;
    private static final double BLOCK_DAMAGE_SCALE = 0.25;

    private static final int MAX_CONTACTS_PER_TICK = 128;
    private final java.util.Map<SubProjectile, Double> traveledDistances = new java.util.IdentityHashMap<>();

    private final LongOpenHashSet impactBlocks = new LongOpenHashSet();
    private FlakCaliber caliber = FlakCaliber.LARGE;
    private double maximumTravelDistance = caliber.range();

    public FlakCaliber getCaliber() { return caliber; }

    public void setCaliber(FlakCaliber caliber) {
        this.caliber = caliber;
        setMaximumTravelDistance(caliber.range());
    }

    private double distanceFactor(SubProjectile fragment) {
        double fraction = Math.clamp(traveledDistances.getOrDefault(fragment, 0.0) / maximumTravelDistance, 0, 1);
        return 1 - .75 * fraction * fraction;
    }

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
        buffer.writeEnum(caliber);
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
        caliber = buffer.readEnum(FlakCaliber.class);
        clientEffectAge = age;
        setMaximumTravelDistance(buffer.readDouble());
        initialFragmentCount = buffer.readVarInt();
        int count = buffer.readVarInt();
        if (count < 0 || count > FlakCaliber.MAX_FRAGMENTS) throw new IllegalArgumentException("Invalid FLAK fragment count: " + count);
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
            traveledDistances.getOrDefault(fragment, new Vec3(
                fragment.displacement()[0], fragment.displacement()[1], fragment.displacement()[2]).length())));
        tag.put("AirburstTravelDistances", distances);
        tag.putString("AirburstCaliber", caliber.name());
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
        // Bursts saved before 1.2.0.84 only carried a range, and small rockets used CBC's own burst.
        caliber = switch (tag.getString("AirburstCaliber")) {
            case "SMALL" -> FlakCaliber.SMALL;
            case "MEDIUM" -> FlakCaliber.MEDIUM;
            case "LARGE" -> FlakCaliber.LARGE;
            default -> maximumTravelDistance <= 10 ? FlakCaliber.MEDIUM : FlakCaliber.LARGE;
        };
        var distances = tag.getList("AirburstTravelDistances", net.minecraft.nbt.Tag.TAG_DOUBLE);
        for (int i = 0; i < Math.min(distances.size(), getSubProjectileCount()); i++)
            traveledDistances.put(getSubProjectiles().get(i), distances.getDouble(i));
    }

    @Override public void updateClientData(int updatedAge, java.util.List<SubProjectile> fragments) {
        traveledDistances.clear();
        super.updateClientData(updatedAge, fragments);
    }

    @Override protected void syncAllDataToServer() {
        // Spawn data already supplies the initial state, including for late trackers.
        if (tickCount > 1) super.syncAllDataToServer();
    }

    /** Clip the actual swept segment to the remaining path budget before asking CBC for hits. */
    @Override protected net.minecraft.world.phys.HitResult clipAndDamage(
            SubProjectile fragment) {
        double[] velocity = fragment.velocity(), displacement = fragment.displacement();

        double traveled = traveledDistances.getOrDefault(fragment,
            new Vec3(displacement[0], displacement[1], displacement[2]).length());
        double remainingTime = 1;
        // Safety bound on collision work, not a limit on penetrable layers over the fragment's life.
        for (int contact = 0; contact < MAX_CONTACTS_PER_TICK; contact++) {
            var start = position().add(displacement[0], displacement[1], displacement[2]);
            var fullVelocity = new Vec3(velocity[0], velocity[1], velocity[2]);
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
            Vec3 endpoint = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? end : hit.getLocation();
            double segment = start.distanceTo(endpoint);
            if (level().isClientSide() && segment > 1e-4) {
                // Sample across all bands, even as RPL removes finished fragments during this loop.
                int index = visualIndex++;
                boolean visible = (index + 1) * visualLimit / visualCount > index * visualLimit / visualCount;
                com.cbcatfix.client.FlakBurstEffects.segment(this, start, endpoint, visible);
            }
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
            double incidence = Math.max(0.05, -fullVelocity.normalize().dot(Vec3.atLowerCornerOf(blockHit.getDirection().getNormal())));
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
            SubProjectile fragment,
            Vec3 point) {
        processedImpact = fragment;
        traveledDistances.remove(fragment);
        return new net.minecraft.world.phys.BlockHitResult(point, net.minecraft.core.Direction.UP,
            net.minecraft.core.BlockPos.containing(point), false);
    }

    @Override protected void onSubProjectileHitEntity(net.minecraft.world.phys.EntityHitResult hit,
            SubProjectile fragment) {
        double falloff = distanceFactor(fragment);
        traveledDistances.remove(fragment);
        if (level().isClientSide()) return;
        var v = fragment.velocity();
        double energy = getProperties().ballistics().durabilityMass() * new Vec3(v[0], v[1], v[2]).length();
        double fraction = Math.clamp(energy / Math.max(1e-9, initialEnergy()), 0, 1);
        var properties = getProperties().damage();
        var target = hit.getEntity();
        if (properties.ignoresInvulnerability()) target.invulnerableTime = 0;
        // The bundled datapack has a base value of 10. Other packs scale all three calibers proportionally.
        double damage = caliber.damage() * (properties.entityDamage() / 10.0) * fraction * falloff;
        if (damage > 0) target.hurt(getDamageSource(), (float) damage);
        if (!properties.rendersInvulnerable()) target.invulnerableTime = 0;
    }

    private SubProjectile processedImpact;

    @Override protected void onSubProjectileHit(net.minecraft.world.phys.HitResult hit,
            SubProjectile fragment) {
        if (processedImpact == fragment) { processedImpact = null; return; }
        super.onSubProjectileHit(hit, fragment);
    }

    @Override protected void onSubProjectileHitBlock(net.minecraft.world.phys.BlockHitResult hit,
            SubProjectile fragment) {
        if (processedImpact == fragment) { processedImpact = null; return; }
        applyBlockImpact(hit, fragment);
        traveledDistances.remove(fragment);
    }

    /** CBC armor and partial block damage; uncapped momentum only on penetrable materials. */
    private void applyBlockImpact(net.minecraft.world.phys.BlockHitResult hit,
            SubProjectile fragment) {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel server)) return;
        var pos = hit.getBlockPos();
        var state = level().getBlockState(pos);
        var armor = rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesHandler.getProperties(state);
        var ballistics = getProperties().ballistics();
        double hardness = armor.hardness(level(), state, pos, true);
        double toughness = armor.toughness(level(), state, pos, true);
        var v = fragment.velocity();
        double momentum = ballistics.durabilityMass() * new Vec3(v[0], v[1], v[2]).length();
        double penalty = Math.max(hardness - ballistics.penetration(), 0);
        double damage = momentum * (penalty <= 0.01 ? 1 :
            ballistics.toughness() < 0.01 ? 0 : Math.max(0.25, 1 - penalty / ballistics.toughness()));
        // High CBC toughness absorbs most fragment momentum; modded armor uses the same provider.
        if (toughness >= stoppingToughness()) damage = Math.min(damage * com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_ARMOR_TRANSFER), toughness);
        else if (penalty > 0.01) damage = Math.min(damage, toughness);
        if (state.getDestroySpeed(level(), pos) != -1 && canDestroyBlock(state)
                && rbasamoyai.createbigcannons.munitions.ProjectileDamageHooks.canDamageTerrain(level(), pos)) {
            rbasamoyai.createbigcannons.CreateBigCannons.BLOCK_DAMAGE.damageBlock(pos.immutable(),
                (float) (damage * BLOCK_DAMAGE_SCALE * distanceFactor(fragment)), state, level(), rbasamoyai.createbigcannons.base.PartialBlockDamageManager::voidBlock);
        }
        // Apply all damage, but coalesce visual packets hitting the same block in one tick.
        if (impactBlocks.size() >= 32 || !impactBlocks.add(pos.asLong())) return;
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

    private boolean spawnTickPassed;

    private int clientEffectAge;
    private int visualIndex, visualLimit, visualCount;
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
        impactBlocks.clear();
        if (level().isClientSide()) {
            visualIndex = 0;
            visualCount = Math.max(1, getSubProjectileCount());
            visualLimit = com.cbcatfix.client.FlakBurstEffects.tick(this, clientEffectAge++);
        }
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
