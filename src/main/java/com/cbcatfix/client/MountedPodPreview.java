package com.cbcatfix.client;

import com.cbcatfix.rocket.*;
import com.simibubi.create.content.contraptions.ContraptionHandler;
import com.simibubi.create.content.contraptions.ContraptionHandlerClient;
import net.createmod.catnip.ghostblock.GhostBlockParams;
import net.createmod.catnip.ghostblock.GhostBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import rbasamoyai.createbigcannons.cannon_control.contraption.*;

@net.neoforged.fml.common.EventBusSubscriber(modid="cbcatfix", value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class MountedPodPreview {
    private static final RocketGhostRenderer RENDERER = new RocketGhostRenderer();
    record Target(PitchOrientedContraptionEntity entity, RocketPlacementCandidate candidate) {}

    @net.neoforged.bus.api.SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || mc.player.isShiftKeyDown() || mc.player.isSpectator()) return;
        var held = mc.player.getMainHandItem();
        if (!RocketGroundPlacement.isRocket(held)) return;
        var ray = ContraptionHandlerClient.getRayInputs(mc.player);
        var start = ray.getFirst();
        var end = ray.getSecond();
        var bounds = new AABB(start, end).inflate(16);
        double nearest = start.distanceToSqr(end);
        Target target = null;
        for (var ref : ContraptionHandler.loadedContraptions.get(mc.level).values()) {
            var entity = ref.get();
            if (entity == null || !entity.isAlive() || !entity.getBoundingBox().intersects(bounds)) continue;
            var hit = ContraptionHandlerClient.rayTraceContraption(start, end, entity);
            if (hit == null) continue;
            double distance = start.distanceToSqr(entity.toGlobalVector(hit.getLocation(), 1));
            if (distance >= nearest) continue;
            nearest = distance;
            target = null;
            if (entity instanceof PitchOrientedContraptionEntity carrier && entity.getContraption() instanceof AbstractMountedCannonContraption cannon) {
                var slot = candidate(carrier, cannon, hit.getBlockPos(), start, end, held);
                if (slot != null) target = new Target(carrier, slot);
            }
        }
        if (target == null) return;
        RENDERER.selectMounted(target, held);
        GhostBlocks.getInstance().showGhost(RENDERER, RENDERER,
            GhostBlockParams.of(target.candidate.state()).at(target.entity.blockPosition()).breathingAlpha(), 1);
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
