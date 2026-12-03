package com.cbcatfix.munitions;

import com.cbcatfix.CbcatFix;
import com.cbcatfix.rocket.LauncherModules;
import com.cbcatfix.rocket.LegacySmallLaunchers;
import com.cbcatfix.rocket.RocketComponents;

import com.dsvv.cbcat.cannon.medium_rocketpod.MediumRocketPodBlock;
import com.dsvv.cbcat.cannon.rocketpod.RocketPodBlock;
import com.dsvv.cbcat.registry.BlockRegister;
import com.dsvv.cbcat.registry.ItemRegister;
import com.dsvv.cbcat.registry.TabRegister;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import rbasamoyai.createbigcannons.index.CBCBlocks;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;

/** Builds the CBCAT creative catalog after native and add-on entries are available. */
public final class AmmunitionCatalog {
    private AmmunitionCatalog() {}

    public static void populate(BuildCreativeModeTabContentsEvent event) {
        Stream.concat(event.getParentEntries().stream(), event.getSearchEntries().stream())
            .filter(LegacySmallLaunchers::isLegacy).distinct().toList()
            .forEach(stack -> event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
        if (event.getTab() != TabRegister.SIMPLE_TAB.get()) return;
        var vis = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        var ordered = new ArrayList<ItemStack>();
        // Preserve native unrelated entries and third-party contributions in their existing order.
        var launchers = event.getParentEntries().stream().filter(AmmunitionCatalog::isLauncherStack)
            .filter(stack -> ItemStack.isSameItemSameComponents(stack, stack.getItem().getDefaultInstance()))
            .filter(stack -> !CbcatFix.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace()))
            .sorted(Comparator.<ItemStack>comparingInt(stack ->
                ((BlockItem) stack.getItem()).getBlock() instanceof RocketPodBlock ? 0 : 1)
                .thenComparing(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("_breech"))
                .thenComparing(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())).toList();
        ordered.addAll(launchers);
        ordered.add(CbcatFixMunitions.MEDIUM_ROCKET_POD_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.MEDIUM_ROCKET_POD_BREECH_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.LARGE_ROCKET_POD_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.LARGE_ROCKET_POD_BREECH_ITEM.get().getDefaultInstance());
        for (var casting : LauncherModules.POD_CASTINGS) {
            ordered.add(new ItemStack(casting.mould().get()));
            ordered.add(new ItemStack(casting.blank().get()));
        }
        ordered.add(CbcatFixMunitions.ROCKET_PROPELLANT_MIXTURE.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get().getDefaultInstance());
        if (ModList.get().isLoaded("create_radar")) {
            ordered.add(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get().getDefaultInstance());
            var guidedFuze = ResourceLocation.fromNamespaceAndPath("create_radar", "guided_fuze");
            BuiltInRegistries.ITEM.getOptional(guidedFuze)
                .ifPresent(item -> ordered.add(item.getDefaultInstance()));
        }
        addRocketFamilies(ordered);
        ordered.add(CbcatFixMunitions.HEAVY_FLAK_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.HEAVY_FLAK_ITEM.get().getCreativeTabCartridgeItem(false));
        ordered.add(CbcatFixMunitions.HEAVY_FLAK_ITEM.get().getCreativeTabCartridgeItem(true));
        ordered.add(CbcatFixMunitions.HEAVY_HE_SHELL_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.HEAT_SHELL_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.FLAK_SHELL_ITEM.get().getDefaultInstance());
        ordered.addAll(ClusterPayload.catalogShells());
        // Replace exact native samples. Add-ons can supply the same item with different components.
        var replaced = new ArrayList<>(ordered);
        replaced.add(ItemRegister.FLAK_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18));
        replaced.add(ItemRegister.HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18));
        replaced.add(ItemRegister.HEI_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18));
        replaced.add(ItemRegister.MEDIUM_HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36));
        replaced.add(ItemRegister.MEDIUM_HEF_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36));
        replaced.add(ItemRegister.MEDIUM_HEAT_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36));
        replaced.add(com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlock.getHighExplosiveAntiTankWithImpactFuze());
        for (var sample : replaced) event.remove(sample, vis);
        insertGroup(event, ordered, event.getParentEntries().stream().findFirst().orElse(ItemStack.EMPTY),
            CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
        insertGroup(event, ordered, event.getSearchEntries().stream().findFirst().orElse(ItemStack.EMPTY),
            CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
    }

    private static void insertGroup(BuildCreativeModeTabContentsEvent event, List<ItemStack> stacks,
                                    ItemStack anchor, CreativeModeTab.TabVisibility visibility) {
        for (var stack : stacks) {
            if (anchor.isEmpty()) event.accept(stack, visibility);
            else event.insertBefore(anchor, stack, visibility);
        }
    }

    private static boolean isLauncherStack(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) return false;
        return blockItem.getBlock() instanceof RocketPodBlock
            || blockItem.getBlock() instanceof MediumRocketPodBlock;
    }


    private static void addRocketFamilies(List<ItemStack> ordered) {
        List<RocketCreativePair> rockets = List.of(
            new RocketCreativePair(ItemRegister.HE_ITEM.get(), ItemRegister.HE_ROCKET_ITEM.get()),
            new RocketCreativePair(ItemRegister.HEI_ITEM.get(), ItemRegister.HEI_ROCKET_ITEM.get()),
            new RocketCreativePair(CBCItems.FLAK_AUTOCANNON_ROUND.get(), ItemRegister.FLAK_ROCKET_ITEM.get()),
            new RocketCreativePair(ItemRegister.HA_SMOKE_ITEM.get(), CbcatFixMunitions.SMALL_SMOKE_ROCKET_ITEM.get()),
            new RocketCreativePair(ItemRegister.HA_HE_ITEM.get(), ItemRegister.MEDIUM_HE_ROCKET_ITEM.get()),
            new RocketCreativePair(ItemRegister.HA_HEF_ITEM.get(), ItemRegister.MEDIUM_HEF_ROCKET_ITEM.get()),
            new RocketCreativePair(ItemRegister.HA_HEAT_ITEM.get(), ItemRegister.MEDIUM_HEAT_ROCKET_ITEM.get()),
            new RocketCreativePair(CbcatFixMunitions.HEAVY_FLAK_ITEM.get(), CbcatFixMunitions.MEDIUM_FLAK_ROCKET_ITEM.get()),
            new RocketCreativePair(CBCBlocks.HE_SHELL.asItem(), CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get()),
            new RocketCreativePair(CbcatFixMunitions.HEAT_SHELL_ITEM.get(), CbcatFixMunitions.BIG_HEAT_ROCKET_ITEM.get()),
            new RocketCreativePair(CbcatFixMunitions.FLAK_SHELL_ITEM.get(), CbcatFixMunitions.BIG_FLAK_ROCKET_ITEM.get()),
            new RocketCreativePair(BlockRegister.CLUSTER_BLOCK.asItem(), CbcatFixMunitions.BIG_CLUSTER_ROCKET_ITEM.get())
        );

        for (RocketCreativePair pair : rockets) {
            var rocket = pair.rocket().getDefaultInstance();
            rocket.set(CBCDataComponents.PROJECTILE,
                ItemContainerContents.fromItems(List.of(pair.warhead().getDefaultInstance())));
            rocket.set(RocketComponents.PROPELLANT.get(), 1);
            ordered.addAll(ClusterPayload.creativeVariants(rocket));
        }
    }

    private record RocketCreativePair(
        Item warhead,
        Item rocket
    ) {
    }
}
