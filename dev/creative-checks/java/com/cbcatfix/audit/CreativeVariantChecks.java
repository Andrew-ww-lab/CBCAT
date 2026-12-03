package com.cbcatfix.audit;

import com.dsvv.cbcat.registry.ItemRegister;
import com.dsvv.cbcat.registry.TabRegister;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab.TabVisibility;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@EventBusSubscriber(modid = "cbcatfix", value = Dist.CLIENT)
public final class CreativeVariantChecks {
    private static ItemStack variant(TabVisibility visibility) {
        ItemStack stack = ItemRegister.HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Add-on sample " + visibility));
        return stack;
    }

    @SubscribeEvent
    public static void contribute(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != TabRegister.SIMPLE_TAB.get()) return;
        for (var visibility : TabVisibility.values()) event.accept(variant(visibility), visibility);
    }

    @SubscribeEvent
    public static void verify(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        try {
            CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(), true, mc.level.registryAccess());
            var tab = TabRegister.SIMPLE_TAB.get();
            for (var visibility : TabVisibility.values()) {
                ItemStack expected = variant(visibility);
                boolean parent = tab.getDisplayItems().stream().anyMatch(s -> ItemStack.matches(s, expected));
                boolean search = tab.getSearchTabDisplayItems().stream().anyMatch(s -> ItemStack.matches(s, expected));
                if (parent != (visibility != TabVisibility.SEARCH_TAB_ONLY)
                    || search != (visibility != TabVisibility.PARENT_TAB_ONLY)) throw new AssertionError(visibility);
            }
            System.out.println("CREATIVE VARIANT VISIBILITY PASSED");
        } finally {
            mc.stop();
        }
    }
}
