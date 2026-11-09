package com.cbcatfix.client;

import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import java.lang.ref.WeakReference;
import rbasamoyai.createbigcannons.CBCClientCommon;
import rbasamoyai.createbigcannons.block_hit_effects.BlockHitEffectsHandler;
import rbasamoyai.createbigcannons.index.CBCSoundEvents;
import rbasamoyai.createbigcannons.network.ClientboundPlayBlockHitEffectPacket;

/** Limits only our native CBC impact callbacks; CBC retains all material/particle selection. */
public final class FlakImpactFeedback {
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static long tick;
    private static int visuals, sounds;
    private static boolean processing;
    private FlakImpactFeedback() {}

    public static boolean begin(ClientboundPlayBlockHitEffectPacket packet) {
        processing = packet.entityType() == CbcatFixMunitions.FLAK_FRAGMENT_BURST.get();
        if (!processing) return true;
        var level = Minecraft.getInstance().level;
        if (level == null) { processing = false; return false; }
        if (world.get() != level || tick != level.getGameTime()) {
            world = new WeakReference<>(level); tick = level.getGameTime(); visuals = 0; sounds = 0;
        }
        int limit = CBCClientCommon.getParticleStatus() == ParticleStatus.ALL ? 32 :
            CBCClientCommon.getParticleStatus() == ParticleStatus.DECREASED ? 16 : 8;
        if (visuals++ >= limit) { processing = false; return false; }
        if (rbasamoyai.createbigcannons.config.CBCConfigs.client().showProjectileImpacts.get()) {
            var material = BlockHitEffectsHandler.getBlockProperties(packet.blockState());
            boolean nativeSparks = material != null && (packet.deflect() ? material.deflectParticles() : material.impactParticles())
                .stream().anyMatch(particle -> particle instanceof rbasamoyai.createbigcannons.effects.particles.impacts.SparkBurstParticleData);
            var direction = new net.minecraft.world.phys.Vec3(packet.dx(), packet.dy(), packet.dz()).normalize().scale(.35);
            if (!nativeSparks) level.addParticle(
                new rbasamoyai.createbigcannons.effects.particles.impacts.SparkBurstParticleData(1f, .78f, .4f, false, 4),
                packet.x(), packet.y(), packet.z(), direction.x, direction.y, direction.z);
            // Small CBC smoke puffs, rather than the large native debris-smoke burst emitter.
            for (int i = 0; i < 2; i++) level.addParticle(
                new rbasamoyai.createbigcannons.effects.particles.smoke.FlakSmokeParticleData(10 + i * 3, .45f),
                packet.x(), packet.y(), packet.z(), direction.x * .15, .025 + i * .015, direction.z * .15);
        }
        // CBC's low-magnitude fallback gives debris but no impact report; add one bounded CBC report.
        if (rbasamoyai.createbigcannons.config.CBCConfigs.client().showProjectileImpacts.get()
                && BlockHitEffectsHandler.getBlockProperties(packet.blockState()) == null && allowSound())
            CBCSoundEvents.PROJECTILE_IMPACT.playAt(level, packet.x(), packet.y(), packet.z(), .35f, 1.4f, false);
        return true;
    }
    public static void end() { processing = false; }
    public static boolean allowSound() { return !processing || sounds++ < 4; }
}
