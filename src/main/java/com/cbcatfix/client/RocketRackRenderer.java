package com.cbcatfix.client;

import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketGeometry;
import com.cbcatfix.rocket.RocketRackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class RocketRackRenderer implements BlockEntityRenderer<RocketRackBlockEntity> {
    private final ItemRenderer itemRenderer;

    public RocketRackRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(RocketRackBlockEntity rack, float partialTicks, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var slots = rack.inventory();
        for (int i = 0; i < slots.getSlots(); i++) {
            var rocket = slots.getStackInSlot(i);
            if (!rocket.isEmpty()) {
                RocketModelRenderer.render(itemRenderer, rocket, rack.tier(), rack.facing(), rack.modelCenter(i),
                    rack.getBlockState(), pose, buffers, light, rack.fins(i));
            }
        }
    }

    @Override
    public AABB getRenderBoundingBox(RocketRackBlockEntity rack) {
        Vec3 extension = Vec3.atLowerCornerOf(rack.facing().getNormal()).scale(RocketGeometry.bodyLength(rack.tier()) - 1);
        var bounds = new AABB(rack.getBlockPos()).expandTowards(extension);
        // Large fin tips extend 1.75 model pixels beyond the outer edges of the rack.
        return rack.tier() == RocketBalance.Tier.BIG ? bounds.inflate(1.75 / 16) : bounds;
    }

    @Override
    public boolean shouldRenderOffScreen(RocketRackBlockEntity rack) {
        return rack.nextOccupiedSlot() >= 0;
    }
}
