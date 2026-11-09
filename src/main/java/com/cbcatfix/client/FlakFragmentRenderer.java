package com.cbcatfix.client;

import com.cbcatfix.munitions.FlakFragmentBurst;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import rbasamoyai.createbigcannons.munitions.big_cannon.shrapnel.ShrapnelBurstRenderer;
import rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile;

/** Full-bright streaks using CBC's existing tracer color texture. */
public final class FlakFragmentRenderer extends ShrapnelBurstRenderer<FlakFragmentBurst> {
    private static final RenderType TRACER = RenderType.entityCutoutNoCull(
        ResourceLocation.parse("createbigcannons:textures/entity/color.png"));

    public FlakFragmentRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public void render(FlakFragmentBurst burst, float yaw, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int light) {
        // RPL normally extrapolates a full velocity segment. That can draw through cover
        // or beyond the range cap before the next collision tick; render validated positions.
        super.render(burst, yaw, 0, poseStack, buffers, light);
        // Show the last actually traversed segment for one client tick, even for 5/10-block bursts.
        // This is cosmetic only and never extends past the collision or range endpoint.
        for (var segment : burst.getCompletedVisualSegments()) {
            var end = segment.displacement();
            poseStack.pushPose();poseStack.translate(end[0], end[1], end[2]);
            renderSubProjectile(segment, 0, poseStack, buffers, light);
            poseStack.popPose();
        }
    }

    @Override protected void renderSubProjectile(SubProjectile fragment, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int light) {
        double[] v = fragment.velocity();
        Vector3f direction = new Vector3f((float)v[0], (float)v[1], (float)v[2]);
        float speed = direction.length();
        if (speed < 0.001f) return;
        double[] d = fragment.displacement();
        float traveled = (float) Math.sqrt(d[0]*d[0] + d[1]*d[1] + d[2]*d[2]);
        float length = Math.min(Math.min(speed * 0.28f, 5), traveled);
        if (length < 0.001f) return;
        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0,0,1), direction.normalize()));
        var pose = poseStack.last().pose();
        var buffer = buffers.getBuffer(TRACER);
        float w = 0.045f;
        vertex(buffer,pose,-w,0,-length);vertex(buffer,pose,w,0,-length);
        vertex(buffer,pose,w,0,0);vertex(buffer,pose,-w,0,0);
        vertex(buffer,pose,0,-w,-length);vertex(buffer,pose,0,w,-length);
        vertex(buffer,pose,0,w,0);vertex(buffer,pose,0,-w,0);
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, float x, float y, float z) {
        buffer.addVertex(pose,x,y,z).setColor(255,220,150,255).setUv(0,0)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(0,1,0);
    }
}
