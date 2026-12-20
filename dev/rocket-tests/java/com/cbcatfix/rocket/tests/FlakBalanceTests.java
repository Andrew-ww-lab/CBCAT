package com.cbcatfix.rocket.tests;

import com.cbcatfix.mixin.RocketDetonationInvoker;
import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.munitions.FlakCaliber;
import com.cbcatfix.munitions.FlakFragmentBurst;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketProjectileFactory;
import com.dsvv.cbcat.registry.ItemRegister;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;

import java.util.List;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class FlakBalanceTests {
    @GameTest(template = "rocket_empty", batch = "flak_balance")
    public static void threeChargeBursts(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(5, 32, 3)).getCenter();
        for (var caliber : FlakCaliber.values()) {
            var stack = new ItemStack(switch (caliber) {
                case SMALL -> ItemRegister.FLAK_ROCKET_ITEM.get();
                case MEDIUM -> CbcatFixMunitions.MEDIUM_FLAK_ROCKET_ITEM.get();
                case LARGE -> CbcatFixMunitions.BIG_FLAK_ROCKET_ITEM.get();
            });
            var charge = new ItemStack(switch (caliber) {
                case SMALL -> CBCItems.FLAK_AUTOCANNON_ROUND.get();
                case MEDIUM -> CbcatFixMunitions.HEAVY_FLAK_ITEM.get();
                case LARGE -> CbcatFixMunitions.FLAK_SHELL_ITEM.get();
            }, 3);
            stack.set(CBCDataComponents.PROJECTILE, ItemContainerContents.fromItems(List.of(charge)));
            stack.set(RocketComponents.PROPELLANT.get(), 1);
            var rocket = RocketProjectileFactory.create(stack, level);
            rocket.setPos(center);
            rocket.setDeltaMovement(0, -7, 0);
            var invoker = (RocketDetonationInvoker) rocket;
            invoker.cbcatfix$detonate(center);
            invoker.cbcatfix$detonate(center);
            var all = level.getEntitiesOfClass(FlakFragmentBurst.class, new AABB(center, center).inflate(1));
            helper.assertTrue(all.size() == 1, "Duplicate or missing burst " + caliber);
            var burst = all.getFirst();
            int n = switch (caliber) { case SMALL -> 96; case MEDIUM -> 240; case LARGE -> 600; };
            helper.assertTrue(burst.getCaliber() == caliber && burst.getSubProjectileCount() == n,
                "Third charge did not contribute fragments " + caliber);
            int front = 0, back = 0;
            for (var fragment : burst.getSubProjectiles()) {
                double[] v = fragment.velocity();
                Vec3 velocity = new Vec3(v[0], v[1], v[2]);
                helper.assertTrue(Math.abs(velocity.length() - 18) < 1e-5, "Incorrect speed");
                if (-velocity.normalize().y > Math.cos(Math.toRadians(22))) front++;
                if (v[1] > 0) back++;
            }
            helper.assertTrue(front == Math.round(n * .6) && back == Math.round(n * .1), "Incorrect fragment bands");
            var tag = new CompoundTag();
            burst.saveWithoutId(tag);
            var restored = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
            restored.load(tag);
            helper.assertTrue(restored.getCaliber() == caliber && restored.getMaximumTravelDistance() == caliber.range()
                && restored.getSubProjectileCount() == n, "Saved burst changed " + caliber);
            restored.discard();
            burst.discard();
            rocket.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty", batch = "flak_damage")
    public static void damageAndInvulnerability(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(3, 35, 4)).getCenter();
        for (var caliber : FlakCaliber.values()) {
            double max = switch (caliber) { case SMALL -> 3; case MEDIUM -> 5; case LARGE -> 7; };
            double range = switch (caliber) { case SMALL -> 7; case MEDIUM -> 14; case LARGE -> 26; };
            helper.assertTrue(caliber.damage() == max && caliber.range() == range, "Incorrect defaults " + caliber);
            float near = damage(helper, caliber, origin, 2, 1);
            float far = damage(helper, caliber, origin, range - 1, 1);
            float repeated = damage(helper, caliber, origin, 2, 8);
            helper.assertTrue(near > .9 * max && near <= max && far > 0 && far < near, "Missing falloff " + caliber);
            helper.assertTrue(Math.abs(repeated - near) < .01, "Same-tick fragments ignored hurt cooldown " + caliber);
            helper.assertTrue(damage(helper, caliber, origin, range + 2, 1) == 0, "Out-of-range hit " + caliber);
        }
        helper.succeed();
    }

    private static float damage(GameTestHelper helper, FlakCaliber caliber, Vec3 origin, double distance, int count) {
        var level = helper.getLevel();
        var target = EntityType.ZOMBIE.create(level);
        var burst = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        try {
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);
            target.setPos(origin.add(distance, -.4, 0));
            level.getChunkAt(target.blockPosition());
            level.addFreshEntity(target);
            burst.setCaliber(caliber);
            burst.setPos(origin);
            for (int i = 0; i < count; i++) burst.addSubProjectile(0, 0, 0, 18, 0, 0);
            float before = target.getHealth();
            for (int i = 0; i < 4 && burst.getSubProjectileCount() != 0; i++) burst.tick();
            return before - target.getHealth();
        } finally {
            target.discard();
            burst.discard();
        }
    }
}
