package com.cbcatfix.rocket;

import com.cbcatfix.config.CbcatFixConfig;
import com.cbcatfix.mixin.AbstractCannonProjectileAccess;
import com.cbcatfix.munitions.BigAPRocketProjectile;
import com.cbcatfix.munitions.BigHERocketProjectile;
import com.cbcatfix.munitions.BigHEATRocketProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

public final class RocketBalance {
    private RocketBalance() {
    }

    public static void configureProjectile(ItemStack rocketStack, AbstractCannonProjectile projectile) {
        if (!(projectile instanceof RocketPayloadAccess payloadAccess)) {
            return;
        }

        ItemContainerContents payload = rocketStack.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY);
        ItemStack warhead = payload.copyOne();
        int payloadCount = warhead.isEmpty() ? 1 : Math.clamp(warhead.getCount(), 1, 3);
        ItemStack fuze = rocketStack.getOrDefault(CBCDataComponents.FUZE, ItemContainerContents.EMPTY).copyOne();
        var state = payloadAccess.cbcatfix$flightState();
        state.propellantCount = rocketStack.getOrDefault(RocketComponents.PROPELLANT.get(), 0);
        payloadAccess.cbcatfix$flightState().controlModule = RocketControlModule.installed(rocketStack);
        payloadAccess.cbcatfix$flightState().activeRadarEquipped = payloadAccess.cbcatfix$flightState().controlModule.is(
            com.cbcatfix.munitions.CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
        boolean armorPiercing = isArmorPiercing(warhead);
        payloadAccess.cbcatfix$configurePayload(payloadCount, fuze, armorPiercing);

        payloadAccess.cbcatfix$configureFlight(maxSpeed(rocketStack));
        payloadAccess.cbcatfix$configureDurability(maximumDurability(rocketStack));

        Motor motor = motor(rocketStack);
        int fuel = motor.fuelTicks();
        payloadAccess.cbcatfix$setPoweredFlightTicks(fuel);
        if (projectile instanceof com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocket<?> smallRocket) {
            smallRocket.setFuel(Math.min(fuel, 127));
        } else if (projectile instanceof com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket<?> mediumRocket) {
            mediumRocket.setFuel(Math.min(fuel, 127));
        }

        // Keep CBC impact mass and steering inertia separate from loadout weight.
        float legacyScale = legacyPayloadScale(payloadCount);
        projectile.setProjectileMass(projectile.getProjectileMass() * legacyScale);
        state.launchMass = projectile.getProjectileMass();
        state.motorMassScale = motor.massScale();
        state.loadoutMass = motor.loadoutMass();
        AbstractCannonProjectileAccess damageAccess = (AbstractCannonProjectileAccess) projectile;
        damageAccess.cbcatfix$setDamage(damageAccess.cbcatfix$getDamage() * payloadScale(payloadAccess)
            * CbcatFixConfig.value(CbcatFixConfig.ROCKET_DAMAGE_MULTIPLIER).floatValue());
    }

    record Motor(int fuelTicks, double massScale, double loadoutMass) {}

    /** Resolve the same motor for a stored round and for a newly spawned projectile. */
    static Motor motor(ItemStack stack) {
        if (stack.getOrDefault(RocketComponents.PROPELLANT.get(), 0) > 0) {
            var loadout = RocketLoadout.of(stack);
            return new Motor(loadout.fuelTicks(), loadout.responseMultiplier(), loadout.mass());
        }
        int charges = stack.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY).copyOne().getCount();
        return new Motor(RocketStackFactory.getFuelTicks(stack), legacyPayloadScale(charges),
            RocketLoadout.launchMass(tierForRocketItem(stack.getItem()), charges, 0));
    }

    public static float payloadScale(RocketPayloadAccess rocket) {
        return payloadScale(rocket.cbcatfix$getPayloadCount(), rocket.cbcatfix$flightState().propellantCount > 0);
    }

    public static float payloadScale(int payloadCount, boolean configured) {
        if (!configured) return legacyPayloadScale(payloadCount);
        if (payloadCount >= 3) return 2.25f;
        return payloadCount == 2 ? 1.75f : 1.0f;
    }

    static float legacyPayloadScale(int payloadCount) {
        return payloadCount > 1 ? CbcatFixConfig.value(CbcatFixConfig.DOUBLE_PAYLOAD_MULTIPLIER).floatValue() : 1.0f;
    }

    public static float maximumDurability(ItemStack stack) {
        return Math.max(1.0f, maximumDurability(tierForRocketItem(stack.getItem())) * (RocketStackFactory.isLightweight(stack)
            ? CbcatFixConfig.value(CbcatFixConfig.LIGHTWEIGHT_DURABILITY_MULTIPLIER).floatValue() : 1.0f));
    }

    public static double responseTicks(Tier tier) {
        return switch (tier) {
            case SMALL -> com.cbcatfix.balance.BalanceDefaults.SMALL_RESPONSE_TICKS;
            case MEDIUM -> com.cbcatfix.balance.BalanceDefaults.MEDIUM_RESPONSE_TICKS;
            case BIG -> com.cbcatfix.balance.BalanceDefaults.BIG_RESPONSE_TICKS;
        };
    }

    public static double launcherRate(Tier tier, int lanes) {
        double base = switch (tier) {
            case SMALL -> com.cbcatfix.balance.BalanceDefaults.SMALL_FIRE_RATE;
            case MEDIUM -> com.cbcatfix.balance.BalanceDefaults.MEDIUM_FIRE_RATE;
            case BIG -> com.cbcatfix.balance.BalanceDefaults.BIG_FIRE_RATE;
        };
        return base * CbcatFixConfig.value(CbcatFixConfig.LAUNCHER_FIRE_RATE_MULTIPLIER)
            * (1 + CbcatFixConfig.value(CbcatFixConfig.MULTI_LAUNCHER_BONUS) * Math.max(0, lanes - 1));
    }

    /** Native CBCAT spread reduction, shared by firing and launcher tooltips. */
    public static float launcherSpreadFactor(Tier tier) {
        return tier == Tier.SMALL ? 0.825f : 0.9f;
    }

    public static double maxSpeed(ItemStack stack) {
        return maxSpeed(tierForRocketItem(stack.getItem()));
    }

    public static double maxSpeed(Tier tier) {
        return CbcatFixConfig.settings(tier).maxSpeed();
    }

    public static int fullFlightTicks(Tier tier) {
        return CbcatFixConfig.settings(tier).poweredFlightTicks();
    }

    public static float maximumDurability(Tier tier) {
        return CbcatFixConfig.settings(tier).maximumDurability();
    }

    public static boolean isArmorPiercing(ItemStack warhead) {
        return warhead.is(rbasamoyai.createbigcannons.index.CBCItems.AP_AUTOCANNON_ROUND.get())
            || warhead.is(com.dsvv.cbcat.registry.ItemRegister.HA_AP_ITEM.get())
            || warhead.is(rbasamoyai.createbigcannons.index.CBCBlocks.AP_SHOT.asItem());
    }

    public static Tier tierForProjectile(AbstractCannonProjectile projectile) {
        if (projectile instanceof com.cbcatfix.munitions.BigClusterRocketProjectile
            || projectile instanceof com.cbcatfix.munitions.BigFlakRocketProjectile
            || projectile instanceof BigAPRocketProjectile
            || projectile instanceof BigHERocketProjectile
            || projectile instanceof BigHEATRocketProjectile) {
            return Tier.BIG;
        }
        if (projectile instanceof com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket<?>) {
            return Tier.MEDIUM;
        }
        return Tier.SMALL;
    }

    public static Tier tierForRocketItem(Item item) {
        if (item instanceof com.cbcatfix.munitions.BigClusterRocketItem
            || item instanceof com.cbcatfix.munitions.BigFlakRocketItem
            || item instanceof com.cbcatfix.munitions.BigAPRocketItem
            || item instanceof com.cbcatfix.munitions.BigHERocketItem
            || item instanceof com.cbcatfix.munitions.BigHEATRocketItem) {
            return Tier.BIG;
        }
        if (item instanceof com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocketItem) {
            return Tier.SMALL;
        }
        return Tier.MEDIUM;
    }

    public enum Tier {
        SMALL,
        MEDIUM,
        BIG;

        private static final Tier[] STORED_ORDER = values();

        static Tier fromStoredIndex(int index) {
            return STORED_ORDER[Math.clamp(index, 0, STORED_ORDER.length - 1)];
        }
    }
}
