package com.cbcatfix.compat;

import com.cbcatfix.rocket.RocketComponents;
import com.happysg.radar.api.network.RadarNetworkApi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** Optional Radars bridge. Call only after checking that Create Radars is loaded. */
public final class RadarModuleTarget {
    private RadarModuleTarget() {}

    public static Vec3 aimPoint(AbstractCannonProjectile rocket, ItemStack module) {
        if (!(rocket.level() instanceof ServerLevel level)) return null;
        var binding = module.get(RocketComponents.BINDING.get());
        if (binding == null || !binding.dimension().equals(level.dimension())
            || !level.hasChunkAt(binding.pos())) return null;
        var contact = RadarNetworkApi.getSelectedContact(level, binding.pos()).orElse(null);
        if (contact == null || !finite(contact.getPosition()) || !finite(contact.getVelocity())) return null;
        // Retain the previous game's bounded lead using only the network's reported contact.
        double distance = contact.getPosition().distanceTo(rocket.position());
        double leadTicks = Math.min(20.0, distance / Math.max(0.1, rocket.getDeltaMovement().length()));
        return contact.getPosition().add(contact.getVelocity().scale(leadTicks));
    }

    private static boolean finite(Vec3 vector) {
        return vector != null && Double.isFinite(vector.x) && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }
}
