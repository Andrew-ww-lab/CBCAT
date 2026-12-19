package com.cbcatfix.client;

import com.cbcatfix.rocket.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.ContraptionHandler;
import com.simibubi.create.content.contraptions.ContraptionHandlerClient;
import net.createmod.catnip.ghostblock.GhostBlockParams;
import net.createmod.catnip.ghostblock.GhostBlocks;
import net.createmod.catnip.outliner.AABBOutline;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import rbasamoyai.createbigcannons.cannon_control.contraption.*;
import rbasamoyai.createbigcannons.munitions.fuzes.FuzeItem;

@net.neoforged.fml.common.EventBusSubscriber(modid="cbcatfix", value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class MountedPodPreview {
    private static final RocketGhostRenderer RENDERER = new RocketGhostRenderer();
    private static final Object ATTACHMENT = new Object();
    record Target(PitchOrientedContraptionEntity entity, RocketPlacementCandidate candidate) {}
    private record PodHit(PitchOrientedContraptionEntity entity, AbstractMountedCannonContraption cannon,
                          BlockPos pos, Vec3 start, Vec3 end) {}

    @net.neoforged.bus.api.SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || mc.player.isShiftKeyDown() || mc.player.isSpectator()) return;
        var held = mc.player.getMainHandItem();
        if (!RocketGroundPlacement.isRocket(held)) return;
        var hit = nearestPod(mc);
        if (hit == null) return;
        var slot = candidate(hit.entity, hit.cannon, hit.pos, hit.start, hit.end, held);
        if (slot == null) return;
        RENDERER.selectMounted(new Target(hit.entity, slot), held);
        GhostBlocks.getInstance().showGhost(RENDERER, RENDERER,
            GhostBlockParams.of(slot.state()).at(hit.entity.blockPosition()).breathingAlpha(), 1);
    }

    private static PodHit nearestPod(Minecraft mc) {
        var contraptions = ContraptionHandler.loadedContraptions.get(mc.level);
        if (contraptions.isEmpty()) return null;
        var ray = ContraptionHandlerClient.getRayInputs(mc.player);
        var start = ray.getFirst();
        var end = ray.getSecond();
        var bounds = new AABB(start, end).inflate(16);
        double nearest = start.distanceToSqr(end);
        PodHit target = null;
        for (var ref : contraptions.values()) {
            var entity = ref.get();
            if (entity == null || !entity.isAlive() || !entity.getBoundingBox().intersects(bounds)) continue;
            var hit = ContraptionHandlerClient.rayTraceContraption(start, end, entity);
            if (hit == null) continue;
            double distance = start.distanceToSqr(entity.toGlobalVector(hit.getLocation(), 1));
            if (distance >= nearest) continue;
            nearest = distance;
            target = null;
            if (entity instanceof PitchOrientedContraptionEntity carrier && entity.getContraption() instanceof AbstractMountedCannonContraption cannon) {
                target = new PodHit(carrier, cannon, hit.getBlockPos(), start, end);
            }
        }
        return target;
    }

    /** A mounted pod is an entity, so the normal block outline cannot follow its pitch or yaw. */
    public static boolean showAttachmentHint(Minecraft mc, ItemStack held) {
        if (!held.isEmpty() && !(held.getItem() instanceof FuzeItem)
            && !(held.getItem() instanceof RocketControlModule) && !AllItems.WRENCH.isIn(held)) return false;
        var hit = nearestPod(mc);
        if (hit == null) return false;
        var lane = LauncherAssembly.findBreech(hit.cannon, hit.pos);
        if (lane == null) return false;
        var breech = hit.cannon.presentBlockEntities.get(lane);
        if (!(breech instanceof MountedRocketStorage storage)) return false;
        var base = Vec3.atLowerCornerOf(lane);
        var selection = MountedRocketInteraction.select(breech, hit.entity.toLocalVector(hit.start, 1).subtract(base),
            hit.entity.toLocalVector(hit.end, 1).subtract(base));
        if (selection == null) return true;
        var hint = RocketAttachmentHint.select(storage.cbcatfix$rocketInSlot(selection.slot()), held,
            selection.mount().attachmentZones(), selection.hit());
        if (hint == null) return true;
        var outline = new AABBOutline(hint.box().move(base)) {
            @Override
            public void render(PoseStack pose, SuperRenderTypeBuffer buffers, Vec3 camera, float pt) {
                if (!hit.entity.isAlive() || hit.cannon.disassembled) return;
                pose.pushPose();
                Vec3 offset = hit.entity.getPosition(pt).subtract(camera);
                pose.translate(offset.x, offset.y, offset.z);
                hit.entity.applyLocalTransforms(pose, pt);
                super.render(pose, buffers, Vec3.ZERO, pt);
                pose.popPose();
            }
        };
        Outliner.getInstance().showOutline(ATTACHMENT, outline).colored(hint.color())
            .clearTextures().disableLineNormals().lineWidth(1.0f / 32);
        return true;
    }

    static RocketPlacementCandidate candidate(PitchOrientedContraptionEntity entity, AbstractMountedCannonContraption cannon,
            BlockPos hit, Vec3 start, Vec3 end, ItemStack held) {
        var lane = LauncherAssembly.findBreech(cannon, hit);
        if (lane == null) return null;
        var base = Vec3.atLowerCornerOf(lane);
        var breech = cannon.presentBlockEntities.get(lane);
        var selection = MountedRocketInteraction.select(breech, entity.toLocalVector(start, 1).subtract(base),
            entity.toLocalVector(end, 1).subtract(base), true);
        return RocketPlacementCandidate.launcher(breech, selection, held, cannon);
    }
}
