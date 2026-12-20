package com.cbcatfix.client;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Local afterimages outlive short server bursts, but never extend past the recorded collision. */
final class FlakParticle extends TextureSheetParticle {
    private enum Kind { FLASH, EMBER, SMOKE, STREAK }
    private Kind kind = Kind.FLASH;
    private Vec3 path = Vec3.ZERO;
    private final SpriteSet sprites;
    private final Vec3 origin;

    FlakParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.origin = new Vec3(x, y, z);
        setSprite(sprites.get(0, 2));
        hasPhysics = false;
        lifetime = 5;
        quadSize = .45f;
    }

    private static FlakParticle spawn(Vec3 at) {
        var p = Minecraft.getInstance().particleEngine.createParticle(CbcatFixMunitions.FLAK_PARTICLE.get(),
            at.x, at.y, at.z, 0, 0, 0);
        return p instanceof FlakParticle flak ? flak : null;
    }

    static void flash(Vec3 at, float diameter) {
        var p = spawn(at);
        if (p != null) p.quadSize = diameter * .7f;
    }

    static void ember(Vec3 at, Vec3 offset, float diameter) {
        var p = spawn(at);
        if (p == null) return;
        p.kind = Kind.EMBER;
        p.path = offset;
        p.lifetime = 5 + p.random.nextInt(3);
        p.quadSize = diameter * (.10f + .07f * p.random.nextFloat());
        p.roll = p.oRoll = p.random.nextFloat() * Mth.TWO_PI;
        p.setSprite(p.sprites.get(1, 2));
    }

    static void smoke(Vec3 at, Vec3 offset, int life, float size) {
        var p = spawn(at);
        if (p == null) return;
        p.kind = Kind.SMOKE;
        p.path = offset;
        p.quadSize = size;
        p.lifetime = life;
        p.roll = p.oRoll = p.random.nextFloat() * Mth.TWO_PI;
        p.setSprite(p.sprites.get(1 + p.random.nextInt(2), 2));
    }

    static void streak(Vec3 start, Vec3 delta, boolean smoke) {
        var p = spawn(start);
        if (p == null) return;
        p.kind = Kind.STREAK;
        p.path = delta;
        p.lifetime = smoke ? 8 : 4;
    }

    @Override public void tick() {
        if (++age >= lifetime) {
            remove();
            return;
        }
        if (kind != Kind.SMOKE && kind != Kind.EMBER) return;
        xo = x;
        yo = y;
        zo = z;
        double expansion = 1 - Math.exp(-age * (kind == Kind.EMBER ? .42 : .17));
        setPos(origin.x + path.x * expansion, origin.y + path.y * expansion + quadSize * age / lifetime,
            origin.z + path.z * expansion);
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        float time = age + partialTick;
        float t = Math.clamp(time / lifetime, 0, 1);
        if (kind == Kind.STREAK) {
            FlakFragmentRenderer.draw(buffer, camera, origin, path, time, lifetime > 4, sprite);
            return;
        }
        if (kind == Kind.FLASH) {
            setColor(1, 1 - .56f * t, .84f * (1 - t));
            alpha = 1 - t * t;
        } else if (kind == Kind.EMBER) {
            setColor(1, .92f - .68f * t, .5f * (1 - t));
            alpha = .95f * (1 - t * t);
        } else {
            float shade = .23f + .43f * t;
            setColor(shade, shade, shade * 1.06f);
            alpha = .82f * Math.clamp((time - 2) / 5, 0, 1) * (1 - t * t);
        }
        super.render(buffer, camera, partialTick);
    }

    @Override public float getQuadSize(float partialTick) {
        float time = age + partialTick;
        return quadSize * (kind == Kind.FLASH ? .55f + .14f * time : .35f + .55f * Math.min(1, time / 9) + .4f * time / lifetime);
    }

    @Override public AABB getRenderBoundingBox(float partialTick) {
        return kind == Kind.STREAK ? getBoundingBox().expandTowards(path).inflate(.5) : getBoundingBox().inflate(quadSize * 2);
    }

    @Override protected int getLightColor(float partialTick) {
        return kind == Kind.SMOKE ? super.getLightColor(partialTick) : LightTexture.FULL_BRIGHT;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
}
