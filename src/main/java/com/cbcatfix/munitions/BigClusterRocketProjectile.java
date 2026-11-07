package com.cbcatfix.munitions;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.core.Position;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumFuzedRocket;
import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectile;
import com.cbcatfix.config.CbcatFixConfig;
import com.cbcatfix.rocket.RocketBallistics;
import rbasamoyai.createbigcannons.munitions.config.components.BallisticPropertiesComponent;
import rbasamoyai.createbigcannons.munitions.config.components.EntityDamagePropertiesComponent;
import com.cbcatfix.rocket.RocketPayloadAccess;

public class BigClusterRocketProjectile extends AbstractMediumFuzedRocket<AbstractHeavyAutocannonProjectile> {
    private net.minecraft.world.item.ItemStack payload = net.minecraft.world.item.ItemStack.EMPTY;
    public void setPayload(net.minecraft.world.item.ItemStack stack) { payload = stack.copy(); }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("ClusterPayload", payload.saveOptional(level().registryAccess()));
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        payload = net.minecraft.world.item.ItemStack.parseOptional(level().registryAccess(), tag.getCompound("ClusterPayload"));
    }
    public BigClusterRocketProjectile(EntityType<? extends BigClusterRocketProjectile> type, Level level) {
        super(type, level, 1.0d, 9.0d, null);
    }

    @Override
    public EntityDamagePropertiesComponent getDamageProperties() {
        return CbcatFixConfig.CLUSTER_SHELL.damageProperties();
    }

    @Override
    protected BallisticPropertiesComponent getBallisticProperties() {
        // Retain the existing carrier mass/ballistics so changing the warhead does not change flight.
        // No heavy projectile is constructed, and neither its damage nor explosion is used.
        return RocketBallistics.properties(this, CbcatFixConfig.HEAVY_AUTOCANNON_HE.ballisticProperties());
    }

    @Override
    protected void detonate(Position pos) {
        if (!level().isClientSide()) { setPos(pos.x(), pos.y(), pos.z());
            String type = payload.get(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE);
            if (type != null) {
                var saved = payload.getOrDefault(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES, net.minecraft.world.item.component.ItemContainerContents.EMPTY);
                var originals = saved.stream().toList();
                var fuzes = new net.minecraft.world.item.ItemStack[((RocketPayloadAccess)this).cbcatfix$getPayloadCount() > 1 ? 16 : 8];
                for (int i = 0; i < fuzes.length; i++) fuzes[i] = originals.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : originals.get(i % originals.size()).copy();
                ClusterEffect.releaseRocket(this, type, fuzes);
            } }
    }
}
