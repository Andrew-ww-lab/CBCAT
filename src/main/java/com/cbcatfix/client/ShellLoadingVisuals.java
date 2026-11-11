package com.cbcatfix.client;

import com.cbcatfix.munitions.loading.ShellLoading;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = "cbcatfix", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ShellLoadingVisuals {
    private static final ResourceLocation LOADING = ResourceLocation.parse("cbcatfix:shell_loading");

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var item : BuiltInRegistries.ITEM) {
                if (!ShellLoading.eligible(item.getDefaultInstance())) continue;
                ItemProperties.register(item, LOADING, (stack, level, entity, seed) -> switch (ShellLoading.mode(stack)) {
                    case "charged" -> 1;
                    case "caseless" -> 2;
                    default -> 0;
                });
            }
        });
    }
}
