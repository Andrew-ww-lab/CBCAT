package com.cbcatfix.audit;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.munitions.ClusterPayload;
import com.cbcatfix.crafting.RocketCraftingLayout;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketLoadout;
import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketProjectileFactory;
import com.cbcatfix.rocket.RocketStackFactory;
import com.dsvv.cbcat.registry.DataComponentRegistry;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import org.apache.commons.lang3.tuple.Pair;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Exercises Create's real grouped-grid crafting for every supported fill and family. */
final class ConfiguredRocketChecks {
    static int run(ServerLevel level) throws Exception {
        checkBalance();
        var gridField = RecipeGridHandler.GroupedItems.class.getDeclaredField("grid");
        gridField.setAccessible(true);
        int families = 0;
        int cases = 0;
        for (var holder : level.getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof MechanicalCraftingRecipe recipe)) continue;
            ItemStack result = recipe.getResultItem(level.registryAccess());
            if (!result.has(RocketComponents.PROPELLANT.get())) continue;
            families++;
            var payload = result.get(CBCDataComponents.PROJECTILE).copyOne();
            var clusters = ClusterPayload.isAssembly(payload) ? ClusterPayload.catalogShells().stream()
                .filter(ClusterPayload::isAssembly).toList() : List.<ItemStack>of();
            int capacity = RocketStackFactory.capacity(RocketBalance.tierForRocketItem(result.getItem()));
            for (ItemStack charge : clusters.isEmpty() ? List.of(payload) : clusters) {
                var layout = RocketCraftingLayout.of(recipe, charge);
                require(layout != null, "required interior corners");
                var frame = new ArrayList<ItemStack>();
                var neutralSlots = new ArrayList<Integer>();
                int exteriorSlot = -1;
                for (var slot : recipe.getIngredients()) {
                    if (slot.isEmpty()) {
                        if (layout.contains(frame.size())) neutralSlots.add(frame.size());
                        else exteriorSlot = frame.size();
                    }
                    frame.add(slot.isEmpty() ? ItemStack.EMPTY
                        : slot.test(charge) ? charge.copy() : slot.getItems()[0].copyWithCount(1));
                }
                require(neutralSlots.size() == capacity - 2 && exteriorSlot >= 0, "exact compartment capacity");
                int chargeSlot = frame.indexOf(frame.stream().filter(stack -> ItemStack.isSameItem(stack, charge)).findFirst().orElseThrow());
                var fuel = CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get().getDefaultInstance();
                int fuelSlot = frame.indexOf(frame.stream().filter(stack -> ItemStack.isSameItem(stack, fuel)).findFirst().orElseThrow());
                for (int charges = 0; charges <= RocketStackFactory.MAX_CHARGES + 1; charges++) {
                    for (int propellant = 0; propellant <= capacity; propellant++) {
                        var slots = new ArrayList<>(frame);
                        if (charges == 0) slots.set(chargeSlot, ItemStack.EMPTY);
                        if (propellant == 0) slots.set(fuelSlot, ItemStack.EMPTY);
                        int remainingCharges = Math.max(0, charges - 1);
                        int remainingFuel = Math.max(0, propellant - 1);
                        for (int i : neutralSlots) {
                            if (remainingCharges > 0) {
                                slots.set(i, charge.copy());
                                remainingCharges--;
                            } else if (remainingFuel > 0) {
                                slots.set(i, fuel.copy());
                                remainingFuel--;
                            }
                        }
                        if (remainingCharges > 0 || remainingFuel > 0) continue;
                        boolean valid = charges >= RocketStackFactory.MIN_CHARGES && charges <= RocketStackFactory.MAX_CHARGES
                            && propellant >= RocketStackFactory.MIN_PROPELLANT && charges + propellant <= capacity;
                        String label = holder.id() + " charges=" + charges + " propellant=" + propellant;
                        var output = craft(level, recipe, slots, gridField);
                        // Create can fall back to unrelated crafting recipes for configurations with missing inputs.
                        require(valid == isConfigured(output), "Create matches " + label + " output=" + output);
                        if (valid) {
                            require(output.is(result.getItem()) && output.getCount() == 1, "one output " + label);
                            var stored = output.get(CBCDataComponents.PROJECTILE).copyOne();
                            require(ItemStack.isSameItem(stored, charge) && stored.getCount() == charges, "stored charges " + label);
                            require(output.get(RocketComponents.PROPELLANT.get()) == propellant, "stored propellant " + label);
                            var input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), slots);
                            require(recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty), "no remainders " + label);
                            var reloaded = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) output.save(level.registryAccess()));
                            require(ItemStack.matches(output, reloaded), "output round trip " + label);
                            var rocket = RocketProjectileFactory.create(reloaded, level);
                            var flight = (RocketPayloadAccess) rocket;
                            var loadout = RocketLoadout.of(reloaded);
                            require(flight.cbcatfix$getPoweredFlightTicks() == loadout.fuelTicks(), "configured burn " + label);
                            require(flight.cbcatfix$flightState().motorMassScale == loadout.responseMultiplier(), "configured response " + label);
                            float power = charges == 3 ? 2.25f : charges == 2 ? 1.75f : 1.0f;
                            require(RocketBalance.payloadScale(flight) == power, "charge power " + label);
                            rocket.load(rocket.saveWithoutId(new CompoundTag()));
                            require(flight.cbcatfix$getPoweredFlightTicks() == loadout.fuelTicks()
                                && flight.cbcatfix$flightState().motorMassScale == loadout.responseMultiplier()
                                && RocketBalance.payloadScale(flight) == power, "saved flight preserves balance " + label);
                        }
                        cases++;
                    }
                }
                var invalid = new ArrayList<>(frame);
                invalid.set(neutralSlots.getFirst(), Items.DIRT.getDefaultInstance());
                require(!isConfigured(craft(level, recipe, invalid, gridField)), "reject unexpected optional input");
                invalid = new ArrayList<>(frame);
                invalid.set(exteriorSlot, fuel.copy());
                require(!isConfigured(craft(level, recipe, invalid, gridField)), "reject fuel outside the compartment");
                invalid.set(exteriorSlot, charge.copy());
                require(!isConfigured(craft(level, recipe, invalid, gridField)), "reject charge outside the compartment");
                var swappedRequired = new ArrayList<>(frame);
                Collections.swap(swappedRequired, fuelSlot, chargeSlot);
                require(!isConfigured(craft(level, recipe, swappedRequired, gridField)), "required fuel and charge stay in place");
                var neutral = new ArrayList<>(frame);
                int firstNeutral = neutralSlots.get(0);
                neutral.set(firstNeutral, fuel.copy());
                int secondNeutral = neutralSlots.get(1);
                neutral.set(secondNeutral, charge.copy());
                var firstArrangement = craft(level, recipe, neutral, gridField);
                Collections.swap(neutral, firstNeutral, secondNeutral);
                var secondArrangement = craft(level, recipe, neutral, gridField);
                require(isConfigured(firstArrangement) && isConfigured(secondArrangement)
                    && ItemStack.matches(firstArrangement, secondArrangement), "neutral cells accept either input");
                cases += 6;
                if (!clusters.isEmpty()) {
                    var changed = charge.copy();
                    var fuzes = new ArrayList<>(changed.get(DataComponentRegistry.CLUSTER_FUZES).stream().toList());
                    var timed = CBCItems.TIMED_FUZE.asStack();
                    timed.set(CBCDataComponents.FUZE_TIMER, 73);
                    fuzes.set(3, timed);
                    changed.set(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.fromItems(fuzes));
                    int extraSlot = neutralSlots.getFirst();
                    var mixedFuzes = new ArrayList<>(frame);
                    mixedFuzes.set(extraSlot, changed);
                    var output = craft(level, recipe, mixedFuzes, gridField);
                    require(output != null && !output.isEmpty(), "different secondary fuzes accepted");
                    int expectedSlot = extraSlot < chargeSlot ? 3 : ClusterPayload.SUBMUNITION_COUNT + 3;
                    var stored = output.get(CBCDataComponents.PROJECTILE).copyOne().get(DataComponentRegistry.CLUSTER_FUZES).stream().toList();
                    require(ItemStack.matches(stored.get(expectedSlot), timed), "secondary fuze stays in its own charge");
                    var otherType = clusters.stream().filter(stack -> !stack.get(DataComponentRegistry.CLUSTER_PROJECTILE)
                        .equals(charge.get(DataComponentRegistry.CLUSTER_PROJECTILE))).findFirst().orElseThrow();
                    mixedFuzes.set(extraSlot, otherType);
                    require(!isConfigured(craft(level, recipe, mixedFuzes, gridField)), "different cluster types rejected");
                    cases += 2;
                }
            }
        }
        require(families == 12, "all twelve active families");
        System.out.println("CONFIGURED ROCKET CRAFTING PASSED: " + families + " families, " + cases + " configurations");
        return cases;
    }

    private static void checkBalance() {
        var small = RocketLoadout.of(RocketBalance.Tier.SMALL, 1, 1);
        var medium = RocketLoadout.of(RocketBalance.Tier.MEDIUM, 2, 3);
        var big = RocketLoadout.of(RocketBalance.Tier.BIG, 3, 7);
        require(small.mass() == 6.5 && small.responseMultiplier() == 1.0
            && small.fuelTicks() == RocketBalance.fullFlightTicks(RocketBalance.Tier.SMALL), "small baseline loadout");
        require(medium.mass() == 21 && medium.responseMultiplier() == 1.25
            && medium.fuelTicks() == expectedDuration(RocketBalance.Tier.MEDIUM, 1.65 * 0.95), "medium 2+3 loadout");
        require(big.mass() == 58 && big.responseMultiplier() == 1.6
            && big.fuelTicks() == expectedDuration(RocketBalance.Tier.BIG, 2.40 * 0.90), "existing 1.2.0.40 loadout keeps its fuel");
    }

    private static int expectedDuration(RocketBalance.Tier tier, double multiplier) {
        return Math.clamp(Math.round(RocketBalance.fullFlightTicks(tier) * multiplier),
            1, com.cbcatfix.balance.BalanceDefaults.MAX_FUEL_TICKS);
    }

    @SuppressWarnings("unchecked")
    private static ItemStack craft(ServerLevel level, MechanicalCraftingRecipe recipe, List<ItemStack> slots,
                                   java.lang.reflect.Field gridField) throws IllegalAccessException {
        var grouped = new RecipeGridHandler.GroupedItems();
        var grid = (Map<Pair<Integer, Integer>, ItemStack>) gridField.get(grouped);
        for (int i = 0; i < slots.size(); i++) {
            grid.put(Pair.of(i % recipe.getWidth(), -(i / recipe.getWidth())), slots.get(i));
        }
        return RecipeGridHandler.tryToApplyRecipe(level, grouped);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static boolean isConfigured(ItemStack stack) {
        return stack != null && stack.has(RocketComponents.PROPELLANT.get());
    }
}
