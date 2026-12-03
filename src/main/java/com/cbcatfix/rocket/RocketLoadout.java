package com.cbcatfix.rocket;

import com.cbcatfix.balance.BalanceDefaults;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

/** Minecraft balance values for a configured item, evaluated once at launch for motor response. */
public record RocketLoadout(double mass, int fuelTicks, double responseMultiplier) {
    private static final double PROPELLANT_MASS = 1.0;
    private static final double[] FUEL_DURATION = {0.0, 1.0, 1.35, 1.65, 1.90, 2.10, 2.25, 2.40};

    public static RocketLoadout of(ItemStack stack) {
        var tier = RocketBalance.tierForRocketItem(stack.getItem());
        int charges = stack.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY).copyOne().getCount();
        return of(tier, charges, stack.getOrDefault(RocketComponents.PROPELLANT.get(), 0));
    }

    public static RocketLoadout of(RocketBalance.Tier tier, int chargeCount, int propellantCount) {
        int charges = Math.clamp(chargeCount, RocketStackFactory.MIN_CHARGES, RocketStackFactory.MAX_CHARGES);
        // Existing stacks from 1.2.0.40 can exceed the restored combined crafting limit.
        int propellant = Math.clamp(propellantCount, 0, RocketStackFactory.maxPropellant(tier));
        Masses masses = switch (tier) {
            case SMALL -> new Masses(4, 1.5);
            case MEDIUM -> new Masses(10, 4);
            case BIG -> new Masses(24, 9);
        };
        double mass = masses.body + masses.charge * charges + PROPELLANT_MASS * propellant;
        double relativeMass = mass / (masses.body + masses.charge + PROPELLANT_MASS);
        double enduranceMultiplier = relativeMass > 1.5 ? 0.90 : relativeMass > 1.2 ? 0.95 : 1.0;
        double responseMultiplier = relativeMass > 1.5 ? 1.6 : relativeMass > 1.2 ? 1.25 : 1.0;
        long fuelTicks = Math.round(RocketBalance.fullFlightTicks(tier) * FUEL_DURATION[propellant] * enduranceMultiplier);
        return new RocketLoadout(mass, Math.clamp(fuelTicks, propellant == 0 ? 0 : 1, BalanceDefaults.MAX_FUEL_TICKS),
            responseMultiplier);
    }

    private record Masses(double body, double charge) {}
}
