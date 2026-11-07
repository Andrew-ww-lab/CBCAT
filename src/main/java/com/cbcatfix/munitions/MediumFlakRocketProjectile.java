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

public class MediumFlakRocketProjectile extends AbstractMediumFuzedRocket<AbstractHeavyAutocannonProjectile> {
    public MediumFlakRocketProjectile(EntityType<? extends MediumFlakRocketProjectile> type, Level level) {
        super(type, level, 1.0d, 9.0d, null);
    }

    @Override
    public EntityDamagePropertiesComponent getDamageProperties() {
        return CbcatFixConfig.HEAVY_AUTOCANNON_FLAK.damageProperties();
    }

    @Override
    protected BallisticPropertiesComponent getBallisticProperties() {
        // Retain the existing carrier mass/ballistics so changing the warhead does not change flight.
        // No heavy projectile is constructed, and neither its damage nor explosion is used.
        return RocketBallistics.properties(this, CbcatFixConfig.HEAVY_AUTOCANNON_HE.ballisticProperties());
    }

    @Override
    protected void detonate(Position pos) {
        if (!level().isClientSide()) { FlakEffect.detonateHeavyAutocannon(this, pos, ((RocketPayloadAccess)this).cbcatfix$getPayloadCount()); }
    }
}
