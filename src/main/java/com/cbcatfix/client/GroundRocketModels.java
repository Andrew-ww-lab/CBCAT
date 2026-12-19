package com.cbcatfix.client;

import com.cbcatfix.rocket.RocketFinState;
import com.cbcatfix.rocket.RocketGroundPlacement;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = "cbcatfix", value = Dist.CLIENT)
public final class GroundRocketModels {
    private static final Map<Item, Map<RocketFinState, ModelResourceLocation>> MODELS = new HashMap<>();
    private static final Map<RocketFinState, String> FOLDERS = Map.of(
        RocketFinState.FOLDED, "stack", RocketFinState.RACK, "rack",
        RocketFinState.RACK_LEFT, "rack_left", RocketFinState.RACK_RIGHT, "rack_right",
        RocketFinState.RACK_BOTH, "rack_both");
    private static final Set<String> SUPPORTED = Set.of("he_rocket", "hei_rocket", "flak_rocket", "small_smoke_rocket",
        "medium_he_rocket", "medium_hef_rocket", "medium_heat_rocket", "medium_flak_rocket",
        "big_he_rocket", "big_heat_rocket", "big_flak_rocket", "big_cluster_rocket");

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        MODELS.clear();
        var byName = new HashMap<String, Map<RocketFinState, ModelResourceLocation>>();
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals("cbc_at") && !id.getNamespace().equals("cbcatfix")) continue;
            String name = id.getPath().replaceFirst("(_item|_double_fuel|_double_payload)$", "");
            if (!SUPPORTED.contains(name) || !RocketGroundPlacement.isRocket(item.getDefaultInstance())) continue;
            MODELS.put(item, byName.computeIfAbsent(name, key -> {
                var variants = new EnumMap<RocketFinState, ModelResourceLocation>(RocketFinState.class);
                FOLDERS.forEach((fins, folder) -> {
                    var model = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("cbcatfix", folder + "/" + key));
                    event.register(model);
                    variants.put(fins, model);
                });
                return variants;
            }));
        }
    }

    static ModelResourceLocation get(Item item, RocketFinState fins) {
        var models = MODELS.get(item);
        return models == null ? null : models.get(fins);
    }

    private GroundRocketModels() {}
}
