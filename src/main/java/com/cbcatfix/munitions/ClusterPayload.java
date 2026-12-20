package com.cbcatfix.munitions;

import com.cbcatfix.rocket.RocketStackFactory;
import com.dsvv.cbcat.registry.DataComponentRegistry;
import com.dsvv.cbcat.registry.ExtraDataRegister;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import java.util.ArrayList;

/** Only CBCAT's payload components; Create still matches and consumes the recipe. */
public final class ClusterPayload {
    public static final int SUBMUNITION_COUNT = com.cbcatfix.balance.BalanceDefaults.CLUSTER_RECIPE_COUNT;
    public static final String FLAK = "tooltip.cbcatfix.cluster.flak";
    private static final java.util.List<String> ACTIVE_TYPES = java.util.List.of(
        "tooltip.cbc_at.ha_he", "tooltip.cbc_at.ha_hef", FLAK, "tooltip.cbc_at.ha_smoke");

    private static final java.util.Map<String, java.util.function.Supplier<ClusterShellItem>> SHELLS = new java.util.LinkedHashMap<>();

    static void registerItems() {
        for (String type : ACTIVE_TYPES) {
            String suffix = type.substring(type.lastIndexOf('.') + 1).replace("ha_", "");
            SHELLS.put(type, CbcatFixMunitions.ITEMS.register("cluster_" + suffix + "_shell", () -> new ClusterShellItem(type)));
        }
    }

    public static ItemStack identify(ItemStack stack) {
        if (!stack.is(com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.asItem())) return stack;
        var shell = SHELLS.get(stack.get(DataComponentRegistry.CLUSTER_PROJECTILE));
        if (shell == null) return stack;
        return stack.transmuteCopy(shell.get(), stack.getCount());
    }

    public static com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractFuzedHeavyAutocannonProjectileItem part(String type) {
        if (FLAK.equals(type)) return CbcatFixMunitions.HEAVY_FLAK_ITEM.get();
        var nativePart = ExtraDataRegister.clusterParts(type);
        return nativePart == null ? null : nativePart.get();
    }

    private ClusterPayload() {}

    public static java.util.List<ItemStack> creativeVariants(ItemStack rocket) {
        if (!(rocket.getItem() instanceof BigClusterRocketItem)) return java.util.List.of(rocket);
        var variants = new ArrayList<ItemStack>();
        for (String type : ACTIVE_TYPES) {
            if (part(type) == null) continue;
            var copy = rocket.copy();
            var payload = copy.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY).copyOne();
            payload.set(DataComponentRegistry.CLUSTER_PROJECTILE, type);
            payload.set(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.fromItems(java.util.Collections.nCopies(SUBMUNITION_COUNT,
                new ItemStack(rbasamoyai.createbigcannons.index.CBCItems.IMPACT_FUZE.get()))));
            copy.set(CBCDataComponents.PROJECTILE, ItemContainerContents.fromItems(java.util.List.of(identify(payload))));
            variants.add(copy);
        }
        return variants;
    }

    public static java.util.List<ItemStack> catalogShells() {
        var result = new ArrayList<ItemStack>();
        for (String type : ACTIVE_TYPES) {
            var stack = SHELLS.get(type).get().getDefaultInstance();
            stack.set(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.fromItems(java.util.Collections.nCopies(SUBMUNITION_COUNT,
                new ItemStack(rbasamoyai.createbigcannons.index.CBCItems.IMPACT_FUZE.get()))));
            result.add(stack);
            result.add(com.cbcatfix.munitions.loading.ShellLoading.withMode(stack, "charged"));
            result.add(com.cbcatfix.munitions.loading.ShellLoading.withMode(stack, "caseless"));
        }
        return result;
    }

    public static boolean isAssembly(ItemStack result) {
        return result.getItem() instanceof ClusterShellItem || result.is(com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.asItem());
    }

    public static ItemStack assemble(CraftingInput input, ItemStack result) {
        String type = result.get(DataComponentRegistry.CLUSTER_PROJECTILE);
        if (type == null) return ItemStack.EMPTY;
        var item = part(type);
        if (item == null) return ItemStack.EMPTY;
        var plain = item.getDefaultInstance();
        plain.remove(CBCDataComponents.FUZE);
        var fuzes = new ArrayList<ItemStack>(SUBMUNITION_COUNT);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty() || stack.getItem() != item) continue;
            ItemStack fuze = stack.getOrDefault(CBCDataComponents.FUZE, ItemContainerContents.EMPTY).copyOne();
            if (fuze.isEmpty()) return ItemStack.EMPTY;
            if (FLAK.equals(type)) {
                // The CBCAT cluster stores one payload type and eight fuze stacks.
                // Reject additions that the saved shell cannot represent.
                var withoutFuze = stack.copyWithCount(1);
                withoutFuze.remove(CBCDataComponents.FUZE);
                if (!ItemStack.isSameItemSameComponents(withoutFuze, plain)) return ItemStack.EMPTY;
            }
            fuzes.add(fuze);
        }
        if (fuzes.size() != SUBMUNITION_COUNT) return ItemStack.EMPTY;
        result.set(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.fromItems(fuzes));
        return result;
    }

    static ItemStack[] rocketFuzes(ItemContainerContents saved, int charges) {
        int count = Math.clamp(charges, RocketStackFactory.MIN_CHARGES, RocketStackFactory.MAX_CHARGES);
        // Keep the crafter's slot order, including empty slots. Older rockets may store a single set.
        return normalizeFuzes(saved.stream().toArray(ItemStack[]::new), count * SUBMUNITION_COUNT);
    }

    public static ItemStack[] normalizeFuzes(ItemStack[] previous) {
        return normalizeFuzes(previous, SUBMUNITION_COUNT);
    }

    private static ItemStack[] normalizeFuzes(ItemStack[] previous, int count) {
        if (previous.length == count) return previous;
        var fuzes = new ItemStack[count];
        for (int slot = 0; slot < fuzes.length; slot++) {
            fuzes[slot] = previous.length == 0 ? ItemStack.EMPTY : previous[slot % previous.length].copy();
        }
        return fuzes;
    }
}
