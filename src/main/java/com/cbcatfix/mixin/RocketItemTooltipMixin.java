package com.cbcatfix.mixin;

import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocketItem;
import com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocketItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import com.cbcatfix.client.AmmunitionDescriptions;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketControlModule;
import com.simibubi.create.foundation.item.ItemDescription;
import rbasamoyai.createbigcannons.base.CBCTooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

import java.util.List;

@Mixin(value = {AbstractRocketItem.class, AbstractMediumRocketItem.class}, remap = false)
public class RocketItemTooltipMixin {
    @Inject(method = "appendHoverText", at = @At("TAIL"))
    private void cbcatfix$showPayloadMode(
        ItemStack stack,
        Item.TooltipContext context,
        List<Component> tooltip,
        TooltipFlag flag,
        CallbackInfo ci
    ) {
        tooltip.removeIf(line -> line.getContents() instanceof TranslatableContents translated
            && "tooltip.cbc_at.rocket.fuel".equals(translated.getKey()));

        var profile = AmmunitionDescriptions.rocketProfile(stack);
        String action = switch (profile) {
            case "cluster" -> "opening";
            case "ap" -> "impact";
            default -> "detonation";
        };
        ItemStack payload = stack.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY).copyOne();
        var builder = new ItemDescription.Builder(CBCTooltip.getPalette())
            .addSummary(Component.translatable("tooltip.cbcatfix.ammo.summary." + profile).getString())
            .addBehaviour(Component.translatable("tooltip.cbcatfix.ammo.action." + action).getString(),
                Component.translatable("tooltip.cbcatfix.rocket." + profile + ".tooltip.summary").getString())
            .addAction(Component.translatable("tooltip.cbcatfix.rocket.loadout").getString(),
                Component.translatable("tooltip.cbcatfix.rocket.charge_count").getString() + " " + payload.getCount());
        tooltip.addAll(builder.build().getCurrentLines());
        if (net.minecraft.client.gui.screens.Screen.hasShiftDown() || !net.minecraft.client.gui.screens.Screen.hasControlDown()) return;
        Integer fuel = stack.get(RocketComponents.PROPELLANT.get());
        if (fuel != null) cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.propellant", Component.literal(fuel.toString()));
        ItemStack fuze = stack.getOrDefault(CBCDataComponents.FUZE, ItemContainerContents.EMPTY).copyOne();
        if (!fuze.isEmpty()
            && !(stack.getItem() instanceof com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractFuzedRocketItem)
            && !(stack.getItem() instanceof com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractFuzedMediumRocketItem))
            cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.fuze", fuze.getHoverName());
        ItemStack module = RocketControlModule.installed(stack);
        if (!module.isEmpty()) tooltip.add(module.getHoverName().copy().withStyle(ChatFormatting.GRAY));
    }

    private static void cbcatfix$addSpecification(
        List<Component> tooltip,
        String labelKey,
        Component value
    ) {
        tooltip.add(Component.literal("  ").withStyle(ChatFormatting.DARK_GRAY)
            .append(Component.translatable(labelKey).withStyle(ChatFormatting.GRAY))
            .append(Component.literal(" "))
            .append(value.copy().withStyle(ChatFormatting.WHITE)));
    }

}
