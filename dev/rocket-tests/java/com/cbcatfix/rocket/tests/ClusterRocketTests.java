package com.cbcatfix.rocket.tests;

import com.cbcatfix.mixin.RocketDetonationInvoker;
import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.munitions.ClusterPayload;
import com.cbcatfix.rocket.RocketProjectileFactory;
import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractFuzedHeavyAutocannonProjectile;
import com.dsvv.cbcat.registry.DataComponentRegistry;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInput;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class ClusterRocketTests {
    @GameTest(template = "rocket_empty", batch = "cluster_release")
    public static void releaseAfterReload(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(7, 55, 4)).getCenter();
        var area = new AABB(origin, origin).inflate(2);
        for (String type : List.of("he", "hef", "flak", "smoke")) {
            for (int charges = 1; charges <= 3; charges++) {
                var stack = assemble(level, type, charges);
                var original = RocketProjectileFactory.create(stack, level);
                original.setPos(origin);
                original.setDeltaMovement(0, 1, 0);
                var tag = new CompoundTag();
                original.saveWithoutId(tag);
                original.discard();
                var restored = CbcatFixMunitions.BIG_CLUSTER_ROCKET_PROJECTILE.get().create(level);
                restored.load(tag);
                var detonation = (RocketDetonationInvoker) restored;
                detonation.cbcatfix$detonate(origin);
                detonation.cbcatfix$detonate(origin);
                var parts = level.getEntitiesOfClass(AbstractFuzedHeavyAutocannonProjectile.class, area);
                try {
                    String label = type + " x" + charges;
                    helper.assertTrue(parts.size() == charges * 8, label + " incorrect release count " + parts.size());
                    parts.sort(Comparator.comparingInt(Entity::getId));
                    for (int i = 0; i < parts.size(); i++) {
                        var fuze = parts.get(i).getFuze();
                        helper.assertTrue(fuze.is(CBCItems.TIMED_FUZE.get())
                            && fuze.getOrDefault(CBCDataComponents.FUZE_TIMER, -1) == 20 + i, label + " lost fuze " + i);
                    }
                } finally {
                    parts.forEach(Entity::discard);
                    restored.discard();
                }
            }
        }
        helper.succeed();
    }

    private static ItemStack assemble(ServerLevel level, String type, int charges) throws Exception {
        var id = ResourceLocation.parse("cbcatfix:mechanical_crafting/rockets/big_cluster_rocket");
        var recipe = (MechanicalCraftingRecipe) level.getRecipeManager().byKey(id).orElseThrow().value();
        var shell = BuiltInRegistries.ITEM.get(ResourceLocation.parse("cbcatfix:cluster_" + type + "_shell"));
        var slots = new ArrayList<ItemStack>();
        int last = -1;
        for (var ingredient : recipe.getIngredients()) {
            if (ingredient.test(shell.getDefaultInstance())) last = slots.size();
            slots.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copyWithCount(1));
        }
        for (int i = 0; i < charges; i++) {
            var part = shell.getDefaultInstance();
            var fuzes = new ArrayList<ItemStack>();
            for (int j = 0; j < ClusterPayload.SUBMUNITION_COUNT; j++) {
                var fuze = CBCItems.TIMED_FUZE.get().getDefaultInstance();
                fuze.set(CBCDataComponents.FUZE_TIMER, 20 + i * 8 + j);
                fuzes.add(fuze);
            }
            part.set(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.fromItems(fuzes));
            slots.set(last - charges + 1 + i, part);
        }
        var ctor = MechanicalCraftingInput.class.getDeclaredConstructor(int.class, int.class, List.class);
        ctor.setAccessible(true);
        var grid = ctor.newInstance(recipe.getWidth(), recipe.getHeight(), slots);
        if (!recipe.matches(grid, level)) throw new AssertionError("Rejected cluster recipe " + type + " x" + charges);
        var result = recipe.assemble(grid, level.registryAccess());
        return ItemStack.parseOptional(level.registryAccess(), (CompoundTag) result.save(level.registryAccess()));
    }
}
