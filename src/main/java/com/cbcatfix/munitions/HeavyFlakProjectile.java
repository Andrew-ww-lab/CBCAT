package com.cbcatfix.munitions;

import com.cbcatfix.config.CbcatFixConfig;
import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractFuzedHeavyAutocannonProjectile;
import net.minecraft.core.Position;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import rbasamoyai.createbigcannons.munitions.config.components.BallisticPropertiesComponent;
import rbasamoyai.createbigcannons.munitions.config.components.EntityDamagePropertiesComponent;

public class HeavyFlakProjectile extends AbstractFuzedHeavyAutocannonProjectile {
    private boolean detonated;

    public HeavyFlakProjectile(EntityType<? extends HeavyFlakProjectile> type, Level level) {
        super(type, level);
    }

    @Override public EntityDamagePropertiesComponent getDamageProperties() {
        return CbcatFixConfig.HEAVY_AUTOCANNON_FLAK.damageProperties();
    }

    @Override protected BallisticPropertiesComponent getBallisticProperties() {
        return CbcatFixConfig.HEAVY_AUTOCANNON_FLAK.ballisticProperties();
    }

    @Override protected void detonate(Position position) {
        if (level().isClientSide() || detonated) return;
        detonated = true;
        FlakEffect.detonateHeavyAutocannon(this, position, 1);
        discard();
    }
}
