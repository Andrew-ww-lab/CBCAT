package com.cbcatfix.client;

import com.cbcatfix.munitions.FlakFragmentBurst;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.particles.ParticleTypes;
import rbasamoyai.createbigcannons.CBCClientCommon;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.effects.particles.smoke.FlakSmokeParticleData;
import rbasamoyai.createbigcannons.effects.particles.smoke.TrailSmokeParticleData;
import rbasamoyai.createbigcannons.index.CBCSoundEvents;

/** Client-local cosmetics derived from synchronized real fragments; no extra network stream. */
public final class FlakBurstEffects {
    private FlakBurstEffects() {}

    public static void tick(FlakFragmentBurst burst, int age) {
        var level = burst.level();
        var status = CBCClientCommon.getParticleStatus();
        int count = burst.getSubProjectileCount();
        float scale = (float) Math.clamp(Math.sqrt(burst.getInitialFragmentCount() / 64.0), .65, 2.25);
        if (age == 0) {
            // Native FlakExplosion supplies the sharp report. Two bounded layers add body and release.
            CBCSoundEvents.SHELL_EXPLOSION.playAt(level, burst.getX(), burst.getY(), burst.getZ(),
                .55f * scale, .85f, false);
        }
        // Two short, bounded native shrapnel reports: 50/150 ms after the opening flash.
        if (age == 1 || age == 3) CBCSoundEvents.SHRAPNEL_SHELL_EXPLOSION.playAt(level,
            burst.getX(), burst.getY(), burst.getZ(), (age == 1 ? .55f : .3f) * scale,
            (age == 1 ? 1.35f : 1.6f) / (float) Math.sqrt(scale), false);
        if (status == ParticleStatus.MINIMAL) return;
        if (age < 3 && CBCConfigs.client().showFlakClouds.get()) {
            int clouds = (int) ((status == ParticleStatus.ALL ? 8 : 3) * scale);
            for (int i = 0; i < clouds; i++) {
                double x = level.random.nextGaussian(), y = level.random.nextGaussian(), z = level.random.nextGaussian();
                level.addParticle(new FlakSmokeParticleData(12 + level.random.nextInt(8), 1.2f * scale),
                    burst.getX() + x * .3, burst.getY() + y * .3, burst.getZ() + z * .3,
                    x * .16 * scale, y * .16 * scale, z * .16 * scale);
            }
        }
        if (age > 3 || !CBCConfigs.client().showExtraFlakTrails.get()) return;
        // Sample actual fragment positions. No synthetic sphere, and at most 32/12 trails per tick.
        int stride = Math.max(1, (int) Math.ceil(count / (status == ParticleStatus.ALL ? 32.0 : 12.0)));
        int index = 0;
        for (var fragment : burst.getSubProjectiles()) {
            if (index++ % stride != 0) continue;
            var d = fragment.displacement();
            level.addParticle(new TrailSmokeParticleData(6), burst.getX() + d[0], burst.getY() + d[1],
                burst.getZ() + d[2], 0, 0, 0);
        }
    }
}
