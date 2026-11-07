package com.cbcatfix.munitions;

import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractFuzedHeavyAutocannonProjectileItem;
import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class HeavyFlakProjectileItem extends AbstractFuzedHeavyAutocannonProjectileItem {
    public HeavyFlakProjectileItem(Properties properties) { super(properties); }

    @Override public AbstractHeavyAutocannonProjectile getAutocannonProjectile(ItemStack stack, Level level) {
        var projectile = CbcatFixMunitions.HEAVY_FLAK_PROJECTILE.get().create(level);
        if (projectile != null) projectile.setFuze(getFuze(stack));
        return projectile;
    }

    @Override public EntityType<?> getEntityType(ItemStack stack) {
        return CbcatFixMunitions.HEAVY_FLAK_PROJECTILE.get();
    }
}
