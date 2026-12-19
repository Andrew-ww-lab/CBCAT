package com.cbcatfix.rocket.tests;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.rocket.*;
import com.cbcatfix.rocket.RocketBalance.Tier;
import com.dsvv.cbcat.registry.EntityRegister;
import com.dsvv.cbcat.registry.ItemRegister;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.config.CBCCfgMunitions.GriefState;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile.ImpactResult;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile.ImpactResult.KinematicOutcome;
import rbasamoyai.createbigcannons.munitions.ProjectileContext;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class RocketCollisionTests {
    private static AbstractCannonProjectile heRocket(GameTestHelper helper, Tier tier) {
        return heRocket(helper, tier, ItemStack.EMPTY);
    }

    private static AbstractCannonProjectile heRocket(GameTestHelper helper, Tier tier, ItemStack fuze) {
        ItemStack stack = switch (tier) {
            case SMALL -> ItemRegister.HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18);
            case MEDIUM -> ItemRegister.MEDIUM_HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36);
            case BIG -> new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get());
        };
        stack.set(RocketComponents.PROPELLANT.get(), 1);
        if (!fuze.isEmpty()) stack.set(CBCDataComponents.FUZE, ItemContainerContents.fromItems(List.of(fuze)));
        var rocket = RocketProjectileFactory.create(stack, helper.getLevel());
        helper.assertTrue(rocket != null && RocketBalance.tierForProjectile(rocket) == tier, "Missing HE rocket " + tier);
        var payload = (RocketPayloadAccess) rocket;
        helper.assertTrue(!payload.cbcatfix$isArmorPiercing() && payload.cbcatfix$getPoweredFlightTicks() > 0,
            "Expected a powered HE rocket " + tier);
        // Use the same impact speed for all three sizes.
        rocket.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 3, 3))));
        rocket.setDeltaMovement(new Vec3(3, 0, 0));
        RocketFlightEffects.setForward(rocket, new Vec3(1, 0, 0));
        payload.cbcatfix$configureFlight(3);
        return rocket;
    }

    private static ImpactResult impact(GameTestHelper helper, AbstractCannonProjectile rocket,
                                      net.minecraft.world.level.block.Block block, GriefState grief) {
        BlockPos pos = helper.absolutePos(new BlockPos(5, 3, 3));
        helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
        BlockHitResult hit = new BlockHitResult(new Vec3(pos.getX(), pos.getY() + 0.5, pos.getZ() + 0.5),
            Direction.WEST, pos, false);
        try {
            Class<?> base = rocket instanceof com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocket<?>
                ? com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocket.class
                : com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket.class;
            var method = base.getDeclaredMethod("calculateBlockPenetration", ProjectileContext.class,
                net.minecraft.world.level.block.state.BlockState.class, BlockHitResult.class);
            method.setAccessible(true);
            return (ImpactResult) method.invoke(rocket, new ProjectileContext(rocket, grief), block.defaultBlockState(), hit);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Transformed penetration method failed", exception);
        }
    }

    @GameTest(template = "rocket_empty")
    public static void permeableBlocksAllSizes(GameTestHelper helper) {
        for (var tier : Tier.values()) {
            var rocket = heRocket(helper, tier);
            var payload = (RocketPayloadAccess) rocket;
            float mass = rocket.getProjectileMass();
            float hp = payload.cbcatfix$getDurability();
            var result = impact(helper, rocket, Blocks.OAK_LEAVES, GriefState.ALL_DAMAGE);
            helper.assertTrue(result.kinematics() == KinematicOutcome.PENETRATE && !result.shouldRemove(), "Leaves must pass");
            helper.assertTrue(payload.cbcatfix$getDurability() == hp && rocket.getProjectileMass() == mass, "Leaves must not damage");
            helper.assertTrue(Math.abs(rocket.getDeltaMovement().x - 2.94) < 1e-6, "Leaves must slow by 2%");
            impact(helper, rocket, Blocks.GLASS_PANE, GriefState.ALL_DAMAGE);
            helper.assertTrue(payload.cbcatfix$getDurability() == hp - 1, "Glass costs one hull HP");
            impact(helper, rocket, Blocks.WHITE_WOOL, GriefState.ALL_DAMAGE);
            helper.assertTrue(payload.cbcatfix$getDurability() == hp - 3 && rocket.getProjectileMass() == mass, "Wool costs two hull HP, no penetrator mass");
            helper.assertTrue(!((RocketEngineAccess) rocket).cbcatfix$isEngineDisabled(), "Permeable impacts must preserve engine");
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void removedApRocketsStayUnavailable(GameTestHelper helper) {
        var level = helper.getLevel();
        for (String id : List.of("cbc_at:ap_rocket_item", "cbc_at:medium_ap_rocket_item", "cbcatfix:big_ap_rocket")) {
            var saved = new CompoundTag();
            saved.putString("id", id);
            saved.putInt("count", 1);
            var stack = ItemStack.parseOptional(level.registryAccess(), saved);
            helper.assertTrue(stack.isEmpty(), "Legacy AP stack must be empty " + id);
        }
        for (var type : List.of(EntityRegister.AP_ROCKET.get(), EntityRegister.MEDIUM_AP_ROCKET.get(),
                CbcatFixMunitions.BIG_AP_ROCKET_PROJECTILE.get())) {
            var legacy = type.create(level);
            legacy.setPos(helper.absolutePos(new BlockPos(2, 3, 3)).getCenter());
            helper.assertTrue(!level.addFreshEntity(legacy) && legacy.isRemoved(), "Legacy AP rocket entered the world");
        }
        helper.assertTrue(!new ItemStack(CbcatFixMunitions.BIG_HEAT_ROCKET_ITEM.get()).isEmpty(), "HEAT must stay available");
        helper.assertTrue(!CBCItems.AP_AUTOCANNON_ROUND.asStack().isEmpty(), "Autocannon AP must stay available");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void bigHeStopsAtIron(GameTestHelper helper) {
        var rocket = heRocket(helper, Tier.BIG);
        var payload = (RocketPayloadAccess) rocket;
        float hp = payload.cbcatfix$getDurability();
        var result = impact(helper, rocket, Blocks.IRON_BLOCK, GriefState.ALL_DAMAGE);
        helper.assertTrue(result.kinematics() == KinematicOutcome.STOP, "HE must stop on iron at this speed");
        helper.assertTrue(rocket.getProjectileMass() == 0, "CBC must spend the remaining mass");
        helper.assertTrue(payload.cbcatfix$getDurability() == hp, "Solid impact must not charge extra hull damage");
        helper.assertTrue(((RocketEngineAccess) rocket).cbcatfix$isEngineDisabled(), "Solid impact disables engine");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void damagedHullAndEngineSave(GameTestHelper helper) {
        var rocket = heRocket(helper, Tier.BIG);
        rocket.hurt(helper.getLevel().damageSources().generic(), 10);
        helper.assertTrue(!rocket.isRemoved(), "Partial damage must not detonate HE");
        RocketDamage.disableEngine(rocket);
        CompoundTag save = new CompoundTag();
        rocket.saveWithoutId(save);
        var restored = heRocket(helper, Tier.BIG);
        restored.load(save);
        var payload = (RocketPayloadAccess) restored;
        helper.assertTrue(payload.cbcatfix$getDurability() == 30, "Hull damage survives save");
        helper.assertTrue(((RocketEngineAccess) restored).cbcatfix$isEngineDisabled(), "Engine failure survives save");
        helper.assertTrue(payload.cbcatfix$getPoweredFlightTicks() == 0, "Fuel must not restore engine");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void explosiveHullFailure(GameTestHelper helper) {
        var rocket = heRocket(helper, Tier.BIG);
        rocket.hurt(helper.getLevel().damageSources().generic(), 40);
        helper.assertTrue(rocket.isRemoved(), "Destroyed explosive rocket is removed");
        helper.assertTrue(((com.cbcatfix.mixin.AbstractCannonProjectileAccess) rocket).cbcatfix$isPendingRemoval(), "Destroyed explosive rocket is spent");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void protectedBlocksStaySolid(GameTestHelper helper) {
        var rocket = heRocket(helper, Tier.BIG);
        var result = impact(helper, rocket, Blocks.OAK_LEAVES, GriefState.NO_DAMAGE);
        helper.assertTrue(result.kinematics() == KinematicOutcome.STOP, "No terrain damage must not bypass CBC");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(5, 3, 3))).is(Blocks.OAK_LEAVES),
            "Protected leaves must remain");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void actualTickPassesLeaves(GameTestHelper helper) {
        var rocket = heRocket(helper, Tier.BIG);
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.OAK_LEAVES);
        helper.setBlock(new BlockPos(4, 3, 3), Blocks.OAK_LEAVES);
        float mass = rocket.getProjectileMass();
        rocket.tick();
        helper.assertTrue(rocket.getProjectileMass() == mass, "Actual sweep must preserve mass in leaves");
        helper.assertTrue(!((RocketEngineAccess) rocket).cbcatfix$isEngineDisabled(), "Actual leaf sweep must preserve engine");
        helper.assertTrue(rocket.getDeltaMovement().length() < 3, "Actual sweep slows rocket despite thrust");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(3, 3, 3))).isAir(), "Leaf ray must make progress");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void timedFuzeDetonatesHe(GameTestHelper helper) {
        ItemStack timer = CBCItems.TIMED_FUZE.asStack();
        timer.set(CBCDataComponents.FUZE_TIMER, 1);
        var he = heRocket(helper, Tier.BIG, timer);
        he.tick();
        helper.assertTrue(((com.cbcatfix.mixin.AbstractCannonProjectileAccess) he).cbcatfix$isPendingRemoval(), "HE timer must detonate");
        he.tick();
        helper.assertTrue(he.isRemoved(), "HE timer removes spent rocket");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void explosiveLeavesDoNotTriggerImpactFuze(GameTestHelper helper) {
        var he = heRocket(helper, Tier.BIG, CBCItems.IMPACT_FUZE.asStack());
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.OAK_LEAVES);
        he.tick();
        helper.assertTrue(!((com.cbcatfix.mixin.AbstractCannonProjectileAccess) he).cbcatfix$isPendingRemoval(), "Leaves do not activate contact fuze");
        helper.assertTrue(((RocketPayloadAccess) he).cbcatfix$getDurability() == 40, "Explosive leaves cost no hull HP");
        helper.assertTrue(!((RocketEngineAccess) he).cbcatfix$isEngineDisabled(), "Explosive rocket keeps engine through leaves");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void actualTickIronStopsEngine(GameTestHelper helper) {
        var he = heRocket(helper, Tier.BIG);
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.IRON_BLOCK);
        var behind = new BlockPos(4, 3, 3);
        helper.setBlock(behind, Blocks.IRON_BLOCK);
        he.tick();
        helper.assertTrue(((RocketEngineAccess) he).cbcatfix$isEngineDisabled(), "Actual iron sweep disables engine");
        helper.assertTrue(((RocketPayloadAccess) he).cbcatfix$getPoweredFlightTicks() == 0, "HE must lose thrust");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(behind)).is(Blocks.IRON_BLOCK),
            "HE must leave the second iron block intact");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void legacyHullDamageIsRescaled(GameTestHelper helper) {
        var he = heRocket(helper, Tier.BIG);
        CompoundTag legacy = new CompoundTag();
        he.saveWithoutId(legacy);
        legacy.remove("CbcatFixMechanicsVersion");
        legacy.putFloat("CbcatFixMaximumDurability", 60);
        legacy.putFloat("CbcatFixDurability", 30);
        he.load(legacy);
        helper.assertTrue(((RocketPayloadAccess) he).cbcatfix$getMaximumDurability() == 40, "Legacy maximum uses current HE durability");
        helper.assertTrue(((RocketPayloadAccess) he).cbcatfix$getDurability() == 20, "Legacy damage fraction preserved");
        helper.succeed();
    }
}
