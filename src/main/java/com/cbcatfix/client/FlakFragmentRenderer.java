package com.cbcatfix.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

/** Camera-facing hot tracer with a thin fading tail along a validated segment. */
final class FlakFragmentRenderer {
    private FlakFragmentRenderer() {}

    static void draw(VertexConsumer buffer, Camera camera, Vec3 start, Vec3 path, float time, boolean smoke, TextureAtlasSprite sprite) {
        Vec3 base = start.subtract(camera.getPosition());
        float t = Math.min(time / 4, 1);
        Vec3 head = base.add(path.scale(Math.min(1, .16 + t * 1.12)));
        Vec3 tail = base.add(path.scale(Math.max(0, t * 1.4 - .4)));
        Vec3 normal = path.cross(base).normalize();
        if (smoke) {
            // Let the short-lived vapour linger behind the hot tip along the same clipped path.
            Vec3 width = normal.scale(.07 + time * .025);
            int opacity = (int) (100 * (1 - time / 8));
            smokeVertex(buffer, base.subtract(width), sprite.getU0(), sprite.getV0(), opacity);
            smokeVertex(buffer, head.subtract(width), sprite.getU1(), sprite.getV0(), opacity);
            smokeVertex(buffer, head.add(width), sprite.getU1(), sprite.getV1(), opacity);
            smokeVertex(buffer, base.add(width), sprite.getU0(), sprite.getV1(), opacity);
        }
        if (t >= 1) return;
        Vec3 edge = normal.scale(.032 + .0011 * head.length());
        Vec3 tailEdge = edge.scale(.32);
        int alpha = (int) (255 * (1 - t * t));
        vertex(buffer, tail.subtract(tailEdge), sprite.getU(.33f), sprite.getV(.48f), 125, 38, alpha / 6);
        vertex(buffer, head.subtract(edge), sprite.getU(.6f), sprite.getV(.48f), 244, 180, alpha);
        vertex(buffer, head.add(edge), sprite.getU(.6f), sprite.getV(.52f), 244, 180, alpha);
        vertex(buffer, tail.add(tailEdge), sprite.getU(.33f), sprite.getV(.52f), 125, 38, alpha / 6);
    }

    private static void smokeVertex(VertexConsumer buffer, Vec3 point, float u, float v, int alpha) {
        buffer.addVertex((float) point.x, (float) point.y, (float) point.z).setUv(u, v)
            .setColor(196, 199, 205, alpha).setLight(LightTexture.FULL_BRIGHT);
    }

    private static void vertex(VertexConsumer buffer, Vec3 point, float u, float v, int green, int blue, int alpha) {
        buffer.addVertex((float) point.x, (float) point.y, (float) point.z).setUv(u, v)
            .setColor(255, green, blue, alpha).setLight(LightTexture.FULL_BRIGHT);
    }
}
