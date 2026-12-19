package com.cbcatfix.client;

import com.cbcatfix.crafting.AmmunitionFuzes;
import com.cbcatfix.rocket.RocketAttachmentZones;
import com.cbcatfix.rocket.RocketAttachmentZones.Part;
import com.cbcatfix.rocket.RocketControlModule;
import com.simibubi.create.AllItems;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.munitions.fuzes.FuzeItem;

/** Holding a component shows where it fits. An empty hand shows what the click would remove. */
public record RocketAttachmentHint(AABB box, int color) {
    @Nullable
    public static RocketAttachmentHint select(ItemStack rocket, ItemStack held, RocketAttachmentZones zones, Vec3 hit) {
        if (rocket.isEmpty()) return null;
        var part = zones.at(hit);
        if (held.getItem() instanceof FuzeItem ? !AmmunitionFuzes.hasFuze(rocket)
            : held.isEmpty() && part == Part.FUZE && AmmunitionFuzes.hasFuze(rocket)) {
            return new RocketAttachmentHint(zones.fuze(), 0xffff55);
        }
        if (held.getItem() instanceof RocketControlModule ? RocketControlModule.installed(rocket).isEmpty()
            : part == Part.MODULE && (held.isEmpty() || AllItems.WRENCH.isIn(held))
                && !RocketControlModule.installed(rocket).isEmpty()) {
            return new RocketAttachmentHint(zones.module(), 0x55ff55);
        }
        return null;
    }

    public void show(Object slot, Vec3 origin) {
        Outliner.getInstance().showAABB(slot, box.move(origin)).colored(color)
            .clearTextures().disableLineNormals().lineWidth(1.0f / 32);
    }
}
