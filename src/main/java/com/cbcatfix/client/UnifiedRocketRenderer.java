package com.cbcatfix.client;

import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketFinState;
import com.cbcatfix.rocket.RocketFlightEffects;
import com.cbcatfix.rocket.RocketRackBlockEntity;
import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketSableCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

public class UnifiedRocketRenderer<T extends AbstractCannonProjectile> extends EntityRenderer<T> {
    private final ItemRenderer itemRenderer;

    public UnifiedRocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(T entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light) {
        var flight = entity instanceof RocketPayloadAccess payload ? payload.cbcatfix$flightState() : null;
        Vec3 direction = flight == null ? RocketFlightEffects.forward(entity) : flight.interpolatedForward(entity, partialTicks);
        Vec3 support = null;
        var fins = RocketFinState.OPEN;
        var origin = flight == null ? null : flight.rackOrigin(partialTicks);
        if (origin != null && entity.level().hasChunkAt(origin)) {
            var local = RocketModelRenderer.rackSupport(entity.level().getBlockState(origin));
            if (local != null) {
                var frame = RocketSableCompat.launchFrame(entity.level(), Vec3.atCenterOf(origin), local);
                support = frame.forward();
                fins = RocketFinState.RACK;
                if (entity.level().getBlockEntity(origin) instanceof RocketRackBlockEntity rack) {
                    var offset = entity.getPosition(partialTicks).subtract(frame.center());
                    fins = rack.launchFins(offset.dot(support.cross(direction).normalize()), offset.dot(direction));
                }
            }
        }
        poseStack.pushPose();
        RocketModelRenderer.renderBody(itemRenderer, modelStack(entity), RocketBalance.tierForProjectile(entity),
            direction, flight != null && flight.activeRadarEquipped, fins, support,
            poseStack, buffers, light, entity.level(), entity.getId());
        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffers, light);
    }

    private static ItemStack modelStack(AbstractCannonProjectile entity) {
        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String itemPath = entityId.getNamespace().equals("cbc_at")
            ? entityId.getPath() + "_item"
            : entityId.getPath();
        return new ItemStack(BuiltInRegistries.ITEM.get(
            ResourceLocation.fromNamespaceAndPath(entityId.getNamespace(), itemPath)
        ));
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;
    }
}
