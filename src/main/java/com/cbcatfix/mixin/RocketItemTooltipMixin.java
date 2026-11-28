package com.cbcatfix.mixin;

import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocketItem;
import com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocketItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketStackFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.index.CBCDataComponents;

import java.util.List;
import com.simibubi.create.foundation.utility.CreateLang;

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
        ItemContainerContents payload = stack.getOrDefault(CBCDataComponents.PROJECTILE, ItemContainerContents.EMPTY);
        ItemStack warhead = payload.copyOne();


        tooltip.removeIf(component -> component.getContents() instanceof TranslatableContents translated
            && "tooltip.cbc_at.rocket.fuel".equals(translated.getKey()));

        boolean shiftDown = Screen.hasShiftDown();
        cbcatfix$addHoldShift(shiftDown, tooltip);
        if (!shiftDown) {
            return;
        }

        int count = Math.clamp(warhead.getCount(), 1, 3);
        com.cbcatfix.client.AmmunitionDescriptions.append(tooltip,
            com.cbcatfix.client.AmmunitionDescriptions.rocketProfile(stack), true);
        if (warhead.isEmpty()) return;

        if (stack.getItem() instanceof com.cbcatfix.munitions.BigClusterRocketItem) {
            com.cbcatfix.client.ClusterRocketTooltip.append(tooltip, warhead, count);
        }
        tooltip.add(Component.empty());
        int fuelTicks = RocketStackFactory.getFuelTicks(stack);
        double speed = RocketBalance.maxSpeed(stack);

        cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.charge_count", Component.literal(Integer.toString(warhead.getCount())));
        cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.charge", warhead.getHoverName());
        var tier = RocketBalance.tierForRocketItem(stack.getItem());
        cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.class",
            Component.translatable("tooltip.cbcatfix.rocket.class." + tier.name().toLowerCase(java.util.Locale.ROOT)));
        Integer propellant = stack.get(com.cbcatfix.rocket.RocketComponents.PROPELLANT.get());
        if (propellant != null) cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.propellant",
            Component.literal(propellant.toString()));
        ItemStack module = com.cbcatfix.rocket.RocketControlModule.installed(stack);
        if (!module.isEmpty()) {
            cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.module", com.cbcatfix.rocket.RocketControlModule.bindingLabel(module));
            tooltip.add(Component.translatable(com.cbcatfix.rocket.RocketControlModule.integrationAvailable()
                ? "tooltip.cbcatfix.control_module.available" : "tooltip.cbcatfix.control_module.inactive").withStyle(ChatFormatting.GRAY));
        }
        cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.flight_time",
            Component.translatable("tooltip.cbcatfix.rocket.seconds",
                String.format(java.util.Locale.ROOT, "%.1f", fuelTicks / 20.0)));
        cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.speed",
            Component.translatable("tooltip.cbcatfix.rocket.blocks_per_second", Math.round(speed * 20.0)));
        float payloadScale = RocketBalance.payloadScale(count);
        if (!(stack.getItem() instanceof com.cbcatfix.munitions.BigClusterRocketItem)) {
            cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.payload_scale",
                Component.literal(String.format(java.util.Locale.ROOT, "%.0f%%", payloadScale * 100)));
        }
        ItemStack fuze = stack.getOrDefault(CBCDataComponents.FUZE, ItemContainerContents.EMPTY).copyOne();
        if (!fuze.isEmpty()) {
            cbcatfix$addSpecification(tooltip, "tooltip.cbcatfix.rocket.fuze", fuze.getHoverName());
        }
    }

    private static void cbcatfix$addHoldShift(boolean shiftDown, List<Component> tooltip) {
        String[] prompt = CreateLang.translateDirect("tooltip.holdForDescription", "$").getString().split("\\$", 2);
        if (prompt.length != 2) {
            return;
        }
        MutableComponent line = Component.literal("")
            .append(Component.literal(prompt[0]).withStyle(ChatFormatting.DARK_GRAY))
            .append(CreateLang.translateDirect("tooltip.keyShift").withStyle(shiftDown ? ChatFormatting.WHITE : ChatFormatting.GRAY))
            .append(Component.literal(prompt[1]).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(line);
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
