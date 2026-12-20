package com.cbcatfix.munitions;

import com.dsvv.cbcat.registry.DataComponentRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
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
    private ItemStack payload = ItemStack.EMPTY;
    public void setPayload(ItemStack stack) { payload = stack.copy(); }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("ClusterPayload", payload.saveOptional(level().registryAccess()));
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        payload = ItemStack.parseOptional(level().registryAccess(), tag.getCompound("ClusterPayload"));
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
        if (level().isClientSide()) return;
        String type = payload.get(DataComponentRegistry.CLUSTER_PROJECTILE);
        if (type == null) return;
        setPos(pos.x(), pos.y(), pos.z());
        var saved = payload.getOrDefault(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.EMPTY);
        int charges = ((RocketPayloadAccess) this).cbcatfix$getPayloadCount();
        ClusterEffect.releaseRocket(this, type, ClusterPayload.rocketFuzes(saved, charges));
    }
}
