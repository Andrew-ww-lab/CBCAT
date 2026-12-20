package com.cbcatfix.client;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import com.cbcatfix.CbcatFix;
import static com.cbcatfix.munitions.CbcatFixMunitions.*;
import rbasamoyai.createbigcannons.munitions.big_cannon.BigCannonProjectileRenderer;
import com.cbcatfix.munitions.CbcatFixMunitions;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBlockEntityRenderer;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBlockVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;

@net.neoforged.fml.common.EventBusSubscriber(modid = CbcatFix.MOD_ID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.dsvv.cbcat.registry.BlockEntityRegister.ROCKET_POD_BREECH_BLOCK_ENTITY.get(), MountedRocketRenderer::new);
        event.registerBlockEntityRenderer(CbcatFixMunitions.FUZED_BLOCK_ENTITY.get(), FuzedBlockEntityRenderer::new);
        try {
            event.registerBlockEntityRenderer(com.dsvv.cbcat.registry.BlockEntityRegister.FUZED_PROJECTILE_CARTRIDGE_BLOCK_ENTITY.get(), FuzedBlockEntityRenderer::new);
            event.registerBlockEntityRenderer(com.dsvv.cbcat.registry.BlockEntityRegister.FUZED_CLUSTER_PROJECTILE_BLOCK_ENTITY.get(), FuzedBlockEntityRenderer::new);
        } catch (Exception e) {
            CbcatFix.LOGGER.error("Failed to register cbc_at block entity renderers", e);
        }
    }

    @SubscribeEvent
    public static void registerFlakParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(FLAK_PARTICLE.get(), sprites ->
            (type, level, x, y, z, dx, dy, dz) -> new FlakParticle(level, x, y, z, sprites));
    }

    @SubscribeEvent
    public static void registerProjectileRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.AP_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.FLAK_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.HE_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.HEI_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.MEDIUM_AP_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.MEDIUM_HE_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.MEDIUM_HEF_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(com.dsvv.cbcat.registry.EntityRegister.MEDIUM_HEAT_ROCKET.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(FLAK_FRAGMENT_BURST.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(HEAVY_FLAK_PROJECTILE.get(), com.dsvv.cbcat.cannon.heavy_autocannon.munitions.HeavyAutocannonProjectileRenderer::new);
        event.registerEntityRenderer(MEDIUM_FLAK_ROCKET_PROJECTILE.get(), UnifiedRocketRenderer::new);
        event.registerEntityRenderer(FLAK_SHELL_PROJECTILE.get(), BigCannonProjectileRenderer::new);
        event.registerEntityRenderer(HEAVY_HE_SHELL_PROJECTILE.get(), BigCannonProjectileRenderer::new);
        event.registerEntityRenderer(HEAT_SHELL_PROJECTILE.get(), BigCannonProjectileRenderer::new);
        event.registerEntityRenderer(SMALL_SMOKE_ROCKET_PROJECTILE.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(BIG_FLAK_ROCKET_PROJECTILE.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(BIG_CLUSTER_ROCKET_PROJECTILE.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(BIG_HE_ROCKET_PROJECTILE.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(BIG_AP_ROCKET_PROJECTILE.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(BIG_HEAT_ROCKET_PROJECTILE.get(), com.cbcatfix.client.UnifiedRocketRenderer::new);
        event.registerEntityRenderer(ROCKET_BLOCK_PROJECTILE.get(), BigCannonProjectileRenderer::new);

        event.registerBlockEntityRenderer(ROCKET_BLOCK_ENTITY.get(), com.cbcatfix.client.RocketBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ROCKET_RACK_BLOCK_ENTITY.get(), RocketRackRenderer::new);
    }
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new com.cbcatfix.client.ponder.LauncherPonderPlugin());
        event.enqueueWork(() -> {
            net.createmod.catnip.placement.PlacementHelpers.register(new RocketPlacementHelper());
            net.createmod.catnip.placement.PlacementHelpers.register(new RocketRackSectionPlacementHelper());
            try {
                SimpleBlockEntityVisualizer.builder(CbcatFixMunitions.FUZED_BLOCK_ENTITY.get())
                    .factory((context, be, partialTicks) -> new FuzedBlockVisual(context, be, partialTicks))
                    .apply();
                SimpleBlockEntityVisualizer.builder(com.dsvv.cbcat.registry.BlockEntityRegister.FUZED_PROJECTILE_CARTRIDGE_BLOCK_ENTITY.get())
                    .factory((context, be, partialTicks) -> new FuzedBlockVisual(context, be, partialTicks))
                    .apply();
            } catch (Exception e) {
                CbcatFix.LOGGER.error("Failed to register Flywheel visualizer for FuzedBlockEntity", e);
            }
        });
    }
}
