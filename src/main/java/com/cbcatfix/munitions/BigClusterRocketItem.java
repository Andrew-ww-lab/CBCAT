package com.cbcatfix.munitions;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.EntityType;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_he_rocket.HEMediumRocketItem;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket;

public class BigClusterRocketItem extends HEMediumRocketItem {
    public BigClusterRocketItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public AbstractMediumRocket<?> getAutocannonProjectile(ItemStack stack, Level level) {
        BigClusterRocketProjectile projectile = CbcatFixMunitions.BIG_CLUSTER_ROCKET_PROJECTILE.get().create(level);
        if (projectile != null) {
            projectile.setPayload(stack.getOrDefault(rbasamoyai.createbigcannons.index.CBCDataComponents.PROJECTILE, net.minecraft.world.item.component.ItemContainerContents.EMPTY).copyOne());
            projectile.setFuze(this.getFuze(stack));
            projectile.setFuel(127);
            com.cbcatfix.rocket.RocketBalance.configureProjectile(stack, projectile);
        }
        return projectile;
    }

    @Override
    public EntityType<?> getEntityType(ItemStack stack) {
        return CbcatFixMunitions.BIG_CLUSTER_ROCKET_PROJECTILE.get();
    }

    @Override
    public ItemStack getCreativeTabCartridgeItem(int tracerColor) {
        return new ItemStack(this);
    }
}
