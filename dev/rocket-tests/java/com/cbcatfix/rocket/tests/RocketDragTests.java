package com.cbcatfix.rocket.tests;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.rocket.RocketBalance.Tier;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketFlightEffects;
import com.cbcatfix.rocket.RocketLoadout;
import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketProjectileFactory;
import com.cbcatfix.rocket.RocketStackFactory;
import com.dsvv.cbcat.registry.ItemRegister;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.index.CBCBlocks;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class RocketDragTests {
    private static ItemStack round(Tier tier, int charges, int propellant) {
        var item = switch (tier) {
            case SMALL -> ItemRegister.HE_ROCKET_ITEM.get();
            case MEDIUM -> ItemRegister.MEDIUM_HE_ROCKET_ITEM.get();
            case BIG -> CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get();
        };
        var charge = switch (tier) {
            case SMALL -> ItemRegister.HE_ITEM.get();
            case MEDIUM -> ItemRegister.HA_HE_ITEM.get();
            case BIG -> CBCBlocks.HE_SHELL.asItem();
        };
        var stack = new ItemStack(item);
        stack.set(CBCDataComponents.PROJECTILE, ItemContainerContents.fromItems(List.of(new ItemStack(charge, charges))));
        stack.set(RocketComponents.PROPELLANT.get(), propellant);
        return stack;
    }

    // With one block/tick of horizontal velocity, the first unpowered tick isolates drag and gravity.
    private static double measure(GameTestHelper helper, AbstractCannonProjectile rocket) {
        var direction = new Vec3(1, 0, 0);
        rocket.setPos(helper.absolutePos(new BlockPos(2, 3, 3)).getCenter());
        rocket.setDeltaMovement(direction);
        RocketFlightEffects.setForward(rocket, direction);
        ((RocketPayloadAccess) rocket).cbcatfix$setPoweredFlightTicks(0);
        rocket.tick();
        helper.assertTrue(Math.abs(rocket.getDeltaMovement().y + 0.04) < 1e-8, "Unexpected gravity " + rocket);
        return 1.0 - rocket.getDeltaMovement().x;
    }

    @GameTest(template = "rocket_empty")
    public static void dragFollowsLaunchMass(GameTestHelper helper) {
        for (var tier : Tier.values()) {
            double sizeFactor = switch (tier) {
                case SMALL -> 0.95;
                case MEDIUM -> 1.0;
                case BIG -> 1.05;
            };
            for (int charges = 1; charges <= RocketStackFactory.MAX_CHARGES; charges++) {
                for (int fuel = 1; fuel + charges <= RocketStackFactory.capacity(tier); fuel++) {
                    var stack = round(tier, charges, fuel);
                    var rocket = RocketProjectileFactory.create(stack, helper.getLevel());
                    double mass = RocketLoadout.of(stack).mass();
                    double drag = measure(helper, rocket);
                    helper.assertTrue(Math.abs(drag * mass - 0.225 * sizeFactor) < 1e-8,
                        "Wrong drag for " + tier + " charges=" + charges + " propellant=" + fuel);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void dragSurvivesReloadAndTracking(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var tier : Tier.values()) {
            var stack = round(tier, 3, RocketStackFactory.capacity(tier) - 3);
            var rocket = RocketProjectileFactory.create(stack, level);
            rocket.setProjectileMass(0.5f);
            ((RocketPayloadAccess) rocket).cbcatfix$setPoweredFlightTicks(0);
            var restored = (AbstractCannonProjectile) rocket.getType().create(level);
            restored.load(rocket.saveWithoutId(new CompoundTag()));
            var tracked = (AbstractCannonProjectile) rocket.getType().create(level);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            try {
                restored.writeSpawnData(buffer);
                tracked.readSpawnData(buffer);
                helper.assertTrue(!buffer.isReadable(), "Unexpected spawn bytes " + tier);
            } finally {
                buffer.release();
            }
            double expected = measure(helper, RocketProjectileFactory.create(stack, level));
            for (var copy : List.of(rocket, restored, tracked)) {
                helper.assertTrue(Math.abs(measure(helper, copy) - expected) < 1e-8, "Lost launch mass " + tier);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void legacyDragRetainsChargeCount(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var tier : Tier.values()) {
            var stack = round(tier, 2, 1);
            var legacy = RocketStackFactory.create(stack.getItem(), stack.get(CBCDataComponents.PROJECTILE).copyOne().getItem(), 2, 10);
            var rocket = RocketProjectileFactory.create(legacy, level);
            var restored = (AbstractCannonProjectile) rocket.getType().create(level);
            restored.load(rocket.saveWithoutId(new CompoundTag()));
            double expected = measure(helper, RocketProjectileFactory.create(stack, level));
            for (var copy : List.of(rocket, restored)) {
                helper.assertTrue(((RocketPayloadAccess) copy).cbcatfix$getPoweredFlightTicks() == 10, "Legacy fuel " + tier);
                helper.assertTrue(Math.abs(measure(helper, copy) - expected) < 1e-8, "Legacy drag " + tier);
            }
        }
        helper.succeed();
    }
}
