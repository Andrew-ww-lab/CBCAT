package com.cbcatfix.client;

import com.cbcatfix.munitions.FlakFragmentBurst;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.CBCClientCommon;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.index.CBCSoundEvents;

import java.lang.ref.WeakReference;

/** Local effects use the actual paths clipped by the burst. No extra server particles or sounds. */
public final class FlakBurstEffects {
    private record Style(float diameter, int lifetime, int trails, float pitch) {}
    private static final Style SMALL = new Style(1.5f, 30, 6, 1.15f);
    private static final Style MEDIUM = new Style(3, 60, 12, .9f);
    private static final Style LARGE = new Style(5, 100, 24, .7f);

    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static long lastTick, nextFlyby, nextRumble;
    private static int trailsLeft, reportsLeft, puffsLeft;
    private static Vec3 listener = Vec3.ZERO;

    private FlakBurstEffects() {}

    public static int tick(FlakFragmentBurst burst, int age) {
        var level = (ClientLevel) burst.level();
        long now = level.getGameTime();
        if (world.get() != level) {
            world = new WeakReference<>(level);
            lastTick = Long.MIN_VALUE;
            nextFlyby = nextRumble = now;
        }
        if (now != lastTick) {
            lastTick = now;
            trailsLeft = 96;
            puffsLeft = 48;
            reportsLeft = 3;
            listener = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        }
        Style style = switch (burst.getCaliber()) {
            case SMALL -> SMALL;
            case MEDIUM -> MEDIUM;
            case LARGE -> LARGE;
        };
        Vec3 center = burst.position();
        double distance = listener.distanceTo(center);
        if (age == 0 && distance > 40 && now >= nextRumble) {
            // Keep the sound directional at distances beyond vanilla's audible radius.
            Vec3 at = listener.add(center.subtract(listener).normalize().scale(6));
            CBCSoundEvents.SHELL_EXPLOSION.playAt(level, at.x, at.y, at.z,
                (float) (.65 * Math.min(1, 60 / distance)), style.pitch() * .68f, false);
            nextRumble = now + 4;
        } else if (age == 0 && distance <= 40 && reportsLeft > 0) {
            reportsLeft--;
            CBCSoundEvents.SHELL_EXPLOSION.playAt(level, center.x, center.y, center.z,
                .55f + style.diameter() * .14f, style.pitch(), false);
        }

        ParticleStatus status = CBCClientCommon.getParticleStatus();
        if (status == ParticleStatus.MINIMAL || distance > 192) return 0;
        int divisor = (status == ParticleStatus.ALL ? 1 : 2) * (distance > 96 ? 4 : distance > 48 ? 2 : 1);
        if (age == 0) open(level, center, style, divisor);
        int visible = Math.min(trailsLeft, Math.min(burst.getSubProjectileCount(), Math.max(1, style.trails() / divisor)));
        trailsLeft -= visible;
        return visible;
    }

    private static void open(ClientLevel level, Vec3 center, Style style, int divisor) {
        var random = level.random;
        int clouds = Math.min(puffsLeft, Math.max(3, (7 + style.trails() / 2) / divisor));
        puffsLeft -= clouds;
        if (clouds == 0) return;
        FlakParticle.flash(center, style.diameter());
        for (int i = 0; i < clouds / 2; i++) {
            Vec3 offset = Vec3.ZERO.offsetRandom(random, 1).scale(style.diameter() * .32);
            FlakParticle.ember(center, offset, style.diameter());
        }
        if (!CBCConfigs.client().showFlakClouds.get()) return;
        for (int i = 0; i < clouds; i++) {
            Vec3 offset = Vec3.ZERO.offsetRandom(random, 1).normalize()
                .scale(style.diameter() * (.12 + .25 * random.nextDouble()));
            int life = style.lifetime() - random.nextInt(style.lifetime() / 6);
            FlakParticle.smoke(center, offset, life, style.diameter() * (.14f + .1f * random.nextFloat()));
        }
    }

    public static void segment(FlakFragmentBurst burst, Vec3 start, Vec3 end, boolean visible) {
        var level = burst.level();
        Vec3 delta = end.subtract(start);
        if (level.getGameTime() >= nextFlyby && listener.distanceToSqr(start) > 4) {
            double t = listener.subtract(start).dot(delta) / delta.lengthSqr();
            if (t > 0 && t < 1) {
                var near = start.add(delta.scale(t));
                if (listener.distanceToSqr(near) < 4) {
                    CBCSoundEvents.MACHINE_GUN_ROUND_FLYBY.playAt(level, near.x, near.y, near.z, .38f, 1.45f, false);
                    nextFlyby = level.getGameTime() + 5;
                }
            }
        }
        if (!visible) return;
        FlakParticle.streak(start, delta, CBCConfigs.client().showExtraFlakTrails.get() && delta.lengthSqr() >= 1);
    }
}
