package com.cbcatfix.munitions;

import com.cbcatfix.rocket.LauncherModules;
import com.cbcatfix.rocket.LegacySmallLaunchers;
import com.cbcatfix.rocket.RocketComponents;

import com.dsvv.cbcat.registry.BlockRegister;
import com.dsvv.cbcat.registry.ItemRegister;
import com.dsvv.cbcat.registry.TabRegister;
import java.util.ArrayList;
import java.util.List;

import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import rbasamoyai.createbigcannons.index.CBCBlocks;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;

/** Builds the CBCAT creative catalog after native and add-on entries are available. */
public final class AmmunitionCatalog {
    private static final ResourceLocation OLD_GUIDED_FUZE = ResourceLocation.parse("create_radar:guided_fuze");

    public static boolean isOldGuidedFuze(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(OLD_GUIDED_FUZE);
    }

    private AmmunitionCatalog() {}

    public static void populate(BuildCreativeModeTabContentsEvent event) {
        Stream.concat(event.getParentEntries().stream(), event.getSearchEntries().stream())
            .filter(stack -> LegacySmallLaunchers.isLegacy(stack) || isOldGuidedFuze(stack)).distinct().toList()
            .forEach(stack -> event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
        if (event.getTab() != TabRegister.SIMPLE_TAB.get()) return;
        var vis = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        var ordered = new ArrayList<ItemStack>();
        // Preserve native unrelated entries and third-party contributions in their existing order.
        ordered.add(CbcatFixMunitions.HEAVY_FLAK_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.HEAVY_FLAK_ITEM.get().getCreativeTabCartridgeItem(false));
        ordered.add(CbcatFixMunitions.HEAVY_FLAK_ITEM.get().getCreativeTabCartridgeItem(true));
        ordered.add(BlockRegister.STEEL_ROCKET_POD_BARREL.asStack());
        ordered.add(BlockRegister.STEEL_ROCKET_POD_BREECH.asStack());
        ordered.add(new ItemStack(CbcatFixMunitions.SMALL_ROCKET_RACK.get()));
        ordered.add(new ItemStack(CbcatFixMunitions.SMALL_ROCKET_RACK_SECTION.get()));
        addRocket(ordered, CBCItems.FLAK_AUTOCANNON_ROUND.get(), ItemRegister.FLAK_ROCKET_ITEM.get());
        addRocket(ordered, ItemRegister.HE_ITEM.get(), ItemRegister.HE_ROCKET_ITEM.get());
        addRocket(ordered, ItemRegister.HEI_ITEM.get(), ItemRegister.HEI_ROCKET_ITEM.get());
        addRocket(ordered, ItemRegister.HA_SMOKE_ITEM.get(), CbcatFixMunitions.SMALL_SMOKE_ROCKET_ITEM.get());
        ordered.add(CbcatFixMunitions.MEDIUM_ROCKET_POD_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.MEDIUM_ROCKET_POD_BREECH_ITEM.get().getDefaultInstance());
        ordered.add(new ItemStack(CbcatFixMunitions.MEDIUM_ROCKET_RACK.get()));
        ordered.add(new ItemStack(CbcatFixMunitions.MEDIUM_ROCKET_RACK_SECTION.get()));
        addRocket(ordered, ItemRegister.HA_HE_ITEM.get(), ItemRegister.MEDIUM_HE_ROCKET_ITEM.get());
        addRocket(ordered, ItemRegister.HA_HEF_ITEM.get(), ItemRegister.MEDIUM_HEF_ROCKET_ITEM.get());
        addRocket(ordered, ItemRegister.HA_HEAT_ITEM.get(), ItemRegister.MEDIUM_HEAT_ROCKET_ITEM.get());
        addRocket(ordered, CbcatFixMunitions.HEAVY_FLAK_ITEM.get(), CbcatFixMunitions.MEDIUM_FLAK_ROCKET_ITEM.get());
        ordered.add(CbcatFixMunitions.LARGE_ROCKET_POD_ITEM.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.LARGE_ROCKET_POD_BREECH_ITEM.get().getDefaultInstance());
        ordered.add(new ItemStack(CbcatFixMunitions.LARGE_ROCKET_RACK.get()));
        ordered.add(new ItemStack(CbcatFixMunitions.LARGE_ROCKET_RACK_SECTION.get()));
        addRocket(ordered, CBCBlocks.HE_SHELL.asItem(), CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get());
        addRocket(ordered, CbcatFixMunitions.HEAT_SHELL_ITEM.get(), CbcatFixMunitions.BIG_HEAT_ROCKET_ITEM.get());
        addRocket(ordered, CbcatFixMunitions.FLAK_SHELL_ITEM.get(), CbcatFixMunitions.BIG_FLAK_ROCKET_ITEM.get());
        addRocket(ordered, BlockRegister.CLUSTER_BLOCK.asItem(), CbcatFixMunitions.BIG_CLUSTER_ROCKET_ITEM.get());
        ordered.add(CbcatFixMunitions.ROCKET_PROPELLANT_MIXTURE.get().getDefaultInstance());
        ordered.add(CbcatFixMunitions.SOLID_ROCKET_PROPELLANT.get().getDefaultInstance());
        if (com.cbcatfix.rocket.RocketControlModule.integrationAvailable())
            ordered.add(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get().getDefaultInstance());
        var shells = new ArrayList<ItemStack>();
        shells.add(CbcatFixMunitions.HEAVY_HE_SHELL_ITEM.get().getDefaultInstance());
        shells.add(CbcatFixMunitions.HEAT_SHELL_ITEM.get().getDefaultInstance());
        shells.add(CbcatFixMunitions.FLAK_SHELL_ITEM.get().getDefaultInstance());
        shells.addAll(ClusterPayload.catalogShells());
        var moulds = new ArrayList<ItemStack>();
        var blanks = new ArrayList<ItemStack>();
        for (var casting : LauncherModules.POD_CASTINGS) {
            moulds.add(new ItemStack(casting.mould().get()));
            blanks.add(new ItemStack(casting.blank().get()));
        }
        // Replace exact native samples. Add-ons can supply the same item with different components.
        var replaced = new ArrayList<>(ordered);
        replaced.addAll(shells);
        replaced.addAll(moulds);
        replaced.addAll(blanks);
        replaced.add(BlockRegister.CLUSTER_BLOCK.asStack());
        replaced.add(com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlock.getHighExplosiveWithImpactFuze());
        replaced.add(com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlock.getHighExplosiveFragmentationWithImpactFuze());
        replaced.add(com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlock.getSmokeWithImpactFuze());
        replaced.add(ItemRegister.FLAK_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18));
        replaced.add(ItemRegister.HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18));
        replaced.add(ItemRegister.HEI_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18));
        replaced.add(ItemRegister.MEDIUM_HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36));
        replaced.add(ItemRegister.MEDIUM_HEF_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36));
        replaced.add(ItemRegister.MEDIUM_HEAT_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36));
        replaced.add(com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlock.getHighExplosiveAntiTankWithImpactFuze());
        for (var sample : replaced) event.remove(sample, vis);
        insertAfter(event, shells, BlockRegister.BUILT_UP_NETHERSTEEL_RIFLED_BARREL.asItem());
        // CBCAT ends heavy autocannon ammunition with its smoke cartridge, followed by rocket pods.
        insertBefore(event, ordered, BlockRegister.MUZZLE_BRAKE_MOULD.asItem());
        insertAfter(event, moulds, BlockRegister.ROCKET_POD_BREECH_MOULD.asItem());
        insertAfter(event, blanks, BlockRegister.UNBORED_STEEL_ROCKET_POD_BREECH.asItem());
    }

    private static void insertBefore(BuildCreativeModeTabContentsEvent event, List<ItemStack> stacks, Item anchor) {
        insertGroup(event, stacks, anchor, true);
    }

    private static void insertAfter(BuildCreativeModeTabContentsEvent event, List<ItemStack> stacks, Item anchor) {
        insertGroup(event, stacks, anchor, false);
    }

    private static void insertGroup(BuildCreativeModeTabContentsEvent event, List<ItemStack> stacks, Item item, boolean before) {
        for (var visibility : List.of(CreativeModeTab.TabVisibility.PARENT_TAB_ONLY, CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY)) {
            var entries = visibility == CreativeModeTab.TabVisibility.PARENT_TAB_ONLY ? event.getParentEntries() : event.getSearchEntries();
            var anchor = entries.stream().filter(stack -> stack.is(item)).findFirst().orElse(ItemStack.EMPTY);
            for (var stack : stacks) {
                if (anchor.isEmpty()) event.accept(stack, visibility);
                else if (before) event.insertBefore(anchor, stack, visibility);
                else event.insertAfter(anchor, stack, visibility);
                if (!before) anchor = stack;
            }
        }
    }

    private static void addRocket(List<ItemStack> ordered, Item warhead, Item rocketItem) {
        var rocket = rocketItem.getDefaultInstance();
        rocket.set(CBCDataComponents.PROJECTILE, ItemContainerContents.fromItems(List.of(warhead.getDefaultInstance())));
        rocket.set(RocketComponents.PROPELLANT.get(), 1);
        ordered.addAll(ClusterPayload.creativeVariants(rocket));
    }
}
