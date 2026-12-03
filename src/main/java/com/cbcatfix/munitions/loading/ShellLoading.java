package com.cbcatfix.munitions.loading;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;
import com.dsvv.cbcat.registry.ExtraDataRegister;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/** The shell keeps its item identity; native cartridge blocks are only cannon adapters. */
public final class ShellLoading {
    public static final String KEY = "CbcatFixShellLoading";
    public static String mode(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(KEY);
    }
    public static ItemStack withMode(ItemStack stack, String mode) {
        ItemStack result = stack.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putString(KEY, mode));
        return result;
    }
    public static Block backend(ItemStack stack) {
        String mode = mode(stack);
        if (!mode.equals("charged") && !mode.equals("caseless")) return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var own = ShellLoadingBlocks.BACKENDS.get(id + "/" + mode);
        if (own != null) return own.get();
        String name = ExtraDataRegister.getProjectile(stack);
        var entry = name.isEmpty() ? null : ExtraDataRegister.getCartridge(name + (mode.equals("caseless") ? " caseless" : ""));
        return entry == null ? null : entry.get();
    }
    public static ItemStack base(Block block) {
        if (!(block instanceof com.dsvv.cbcat.cartridge.IProjectileCartridgeBlock)) return ItemStack.EMPTY;
        for (var entry : ShellLoadingBlocks.BACKENDS.entrySet()) if (entry.getValue().get() == block) {
            String[] key = entry.getKey().split("/");
            return withMode(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(key[0]))), key[1]);
        }
        String name = ExtraDataRegister.getCartridgeReverse(block.asItem());
        if (name.isEmpty()) return ItemStack.EMPTY;
        boolean caseless = name.endsWith(" caseless");
        var original = ExtraDataRegister.getProjectileReverse(name.replace(" caseless", ""));
        return original == null ? ItemStack.EMPTY : withMode(original.asStack(), caseless ? "caseless" : "charged");
    }
    public static ItemStack normalize(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item)) return stack;
        ItemStack base = base(item.getBlock());
        if (base.isEmpty()) return stack;
        String mode = mode(base);
        base.applyComponents(stack.getComponentsPatch());
        base = withMode(base, mode);
        base.setCount(stack.getCount());
        return base;
    }
    public static List<ItemStack> catalog() {
        var result = new ArrayList<ItemStack>();
        for (var item : BuiltInRegistries.ITEM) {
            var base = item.getDefaultInstance();
            if (!eligible(base)) continue;
            var variants = base.is(com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.asItem())
                ? com.cbcatfix.munitions.ClusterPayload.catalogShells().stream().filter(stack -> mode(stack).isEmpty()).toList()
                : List.of(base);
            for (var variant : variants) {
                result.add(withMode(variant, "charged"));
                result.add(withMode(variant, "caseless"));
            }
        }
        return result;
    }
    public static void creative(BuildCreativeModeTabContentsEvent event) {
        var visibility = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
        var entries = new ArrayList<>(event.getParentEntries());
        for (var stack : entries) {
            if (stack.getItem() instanceof BlockItem item && !base(item.getBlock()).isEmpty()) {
                event.remove(stack, visibility);
            }
        }
        var items = entries.stream().map(ItemStack::getItem).collect(Collectors.toSet());
        var anchors = new java.util.HashMap<Item, ItemStack>();
        if (event.getTab() == com.dsvv.cbcat.registry.TabRegister.SIMPLE_TAB.get()) {
            for (var entry : event.getParentEntries()) {
                if (event.getSearchEntries().contains(entry)) anchors.putIfAbsent(entry.getItem(), entry);
            }
        }
        for (var stack : catalog()) {
            if (items.contains(stack.getItem()) && event.getParentEntries().stream()
                    .noneMatch(existing -> ItemStack.isSameItemSameComponents(existing, stack))) {
                var anchor = anchors.get(stack.getItem());
                if (anchor == null) event.accept(stack, visibility);
                else {
                    event.insertAfter(anchor, stack, visibility);
                    anchors.put(stack.getItem(), stack);
                }
            }
        }
    }
    public static boolean eligible(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof ProjectileBlock<?>)) return false;
        if (item.getBlock() instanceof rbasamoyai.createbigcannons.munitions.big_cannon.drop_mortar_shell.DropMortarShellBlock
                || item.getBlock() instanceof rbasamoyai.createbigcannons.munitions.big_cannon.mortar_stone.MortarStoneBlock) return false;
        return backend(withMode(stack, "charged")) != null;
    }
}
