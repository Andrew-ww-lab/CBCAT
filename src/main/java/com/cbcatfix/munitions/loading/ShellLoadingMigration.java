package com.cbcatfix.munitions.loading;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = "cbcatfix")
public final class ShellLoadingMigration {
    private static void migrate(AbstractContainerMenu menu) {
        for (Slot slot : menu.slots) {
            if (slot instanceof ResultSlot) continue;
            ItemStack before = slot.getItem();
            ItemStack after = ShellLoading.normalize(before);
            if (after != before) slot.set(after);
        }
    }

    @SubscribeEvent
    public static void opened(PlayerContainerEvent.Open event) {
        if (!event.getEntity().level().isClientSide()) migrate(event.getContainer());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        migrate(event.getEntity().inventoryMenu);
    }

    @SubscribeEvent
    public static void item(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ItemEntity item)) return;
        ItemStack before = item.getItem();
        ItemStack after = ShellLoading.normalize(before);
        if (before != after) item.setItem(after);
    }
}
