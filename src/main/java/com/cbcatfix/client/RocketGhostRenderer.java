package com.cbcatfix.client;

import com.cbcatfix.rocket.RocketPlacementCandidate;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.ghostblock.GhostBlockParams;
import net.createmod.catnip.ghostblock.GhostBlockRenderer;
import net.createmod.catnip.ghostblock.GhostBlocks;
import net.createmod.catnip.impl.client.render.ColoringVertexConsumer;
import net.createmod.catnip.placement.PlacementClient;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Approved model adapter for Catnip's public ghost extension, not a second placement renderer framework. */
final class RocketGhostRenderer extends GhostBlockRenderer {
    private rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity mounted;
    void selectMounted(MountedPodPreview.Target target, ItemStack held) {
        select(target.candidate(), held);
        mounted = target.entity();
    }
    private RocketPlacementCandidate candidate;
    private ItemStack held = ItemStack.EMPTY;

    void select(RocketPlacementCandidate candidate, ItemStack held) {
        mounted = null;
        this.candidate = candidate;
        this.held = held;
    }

    @Override public void render(PoseStack pose, SuperRenderTypeBuffer buffer, Vec3 camera, GhostBlockParams params) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.options.hideGui
            || (held != mc.player.getMainHandItem() && held != mc.player.getOffhandItem())) return;
        // Revalidate immediately: a ghost must not linger on a newly filled or invalid slot.
        var current = candidate;
        if (mounted == null) {
            if (!(mc.hitResult instanceof BlockHitResult hit)) return;
            current = RocketPlacementCandidate.resolve(mc.level, mc.player, hit, held);
        } else {
            var owner = (rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption) mounted.getContraption();
            var breech = owner.presentBlockEntities.get(candidate.origin());
            if (breech == null || !mounted.isAlive() || owner.disassembled) return;
            var ray = com.simibubi.create.content.contraptions.ContraptionHandlerClient.getRayInputs(mc.player);
            var hit = com.simibubi.create.content.contraptions.ContraptionHandlerClient.rayTraceContraption(ray.getFirst(), ray.getSecond(), mounted);
            current = hit == null ? null : MountedPodPreview.candidate(mounted, owner, hit.getBlockPos(), ray.getFirst(), ray.getSecond(), held);
        }
        if (current == null || !current.equals(candidate)) return;
        float alpha = (float) GhostBlocks.getBreathingAlpha() * (mounted == null ? PlacementClient.getCurrentAlpha() : 1) * .75f;
        var vertices = new ColoringVertexConsumer(buffer.getEarlyBuffer(RenderType.translucent()), 1, 1, 1, alpha);
        pose.pushPose();
        Vec3 origin = Vec3.atLowerCornerOf(current.origin());
        if (mounted != null) {
            float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
            Vec3 position = mounted.getPosition(partial).subtract(camera);
            pose.translate(position.x, position.y, position.z);
            mounted.applyLocalTransforms(pose, partial);
            pose.translate(origin.x, origin.y, origin.z);
        } else {
        if (ModList.get().isLoaded("sable")) origin = SableTransform.apply(pose, origin);
        pose.translate(origin.x - camera.x, origin.y - camera.y, origin.z - camera.z);
        }
        RocketModelRenderer.render(mc.getItemRenderer(), held, current.tier(), current.facing(), current.center(),
            current.state(), pose, ignored -> vertices, LightTexture.FULL_BRIGHT, current.foldedFins());
        pose.popPose();
    }

    /** Isolated so Sable stays optional; use its own render-pose bridge. */
    private static final class SableTransform {
        static Vec3 apply(PoseStack pose, Vec3 origin) {
            var sublevel = dev.ryanhcode.sable.Sable.HELPER.getContainingClient(origin);
            dev.ryanhcode.sable.util.SublevelRenderOffsetHelper.posePlotToProjected(sublevel, pose);
            return origin.subtract(dev.ryanhcode.sable.util.SublevelRenderOffsetHelper.translation(origin));
        }
    }
}
