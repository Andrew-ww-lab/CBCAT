package com.cbcatfix.client;

import com.cbcatfix.munitions.loading.ShellLoading;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "cbcatfix", value = Dist.CLIENT)
public final class ShellLoadingTooltip {
    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        String mode = ShellLoading.mode(event.getItemStack());
        if (mode.equals("charged") || mode.equals("caseless")) {
            event.getToolTip().add(Component.translatable("tooltip.cbcatfix.shell_loading." + mode)
                .withStyle(ChatFormatting.GRAY));
        }
    }
}
