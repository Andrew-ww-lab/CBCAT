package com.cbcatfix.rocket;

import net.minecraft.resources.ResourceLocation;

/** Registry tombstones remain readable, but legacy rocket stacks have no gameplay value. */
@net.neoforged.fml.common.EventBusSubscriber(modid = "cbcatfix")
public final class RemovedApRockets {
    private RemovedApRockets() {}
    public static boolean removed(ResourceLocation id) {
        if (id == null) return false;
        String path = id.getPath();
        if (id.getNamespace().equals("cbc_at"))
            return path.equals("ap_rocket_item") || path.equals("medium_ap_rocket_item")
                || path.equals("ap_rocket") || path.equals("medium_ap_rocket");
        if (!id.getNamespace().equals("cbcatfix")) return false;
        return switch (path) {
            case "ap_rocket", "ap_rocket_double_fuel", "ap_rocket_double_payload",
                 "medium_ap_rocket", "medium_ap_rocket_double_fuel", "medium_ap_rocket_double_payload",
                 "big_ap_rocket", "big_ap_rocket_double_fuel", "big_ap_rocket_double_payload" -> true;
            default -> false;
        };
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (removed(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()))) {
            event.setCanceled(true);
            event.getEntity().discard();
        }
    }
}
