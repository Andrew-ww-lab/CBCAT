package com.cbcatfix.munitions;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.core.Position;
import com.cbcatfix.config.CbcatFixConfig;
import com.cbcatfix.rocket.RocketBallistics;
import rbasamoyai.createbigcannons.munitions.config.components.BallisticPropertiesComponent;
import rbasamoyai.createbigcannons.munitions.config.components.EntityDamagePropertiesComponent;
import com.cbcatfix.rocket.RocketPayloadAccess;

public class SmallSmokeRocketProjectile extends com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractFuzedRocket<rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile> {
    public SmallSmokeRocketProjectile(EntityType<? extends SmallSmokeRocketProjectile> type, Level level) {
        super(type, level, 1.0d, 9.0d, null);
    }

    @Override
    public EntityDamagePropertiesComponent getDamageProperties() {
        return CbcatFixConfig.HEAVY_AUTOCANNON_SMOKE.damageProperties();
    }

    @Override
    protected BallisticPropertiesComponent getBallisticProperties() {
        // Retain the existing carrier mass/ballistics so changing the warhead does not change flight.
        // No heavy projectile is constructed, and neither its damage nor explosion is used.
        return RocketBallistics.properties(this, CbcatFixConfig.HEAVY_AUTOCANNON_HE.ballisticProperties());
    }

    @Override
    protected void detonate(Position pos) {
        if (!level().isClientSide()) { CbcatSmokeCompat.detonate(this, pos, com.cbcatfix.rocket.RocketBalance.payloadScale(((RocketPayloadAccess)this).cbcatfix$getPayloadCount())); }
    }
}
