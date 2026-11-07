package com.cbcatfix.munitions;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.EntityType;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_he_rocket.HEMediumRocketItem;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket;

public class SmallSmokeRocketItem extends com.dsvv.cbcat.cannon.rocketpod.munitions.he_rocket.HE_RocketItem {
    public SmallSmokeRocketItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocket<?> getAutocannonProjectile(ItemStack stack, Level level) {
        SmallSmokeRocketProjectile projectile = CbcatFixMunitions.SMALL_SMOKE_ROCKET_PROJECTILE.get().create(level);
        if (projectile != null) {
            projectile.setFuze(this.getFuze(stack));
            projectile.setFuel(127);
            com.cbcatfix.rocket.RocketBalance.configureProjectile(stack, projectile);
        }
        return projectile;
    }

    @Override
    public EntityType<?> getEntityType(ItemStack stack) {
        return CbcatFixMunitions.SMALL_SMOKE_ROCKET_PROJECTILE.get();
    }

    @Override
    public ItemStack getCreativeTabCartridgeItem(int tracerColor) {
        return new ItemStack(this);
    }
}
