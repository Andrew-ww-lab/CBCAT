package com.cbcatfix.munitions;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesHandler;
import rbasamoyai.createbigcannons.index.CBCSoundEvents;
import rbasamoyai.createbigcannons.remix.CustomExplosion;
import rbasamoyai.createbigcannons.utils.CBCRegistryUtils;
import java.util.Optional;

/** CBC server explosion; client presentation is independent of its destruction power. */
public final class AirburstExplosion extends CustomExplosion.Impl {
    private boolean executed;

    public AirburstExplosion(ServerLevel level, Entity source, DamageSource damageSource,
            double x, double y, double z, float blockPower, float entityPower, Explosion.BlockInteraction interaction) {
        super(level, source, damageSource, new ArmorDamageCalculator(level), x, y, z,
            blockPower, entityPower, false, interaction);
    }

    @Override public void explode() {
        super.explode();
        executed = true;
    }

    public boolean wasExecuted() { return executed; }

    @Override public void sendExplosionToClient(ServerPlayer player) {
        if (player.distanceToSqr(x, y, z) >= 250000) return;
        // Vanilla's packet supports explicit particles/sound and authoritative block updates/knockback.
        // No second CBC FLAK packet: its fixed-size cloud would duplicate and dwarf this compact flash.
        player.connection.send(new ClientboundExplodePacket(x, y, z, 0.5f, getToBlow(),
            getHitPlayers().getOrDefault(player, Vec3.ZERO), interaction, ParticleTypes.FLASH, ParticleTypes.FLASH,
            CBCRegistryUtils.getSoundEventRegistry().wrapAsHolder(CBCSoundEvents.FLAK_ROUND_EXPLOSION.getMainEvent())));
    }

    private static final class ArmorDamageCalculator extends CustomExplosion.CustomDamageCalculator {
        private final ServerLevel level;
        private ArmorDamageCalculator(ServerLevel level) { this.level = level; }

        @Override public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter reader,
                BlockPos pos, BlockState state, FluidState fluid) {
            var vanilla = super.getBlockExplosionResistance(explosion, reader, pos, state, fluid);
            if (state.isAir()) return vanilla;
            // Retain vanilla/fluid resistance and honor CBC armor providers, including modded materials.
            var armor = BlockArmorPropertiesHandler.getProperties(state);
            float resistance = (float) Math.max(armor.hardness(level, state, pos, true),
                armor.toughness(level, state, pos, true));
            return Optional.of(Math.max(vanilla.orElse(0f), resistance));
        }
    }
}
