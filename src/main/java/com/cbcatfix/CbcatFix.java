package com.cbcatfix;

import com.cbcatfix.munitions.AmmunitionCatalog;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(CbcatFix.MOD_ID)
public class CbcatFix {

    public static final String MOD_ID = "cbcatfix";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MISSILE_LAUNCH = SOUNDS.register("missile_launch",
        () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, "missile_launch"))
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_ENGINE = SOUNDS.register("rocket_engine",
        () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, "rocket_engine"))
    );

    public CbcatFix(IEventBus modEventBus, net.neoforged.fml.ModContainer modContainer) {
        LOGGER.info("Loaded — ControlPitchContraption.onRecoil compatibility patch active.");

        initializeCbcatRecipeSerializers();
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, com.cbcatfix.config.CbcatFixConfig.SPEC);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.cbcatfix.config.CbcatFixConfig::upgradeFlakDefaults);
        SOUNDS.register(modEventBus);
        com.cbcatfix.rocket.RadioMenu.register(modEventBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.cbcatfix.rocket.RocketControlModule::bind);
        com.cbcatfix.rocket.RocketComponents.COMPONENTS.register(modEventBus);
        com.cbcatfix.munitions.loading.ShellLoadingBlocks.register(modEventBus);
        com.cbcatfix.rocket.RocketArmPoint.register(modEventBus);
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
            event.enqueueWork(com.cbcatfix.rocket.LauncherTransfer::verifyIntegration));
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> {
            if (net.neoforged.fml.ModList.get().isLoaded("create_radar"))
                event.enqueueWork(() -> com.cbcatfix.rocket.RadarLauncherCompat.register());
        });
        modEventBus.addListener(com.cbcatfix.rocket.RocketArmPoint::registerCapabilities);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.cbcatfix.rocket.RocketSounds::onEntityJoin);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.cbcatfix.rocket.MountedRocketInteraction::onRightClick);
        com.simibubi.create.api.contraption.BlockMovementChecks.registerAttachedCheck(com.cbcatfix.rocket.PodWelds::attached);
        com.cbcatfix.munitions.CbcatFixMunitions.register(modEventBus);
        modEventBus.addListener((net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent event) -> {
            for (var casting : com.cbcatfix.rocket.LauncherModules.POD_CASTINGS)
                event.modify(rbasamoyai.createbigcannons.index.CBCBlockEntities.INCOMPLETE_AUTOCANNON.get(), casting.blank().get());
            event.modify(com.dsvv.cbcat.registry.BlockEntityRegister.ROCKET_POD_BARREL_BLOCK_ENTITY.get(),
                com.cbcatfix.rocket.LauncherModules.RAPID.get(), com.cbcatfix.rocket.LauncherModules.TRAVERSE.get());
            event.modify(rbasamoyai.createbigcannons.index.CBCBlockEntities.INCOMPLETE_AUTOCANNON.get(),
                com.cbcatfix.rocket.LauncherModules.UNBORED_RAPID.get(), com.cbcatfix.rocket.LauncherModules.UNBORED_TRAVERSE.get(),
                com.cbcatfix.rocket.LauncherModules.UNFINISHED_RAPID.get(), com.cbcatfix.rocket.LauncherModules.UNFINISHED_TRAVERSE.get());
            event.modify(com.dsvv.cbcat.registry.BlockEntityRegister.MEDIUM_ROCKET_POD_BARREL_BLOCK_ENTITY.get(),
                com.cbcatfix.munitions.CbcatFixMunitions.BIG_ROCKET_RAIL.get(),
                com.cbcatfix.munitions.CbcatFixMunitions.MEDIUM_ROCKET_POD.get(), com.cbcatfix.munitions.CbcatFixMunitions.LARGE_ROCKET_POD.get());
            event.modify(com.dsvv.cbcat.registry.BlockEntityRegister.MEDIUM_ROCKET_POD_BREECH_BLOCK_ENTITY.get(),
                com.cbcatfix.munitions.CbcatFixMunitions.BIG_ROCKET_RAIL_BREECH.get(),
                com.cbcatfix.munitions.CbcatFixMunitions.MEDIUM_ROCKET_POD_BREECH.get(), com.cbcatfix.munitions.CbcatFixMunitions.LARGE_ROCKET_POD_BREECH.get());
        });

        modEventBus.addListener(EventPriority.LOWEST, AmmunitionCatalog::populate);
        modEventBus.addListener(EventPriority.LOWEST, com.cbcatfix.munitions.loading.ShellLoading::creative);

    }

    private static void initializeCbcatRecipeSerializers() {
        int recipeSerializerCount = com.dsvv.cbcat.registry.RecipeRegister.values().length;
        LOGGER.info("Initialized {} cbc_at recipe serializers before registry events.", recipeSerializerCount);
    }

}
