package com.cbcatfix.client;

import com.cbcatfix.rocket.RocketAttachmentZones;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketFinState;
import com.cbcatfix.rocket.RocketGeometry;
import com.cbcatfix.rocket.RocketRackBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import rbasamoyai.createbigcannons.index.CBCBlockPartials;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

/** The same full item model and CBC fuze partial for placed and mounted rockets. */
public final class RocketModelRenderer {
    private RocketModelRenderer() {}

    public static void render(ItemRenderer renderer, ItemStack rocket, RocketBalance.Tier tier,
                              Direction facing, Vec3 center, BlockState state, PoseStack pose,
                              MultiBufferSource buffers, int light) {
        render(renderer, rocket, tier, facing, center, state, pose, buffers, light, RocketFinState.OPEN);
    }

    public static void render(ItemRenderer renderer, ItemStack rocket, RocketBalance.Tier tier,
                              Direction facing, Vec3 center, BlockState state, PoseStack pose,
                              MultiBufferSource buffers, int light, RocketFinState fins) {
        Vec3 forward = Vec3.atLowerCornerOf(facing.getNormal());
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        renderBody(renderer, rocket, tier, forward, rocket.has(com.cbcatfix.rocket.RocketComponents.SOCKET.get()),
            fins, rackSupport(state), pose, buffers, light, null, 0);
        pose.popPose();
        if (!rocket.getOrDefault(CBCDataComponents.FUZE, ItemContainerContents.EMPTY).copyOne().isEmpty()) {
            Vec3 offset = center.subtract(0.5, 0.5, 0.5)
                .add(forward.scale((RocketGeometry.bodyLength(tier) - 1) * 0.5));
            pose.pushPose();
            pose.translate(offset.x, offset.y, offset.z);
            CachedBuffers.partialFacing(CBCBlockPartials.FUZE, state, facing)
                .light(light).renderInto(pose, buffers.getBuffer(RenderType.cutout()));
            pose.popPose();
        }
    }

    @Nullable
    static Vec3 rackSupport(BlockState state) {
        if (!(state.getBlock() instanceof RocketRackBlock)) return null;
        var mount = state.getValue(RocketRackBlock.MOUNT);
        return Vec3.atLowerCornerOf(mount.support(state.getValue(RocketRackBlock.FACING)).getNormal());
    }

    static void renderBody(ItemRenderer renderer, ItemStack rocket, RocketBalance.Tier tier, Vec3 forward,
                           boolean controlBand, RocketFinState fins, @Nullable Vec3 support, PoseStack pose,
                           MultiBufferSource buffers, int light, @Nullable Level level, int seed) {
        // The mount may have rolled since launch. Preserve the flight axis while aligning the fins.
        Vec3 down = support == null ? Vec3.ZERO : support.subtract(forward.scale(support.dot(forward)));
        if (down.lengthSqr() > 1e-6) {
            pose.mulPose(new Quaternionf().lookAlong(down.toVector3f(), forward.toVector3f()).conjugate());
        } else {
            pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) forward.x, (float) forward.y, (float) forward.z));
        }
        if (controlBand) {
            renderControlBand(tier, pose, buffers, light, fins == RocketFinState.FOLDED);
        }
        pose.scale(1, RocketGeometry.modelLengthScale(tier), 1);
        pose.translate(0, RocketGeometry.modelPivotOffset(tier), 0);
        var variant = GroundRocketModels.get(rocket.getItem(), fins);
        if (variant == null) {
            renderer.renderStatic(rocket, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, level, seed);
        } else {
            var model = net.minecraft.client.Minecraft.getInstance().getModelManager().getModel(variant);
            renderer.render(rocket, ItemDisplayContext.FIXED, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
        }
    }

    private static void renderControlBand(RocketBalance.Tier tier, PoseStack pose, MultiBufferSource buffers, int light,
                                          boolean foldedFins) {
        pose.pushPose();
        pose.translate(0, RocketAttachmentZones.moduleOffset(tier), 0);
        float width = foldedFins ? (float) RocketGeometry.stackBodyWidth(tier) + 1f / 80
            : (float) RocketGeometry.stackBodyWidth(tier) + 1f / 64;
        // CBC's fuze partial spans x/y 7..9 and z 16..17 in model pixels.
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
        pose.scale(width * 8, width * 8, 1);
        pose.translate(-0.5, -0.5, -16.5 / 16.0);
        CachedBuffers.partial(CBCBlockPartials.FUZE, com.cbcatfix.munitions.CbcatFixMunitions.ROCKET_BLOCK.get().defaultBlockState())
            .light(light).renderInto(pose, buffers.getBuffer(RenderType.cutout()));
        pose.popPose();
    }
}
