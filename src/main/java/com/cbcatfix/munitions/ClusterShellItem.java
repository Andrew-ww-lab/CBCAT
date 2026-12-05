package com.cbcatfix.munitions;

import com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlockItem;
import com.dsvv.cbcat.registry.BlockRegister;
import com.dsvv.cbcat.registry.DataComponentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.Map;

public final class ClusterShellItem extends FuzedClusterProjectileBlockItem {
    public ClusterShellItem(String payload) {
        super(BlockRegister.CLUSTER_BLOCK.get(), new Item.Properties().component(DataComponentRegistry.CLUSTER_PROJECTILE, payload));
    }

    @Override public void registerBlocks(Map<Block, Item> map, Item item) {
        // CBCAT owns the shared placed block and its legacy item mapping.
    }

    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId());
    }

    @Override public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }
}
