package com.cbcatfix.client;

import com.dsvv.cbcat.registry.DataComponentRegistry;
import com.cbcatfix.munitions.ClusterPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.base.CBCTooltip;
import com.simibubi.create.foundation.item.TooltipHelper;
import java.util.ArrayList;
import java.util.List;

public final class ClusterRocketTooltip {
    private ClusterRocketTooltip() {}

    public static void append(List<Component> lines, ItemStack payload, int payloadCount) {
        String type = payload.getOrDefault(DataComponentRegistry.CLUSTER_PROJECTILE, "");
        var item = ClusterPayload.part(type);
        lines.add(Component.empty());
        lines.add(Component.translatable("tooltip.cbcatfix.cluster.loaded_submunitions").withStyle(ChatFormatting.GRAY));
        Component name = item == null ? Component.translatable(type) : item.getDefaultInstance().getHoverName();
        var palette = CBCTooltip.getPalette();
        lines.addAll(TooltipHelper.cutStringTextComponent(name.getString(), palette.primary(), palette.highlight(), 1));

        List<ItemStack> grouped = new ArrayList<>();
        for (var fuze : payload.getOrDefault(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.EMPTY).stream().toList()) {
            if (fuze.isEmpty()) continue;
            var match = grouped.stream().filter(existing -> ItemStack.isSameItemSameComponents(existing, fuze)).findFirst();
            if (match.isPresent()) match.get().grow(payloadCount);
            else grouped.add(fuze.copyWithCount(payloadCount));
        }
        if (grouped.isEmpty()) return;
        lines.add(Component.empty());
        lines.add(Component.translatable("tooltip.cbcatfix.cluster.loaded_fuzes").withStyle(ChatFormatting.GRAY));
        for (var fuze : grouped) {
            var label = Component.literal(fuze.getCount() + " × ").append(fuze.getHoverName());
            lines.addAll(TooltipHelper.cutStringTextComponent(label.getString(), palette.primary(), palette.highlight(), 1));
        }
    }
}
