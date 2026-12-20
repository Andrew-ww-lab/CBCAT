package com.cbcatfix.client;

import com.cbcatfix.config.CbcatFixConfig;
import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.CBCClientCommon;
import rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesHandler;
import rbasamoyai.createbigcannons.block_hit_effects.BlockHitEffectsHandler;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.effects.particles.impacts.SparkBurstParticleData;
import rbasamoyai.createbigcannons.effects.particles.smoke.FlakSmokeParticleData;
import rbasamoyai.createbigcannons.network.ClientboundPlayBlockHitEffectPacket;

import java.lang.ref.WeakReference;

/** Supplement CBC's material effects and group nearby hits in one audio report. */
public final class FlakImpactFeedback {
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static final Vec3[] audible = new Vec3[4];
    private static long tick;
    private static int visuals, sounds;
    private static Vec3 impact;
    private FlakImpactFeedback() {}

    public static boolean begin(ClientboundPlayBlockHitEffectPacket packet) {
        impact = null;
        if (packet.entityType() != CbcatFixMunitions.FLAK_FRAGMENT_BURST.get()) return true;
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        if (world.get() != level || tick != level.getGameTime()) {
            if (world.get() != level) world = new WeakReference<>(level);
            tick = level.getGameTime();
            visuals = sounds = 0;
        }
        var status = CBCClientCommon.getParticleStatus();
        int limit = switch (status) {
            case ALL -> 32;
            case DECREASED -> 16;
            default -> 8;
        };
        if (visuals++ >= limit) return false;
        impact = new Vec3(packet.x(), packet.y(), packet.z());
        if (!CBCConfigs.client().showProjectileImpacts.get()) return true;
        var state = packet.blockState();
        var material = BlockHitEffectsHandler.getBlockProperties(state);
        var direction = new Vec3(packet.dx(), packet.dy(), packet.dz()).normalize();
        var pos = BlockPos.containing(impact.subtract(direction.scale(.001)));
        var sound = state.getSoundType(level, pos, null);
        boolean metal = sound == SoundType.METAL || sound == SoundType.ANVIL || sound == SoundType.COPPER;
        boolean armored = metal && BlockArmorPropertiesHandler.getProperties(state).toughness(level, state, pos, true)
            >= CbcatFixConfig.value(CbcatFixConfig.FLAK_STRONG_ARMOR);
        if (status != ParticleStatus.MINIMAL) {
            if (metal) {
                boolean nativeSparks = material != null && (packet.deflect() ? material.deflectParticles() : material.impactParticles())
                    .stream().anyMatch(SparkBurstParticleData.class::isInstance);
                if (!nativeSparks || armored) level.addParticle(
                    new SparkBurstParticleData(1f, .8f, armored ? .62f : .35f, false, armored ? 7 : 4),
                    impact.x, impact.y, impact.z, direction.x * .35, direction.y * .35, direction.z * .35);
            } else {
                // Block particles inherit the actual glass, wood, soil or modded material sprite.
                var chips = new BlockParticleOption(ParticleTypes.BLOCK, state);
                int count = status == ParticleStatus.ALL ? 4 : 2;
                for (int i = 0; i < count; i++) {
                    var velocity = direction.scale(.15).offsetRandom(level.random, .14f);
                    level.addParticle(chips, impact.x, impact.y, impact.z, velocity.x, velocity.y, velocity.z);
                }
                if (sound != SoundType.GLASS) level.addParticle(new FlakSmokeParticleData(10, .45f),
                    impact.x, impact.y, impact.z, direction.x * .05, .025, direction.z * .05);
            }
        }
        if ((armored || material == null) && allowSound()) {
            level.playLocalSound(impact.x, impact.y, impact.z, armored ? SoundEvents.ANVIL_HIT : sound.getHitSound(),
                SoundSource.BLOCKS, armored ? .22f : .35f, armored ? 1.7f : 1.25f, false);
        }
        return true;
    }

    public static void end() { impact = null; }

    public static boolean allowSound() {
        if (impact == null) return true;
        if (sounds >= audible.length) return false;
        for (int i = 0; i < sounds; i++) if (audible[i].distanceToSqr(impact) < 9) return false;
        audible[sounds++] = impact;
        return true;
    }
}
