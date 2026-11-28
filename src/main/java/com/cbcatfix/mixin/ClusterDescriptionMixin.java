package com.cbcatfix.mixin;

import com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlockItem;
import com.dsvv.cbcat.registry.DataComponentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin(value = FuzedClusterProjectileBlockItem.class, remap = false)
public abstract class ClusterDescriptionMixin extends net.minecraft.world.item.BlockItem {
    protected ClusterDescriptionMixin(net.minecraft.world.level.block.Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override public Component getName(ItemStack stack) {
        return com.cbcatfix.munitions.ClusterPayload.FLAK.equals(stack.get(DataComponentRegistry.CLUSTER_PROJECTILE))
            ? Component.translatable("item.cbcatfix.cluster_flak") : super.getName(stack);
    }

    @Inject(method = "appendHoverText", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$orderedDescription(ItemStack stack, Item.TooltipContext context,
            List<Component> lines, TooltipFlag flag, CallbackInfo ci) {
        boolean expanded = net.minecraft.client.gui.screens.Screen.hasShiftDown();
        String[] prompt = com.simibubi.create.foundation.utility.CreateLang.translateDirect("tooltip.holdForDescription", "$")
            .getString().split("\\$", 2);
        if (prompt.length == 2) lines.add(Component.literal(prompt[0]).withStyle(net.minecraft.ChatFormatting.DARK_GRAY)
            .append(com.simibubi.create.foundation.utility.CreateLang.translateDirect("tooltip.keyShift")
                .withStyle(expanded ? net.minecraft.ChatFormatting.WHITE : net.minecraft.ChatFormatting.GRAY))
            .append(Component.literal(prompt[1]).withStyle(net.minecraft.ChatFormatting.DARK_GRAY)));
        if (!expanded) { ci.cancel(); return; }
        com.cbcatfix.client.AmmunitionDescriptions.append(lines, "cluster", false);
        lines.add(Component.empty());
        lines.add(Component.translatable("tooltip.cbcatfix.cluster.properties").withStyle(net.minecraft.ChatFormatting.GRAY));
        String payload = stack.get(DataComponentRegistry.CLUSTER_PROJECTILE);
        if (com.cbcatfix.munitions.ClusterPayload.FLAK.equals(payload))
            com.cbcatfix.client.AmmunitionDescriptions.text(lines, "tooltip.cbcatfix.cluster.flak_behavior", 1);
        if (payload != null) lines.add(Component.translatable("tooltip.cbcatfix.cluster.payload")
            .append(": ").append(Component.translatable(payload)).withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.literal("  ").append(Component.translatable("tooltip.cbcatfix.cluster.count")).append(": 8").withStyle(net.minecraft.ChatFormatting.GOLD));
        var main = stack.getOrDefault(CBCDataComponents.FUZE, ItemContainerContents.EMPTY).copyOne();
        if (!main.isEmpty()) {
            lines.add(Component.translatable("block.createbigcannons.shell.tooltip.fuze").append(" ").append(main.getHoverName()));
            main.getItem().appendHoverText(main, context, lines, flag);
        }
        // Preserve configured secondary fuzes, in stable component order, including their own settings.
        var secondary = stack.getOrDefault(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.EMPTY);
        var grouped = new java.util.ArrayList<ItemStack>();
        for (var fuze : secondary.stream().toList()) {
            if (fuze.isEmpty()) continue;
            var match = grouped.stream().filter(existing -> ItemStack.isSameItemSameComponents(existing, fuze)).findFirst();
            if (match.isPresent()) match.get().grow(1);
            else grouped.add(fuze.copyWithCount(1));
        }
        for (var fuze : grouped) {
            if (fuze.isEmpty()) continue;
            lines.add(Component.literal(fuze.getCount() + " × ").append(fuze.getHoverName()));
            if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) fuze.getItem().appendHoverText(fuze, context, lines, flag);
        }
        if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
            for (String key : List.of("main_fuze", "secondary_fuzes"))
                com.cbcatfix.client.AmmunitionDescriptions.text(lines, "tooltip.cbcatfix.cluster." + key, 1);

        }
        ci.cancel();
    }
}
