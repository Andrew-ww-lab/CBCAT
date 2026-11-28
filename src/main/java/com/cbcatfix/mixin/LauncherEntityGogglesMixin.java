package com.cbcatfix.mixin;

import com.cbcatfix.rocket.LauncherReadiness;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import rbasamoyai.createbigcannons.base.goggles.IHaveEntityGoggleInformation;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;

import java.util.List;
import java.util.Locale;

/** CBC already renders goggles information for a looked-at contraption entity. */
@Mixin(value = PitchOrientedContraptionEntity.class, remap = false)
public abstract class LauncherEntityGogglesMixin implements IHaveEntityGoggleInformation {
    @Override public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        var entity = (PitchOrientedContraptionEntity) (Object) this;
        if (!(entity.getContraption() instanceof LauncherReadiness ready)) return false;
        var cannon = (rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption) entity.getContraption();
        var player = Minecraft.getInstance().player;
        if (player == null) return false;
        var ray = com.simibubi.create.content.contraptions.ContraptionHandlerClient.getRayInputs(player);
        var hit = com.simibubi.create.content.contraptions.ContraptionHandlerClient.rayTraceContraption(ray.getFirst(), ray.getSecond(), entity);
        if (hit == null) return false;
        var lane = com.cbcatfix.rocket.LauncherAssembly.findBreech(cannon, hit.getBlockPos());
        if (lane == null) return false;
        var breech = cannon.presentBlockEntities.get(lane);
        if (!(breech instanceof com.cbcatfix.rocket.MountedRocketStorage storage)) return false;
        var base = net.minecraft.world.phys.Vec3.atLowerCornerOf(lane);
        var selection = com.cbcatfix.rocket.MountedRocketInteraction.select(breech,
            entity.toLocalVector(ray.getFirst(), 1).subtract(base), entity.toLocalVector(ray.getSecond(), 1).subtract(base), true);
        if (selection == null) return false;
        int ticks = ready.cbcatfix$remaining(lane, selection.slot());
        Component status;
        var rocket = storage.cbcatfix$rocketInSlot(selection.slot());
        if (rocket.isEmpty()) return false;
        tooltip.add(Component.literal("    ").append(rocket.getHoverName()));
        if (ticks > 0) {
            double seconds = Math.ceil(ticks / 2.0) / 10.0;
            Locale locale = Locale.forLanguageTag(Minecraft.getInstance().getLanguageManager().getSelected().replace('_', '-'));
            status = Component.translatable("tooltip.cbcatfix.launcher.arming", String.format(locale, "%.1f", seconds));
        } else status = Component.translatable("tooltip.cbcatfix.launcher.armed");
        tooltip.add(Component.literal("    ").append(status).withStyle(ChatFormatting.GRAY));
        return true;
    }
}
