package com.cbcatfix.munitions;

import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketRackBlock;
import com.cbcatfix.rocket.RocketRackBlockEntity;
import com.cbcatfix.rocket.RocketRackSectionItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import rbasamoyai.createbigcannons.munitions.FuzedProjectileBlockItem;
import rbasamoyai.createbigcannons.munitions.config.MunitionPropertiesHandler;
import rbasamoyai.createbigcannons.index.CBCMunitionPropertiesHandlers;

public class CbcatFixMunitions {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, com.cbcatfix.CbcatFix.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, com.cbcatfix.CbcatFix.MOD_ID);
    public static final DeferredHolder<Item, Item> INCOMPLETE_ROCKET_CONTROL_MODULE = ITEMS.register("incomplete_rocket_control_module",
        () -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(new Item.Properties()));
    public static final DeferredHolder<Item, com.cbcatfix.rocket.RocketControlModule> ROCKET_CONTROL_MODULE =
        ITEMS.register("rocket_control_module", com.cbcatfix.rocket.RocketControlModule::new);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, com.cbcatfix.CbcatFix.MOD_ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, com.cbcatfix.CbcatFix.MOD_ID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLAK_PARTICLE =
        PARTICLES.register("flak", () -> new SimpleParticleType(false));
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, com.cbcatfix.CbcatFix.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<FlakFragmentBurst>> FLAK_FRAGMENT_BURST = ENTITY_TYPES.register("flak_fragment_burst",
        () -> EntityType.Builder.<FlakFragmentBurst>of(FlakFragmentBurst::new, MobCategory.MISC).sized(0.2f, 0.2f).fireImmune().clientTrackingRange(16).updateInterval(1).build("flak_fragment_burst"));
    public static final DeferredHolder<EntityType<?>, EntityType<HeavyFlakProjectile>> HEAVY_FLAK_PROJECTILE = ENTITY_TYPES.register("ha_flak_projectile",
        () -> EntityType.Builder.<HeavyFlakProjectile>of(HeavyFlakProjectile::new, MobCategory.MISC).sized(0.2f, 0.2f).fireImmune().clientTrackingRange(16).updateInterval(1).build("ha_flak_projectile"));
    public static final DeferredHolder<Item, Item> INCOMPLETE_HEAVY_CARTRIDGE = ITEMS.register("incomplete_heavy_cartridge",
        () -> new Item(new Item.Properties()) {
            @Override public net.minecraft.network.chat.Component getName(net.minecraft.world.item.ItemStack stack) {
                var contents = stack.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER,
                    net.minecraft.world.item.component.ItemContainerContents.EMPTY).stream().toList();
                if (contents.size() != 2) return super.getName(stack);
                String stage = contents.get(1).getCount() == 2 ? "filled" : "partial";
                boolean strong = contents.get(1).is(rbasamoyai.createbigcannons.index.CBCItems.NITROPOWDER.get());
                return net.minecraft.network.chat.Component.translatable("item.cbcatfix.cartridge." + stage + (strong ? ".strong" : ".standard"));
            }
        });
    public static final DeferredHolder<Item, HeavyFlakProjectileItem> HEAVY_FLAK_ITEM = ITEMS.register("ha_flak_item", () -> new HeavyFlakProjectileItem(new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<MediumFlakRocketProjectile>> MEDIUM_FLAK_ROCKET_PROJECTILE = ENTITY_TYPES.register("medium_flak_rocket",
        () -> EntityType.Builder.<MediumFlakRocketProjectile>of(MediumFlakRocketProjectile::new, MobCategory.MISC).sized(0.8f, 0.8f).fireImmune().clientTrackingRange(16).updateInterval(1).build("medium_flak_rocket"));
    public static final DeferredHolder<Item, MediumFlakRocketItem> MEDIUM_FLAK_ROCKET_ITEM = ITEMS.register("medium_flak_rocket", () -> new MediumFlakRocketItem(new Item.Properties()));
    public static final DeferredHolder<Block, FlakShellBlock> FLAK_SHELL = BLOCKS.register("flak_shell",
        () -> new FlakShellBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f))
    );
    public static final DeferredHolder<Block, HeavyHEShellBlock> HEAVY_HE_SHELL = BLOCKS.register("heavy_he_shell",
        () -> new HeavyHEShellBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f))
    );
    public static final DeferredHolder<Block, HEATShellBlock> HEAT_SHELL = BLOCKS.register("heat_shell",
        () -> new HEATShellBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f))
    );
    public static final DeferredHolder<Block, com.dsvv.cbcat.cannon.medium_rocketpod.MediumRocketPodBarrelBlock> MEDIUM_ROCKET_POD = BLOCKS.register("medium_rocket_pod",
        () -> new com.dsvv.cbcat.cannon.medium_rocketpod.MediumRocketPodBarrelBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5, 6).noOcclusion(),
            rbasamoyai.createbigcannons.index.CBCAutocannonMaterials.STEEL));
    public static final DeferredHolder<Item, net.minecraft.world.item.BlockItem> MEDIUM_ROCKET_POD_ITEM = ITEMS.register("medium_rocket_pod",
        () -> new net.minecraft.world.item.BlockItem(MEDIUM_ROCKET_POD.get(), new Item.Properties()));
    public static final DeferredHolder<Block, com.dsvv.cbcat.cannon.medium_rocketpod.breech.MediumRocketPodBreechBlock> MEDIUM_ROCKET_POD_BREECH = BLOCKS.register("medium_rocket_pod_breech",
        () -> new com.dsvv.cbcat.cannon.medium_rocketpod.breech.MediumRocketPodBreechBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5, 6).noOcclusion(),
            rbasamoyai.createbigcannons.index.CBCAutocannonMaterials.STEEL));
    public static final DeferredHolder<Item, net.minecraft.world.item.BlockItem> MEDIUM_ROCKET_POD_BREECH_ITEM = ITEMS.register("medium_rocket_pod_breech",
        () -> new net.minecraft.world.item.BlockItem(MEDIUM_ROCKET_POD_BREECH.get(), new Item.Properties()));
    public static final DeferredHolder<Block, com.dsvv.cbcat.cannon.medium_rocketpod.MediumRocketPodBarrelBlock> LARGE_ROCKET_POD = BLOCKS.register("large_rocket_pod",
        () -> new com.dsvv.cbcat.cannon.medium_rocketpod.MediumRocketPodBarrelBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5, 6).noOcclusion(),
            rbasamoyai.createbigcannons.index.CBCAutocannonMaterials.STEEL));
    public static final DeferredHolder<Item, net.minecraft.world.item.BlockItem> LARGE_ROCKET_POD_ITEM = ITEMS.register("large_rocket_pod",
        () -> new net.minecraft.world.item.BlockItem(LARGE_ROCKET_POD.get(), new Item.Properties()));
    public static final DeferredHolder<Block, com.dsvv.cbcat.cannon.medium_rocketpod.breech.MediumRocketPodBreechBlock> LARGE_ROCKET_POD_BREECH = BLOCKS.register("large_rocket_pod_breech",
        () -> new com.dsvv.cbcat.cannon.medium_rocketpod.breech.MediumRocketPodBreechBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5, 6).noOcclusion(),
            rbasamoyai.createbigcannons.index.CBCAutocannonMaterials.STEEL));
    public static final DeferredHolder<Item, net.minecraft.world.item.BlockItem> LARGE_ROCKET_POD_BREECH_ITEM = ITEMS.register("large_rocket_pod_breech",
        () -> new net.minecraft.world.item.BlockItem(LARGE_ROCKET_POD_BREECH.get(), new Item.Properties()));
    public static final DeferredHolder<Block, BigRocketRailBlock> BIG_ROCKET_RAIL = BLOCKS.register("big_rocket_rail",
        () -> new BigRocketRailBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f),
            rbasamoyai.createbigcannons.index.CBCAutocannonMaterials.STEEL)
    );
    public static final DeferredHolder<Block, BigRocketRailBreechBlock> BIG_ROCKET_RAIL_BREECH = BLOCKS.register("big_rocket_rail_breech",
        () -> new BigRocketRailBreechBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f),
            rbasamoyai.createbigcannons.index.CBCAutocannonMaterials.STEEL)
    );
    public static final DeferredHolder<Block, com.cbcatfix.rocket.RocketBlock> ROCKET_BLOCK = BLOCKS.register("rocket",
        () -> new com.cbcatfix.rocket.RocketBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f).noOcclusion()
        )
    );
    public static final DeferredHolder<Block, com.cbcatfix.rocket.RocketBodyExtensionBlock> ROCKET_BODY_EXTENSION = BLOCKS.register("rocket_body_extension",
        () -> new com.cbcatfix.rocket.RocketBodyExtensionBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(2.0f).noOcclusion()
        )
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CbcatFixFuzedBlockEntity>> FUZED_BLOCK_ENTITY = BLOCK_ENTITY_TYPES.register("fuzed_block_entity",
        () -> BlockEntityType.Builder.of(
            (pos, state) -> new CbcatFixFuzedBlockEntity(pos, state),
            FLAK_SHELL.get(),
            HEAVY_HE_SHELL.get(),
            HEAT_SHELL.get()
        ).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cbcatfix.rocket.RocketBlockEntity>> ROCKET_BLOCK_ENTITY = BLOCK_ENTITY_TYPES.register("rocket",
        () -> BlockEntityType.Builder.of(
            (pos, state) -> new com.cbcatfix.rocket.RocketBlockEntity(pos, state),
            ROCKET_BLOCK.get()
        ).build(null)
    );
    public static final DeferredHolder<Block, RocketRackBlock> SMALL_ROCKET_RACK = rack("small_rocket_rack", RocketBalance.Tier.SMALL);
    public static final DeferredHolder<Block, RocketRackBlock> MEDIUM_ROCKET_RACK = rack("medium_rocket_rack", RocketBalance.Tier.MEDIUM);
    public static final DeferredHolder<Block, RocketRackBlock> LARGE_ROCKET_RACK = rack("large_rocket_rack", RocketBalance.Tier.BIG);
    public static final DeferredHolder<Item, RocketRackSectionItem> SMALL_ROCKET_RACK_SECTION =
        ITEMS.register("small_rocket_rack_section", () -> new RocketRackSectionItem(SMALL_ROCKET_RACK.get()));
    public static final DeferredHolder<Item, RocketRackSectionItem> MEDIUM_ROCKET_RACK_SECTION =
        ITEMS.register("medium_rocket_rack_section", () -> new RocketRackSectionItem(MEDIUM_ROCKET_RACK.get()));
    public static final DeferredHolder<Item, RocketRackSectionItem> LARGE_ROCKET_RACK_SECTION =
        ITEMS.register("large_rocket_rack_section", () -> new RocketRackSectionItem(LARGE_ROCKET_RACK.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RocketRackBlockEntity>> ROCKET_RACK_BLOCK_ENTITY =
        BLOCK_ENTITY_TYPES.register("rocket_rack", () -> BlockEntityType.Builder.of(RocketRackBlockEntity::new,
            SMALL_ROCKET_RACK.get(), MEDIUM_ROCKET_RACK.get(), LARGE_ROCKET_RACK.get()).build(null));

    private static DeferredHolder<Block, RocketRackBlock> rack(String id, RocketBalance.Tier tier) {
        var block = BLOCKS.register(id, () -> new RocketRackBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(2.0f).sound(SoundType.METAL).noOcclusion().dynamicShape(), tier));
        ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public static final DeferredHolder<EntityType<?>, EntityType<FlakShellProjectile>> FLAK_SHELL_PROJECTILE = ENTITY_TYPES.register("flak_shell",
        () -> EntityType.Builder.<FlakShellProjectile>of(FlakShellProjectile::new, MobCategory.MISC)
            .sized(0.8f, 0.8f)
            .fireImmune()
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("flak_shell")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<HeavyHEShellProjectile>> HEAVY_HE_SHELL_PROJECTILE = ENTITY_TYPES.register("heavy_he_shell",
        () -> EntityType.Builder.<HeavyHEShellProjectile>of(HeavyHEShellProjectile::new, MobCategory.MISC)
            .sized(0.8f, 0.8f)
            .fireImmune()
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("heavy_he_shell")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<HEATShellProjectile>> HEAT_SHELL_PROJECTILE = ENTITY_TYPES.register("heat_shell",
        () -> EntityType.Builder.<HEATShellProjectile>of(HEATShellProjectile::new, MobCategory.MISC)
            .sized(0.8f, 0.8f)
            .fireImmune()
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("heat_shell")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<BigHERocketProjectile>> BIG_HE_ROCKET_PROJECTILE = ENTITY_TYPES.register("big_he_rocket",
        () -> EntityType.Builder.<BigHERocketProjectile>of(BigHERocketProjectile::new, MobCategory.MISC)
            .sized(0.8f, 0.8f)
            .fireImmune()
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("big_he_rocket")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<BigAPRocketProjectile>> BIG_AP_ROCKET_PROJECTILE = ENTITY_TYPES.register("big_ap_rocket",
        () -> EntityType.Builder.<BigAPRocketProjectile>of(BigAPRocketProjectile::new, MobCategory.MISC)
            .sized(0.8f, 0.8f)
            .fireImmune()
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("big_ap_rocket")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<BigHEATRocketProjectile>> BIG_HEAT_ROCKET_PROJECTILE = ENTITY_TYPES.register("big_heat_rocket",
        () -> EntityType.Builder.<BigHEATRocketProjectile>of(BigHEATRocketProjectile::new, MobCategory.MISC)
            .sized(0.8f, 0.8f)
            .fireImmune()
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("big_heat_rocket")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<com.cbcatfix.rocket.RocketBlockProjectile>> ROCKET_BLOCK_PROJECTILE = ENTITY_TYPES.register("rocket_block_projectile",
        () -> EntityType.Builder.<com.cbcatfix.rocket.RocketBlockProjectile>of(com.cbcatfix.rocket.RocketBlockProjectile::new, MobCategory.MISC)
            .sized(0.25f, 0.25f)
            .fireImmune()
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("rocket_block_projectile")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<SmallSmokeRocketProjectile>> SMALL_SMOKE_ROCKET_PROJECTILE = ENTITY_TYPES.register("small_smoke_rocket",
        () -> EntityType.Builder.<SmallSmokeRocketProjectile>of(SmallSmokeRocketProjectile::new, MobCategory.MISC).sized(0.8f, 0.8f).fireImmune().clientTrackingRange(16).updateInterval(1).build("small_smoke_rocket"));
    public static final DeferredHolder<Item, SmallSmokeRocketItem> SMALL_SMOKE_ROCKET_ITEM = ITEMS.register("small_smoke_rocket", () -> new SmallSmokeRocketItem(new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<BigFlakRocketProjectile>> BIG_FLAK_ROCKET_PROJECTILE = ENTITY_TYPES.register("big_flak_rocket",
        () -> EntityType.Builder.<BigFlakRocketProjectile>of(BigFlakRocketProjectile::new, MobCategory.MISC).sized(0.8f, 0.8f).fireImmune().clientTrackingRange(16).updateInterval(1).build("big_flak_rocket"));
    public static final DeferredHolder<Item, BigFlakRocketItem> BIG_FLAK_ROCKET_ITEM = ITEMS.register("big_flak_rocket", () -> new BigFlakRocketItem(new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<BigClusterRocketProjectile>> BIG_CLUSTER_ROCKET_PROJECTILE = ENTITY_TYPES.register("big_cluster_rocket",
        () -> EntityType.Builder.<BigClusterRocketProjectile>of(BigClusterRocketProjectile::new, MobCategory.MISC).sized(0.8f, 0.8f).fireImmune().clientTrackingRange(16).updateInterval(1).build("big_cluster_rocket"));
    public static final DeferredHolder<Item, BigClusterRocketItem> BIG_CLUSTER_ROCKET_ITEM = ITEMS.register("big_cluster_rocket", () -> new BigClusterRocketItem(new Item.Properties()));
    public static final DeferredHolder<Item, Item> ROCKET_PROPELLANT_MIXTURE = ITEMS.register("rocket_propellant_mixture",
        () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> SOLID_ROCKET_PROPELLANT = ITEMS.register("solid_rocket_propellant",
        () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> SMALL_ROCKET_PROPELLANT = ITEMS.register("small_rocket_propellant",
        () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> MEDIUM_ROCKET_PROPELLANT = ITEMS.register("medium_rocket_propellant",
        () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> LARGE_ROCKET_PROPELLANT = ITEMS.register("large_rocket_propellant",
        () -> new Item(new Item.Properties()));

    public static final DeferredHolder<Item, FuzedProjectileBlockItem> FLAK_SHELL_ITEM = ITEMS.register("flak_shell",
        () -> new FuzedProjectileBlockItem(FLAK_SHELL.get(), new Item.Properties())
    );
    public static final DeferredHolder<Item, FuzedProjectileBlockItem> HEAVY_HE_SHELL_ITEM = ITEMS.register("heavy_he_shell",
        () -> new FuzedProjectileBlockItem(HEAVY_HE_SHELL.get(), new Item.Properties())
    );
    public static final DeferredHolder<Item, FuzedProjectileBlockItem> HEAT_SHELL_ITEM = ITEMS.register("heat_shell",
        () -> new FuzedProjectileBlockItem(HEAT_SHELL.get(), new Item.Properties())
    );
    public static final DeferredHolder<Item, net.minecraft.world.item.BlockItem> BIG_ROCKET_RAIL_ITEM = ITEMS.register("big_rocket_rail",
        () -> new net.minecraft.world.item.BlockItem(BIG_ROCKET_RAIL.get(), new Item.Properties())
    );
    public static final DeferredHolder<Item, net.minecraft.world.item.BlockItem> BIG_ROCKET_RAIL_BREECH_ITEM = ITEMS.register("big_rocket_rail_breech",
        () -> new net.minecraft.world.item.BlockItem(BIG_ROCKET_RAIL_BREECH.get(), new Item.Properties())
    );
    public static final DeferredHolder<Item, BigHERocketItem> BIG_HE_ROCKET_ITEM = ITEMS.register("big_he_rocket",
        () -> new BigHERocketItem(new Item.Properties())
    );
    public static final DeferredHolder<Item, BigAPRocketItem> BIG_AP_ROCKET_ITEM = ITEMS.register("big_ap_rocket",
        () -> new BigAPRocketItem(new Item.Properties())
    );
    public static final DeferredHolder<Item, BigHEATRocketItem> BIG_HEAT_ROCKET_ITEM = ITEMS.register("big_heat_rocket",
        () -> new BigHEATRocketItem(new Item.Properties())
    );

    public static void register(IEventBus modEventBus) {
        PARTICLES.register(modEventBus);
        // Native registry aliases preserve old stacks, placed blocks and in-flight entities.
        var oldHesh = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.cbcatfix.CbcatFix.MOD_ID, "hesh_shell");
        var replacement = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.cbcatfix.CbcatFix.MOD_ID, "heavy_he_shell");
        BLOCKS.addAlias(oldHesh, replacement);
        ITEMS.addAlias(oldHesh, replacement);
        ENTITY_TYPES.addAlias(oldHesh, replacement);
        com.cbcatfix.rocket.LauncherModules.register(modEventBus);
        ClusterPayload.registerItems();
        registerRocketVariants(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        modEventBus.addListener(CbcatFixMunitions::commonSetup);
    }

    private static void registerRocketVariants(IEventBus bus) {
        registerRocketVariants(bus, "medium_flak_rocket", MediumFlakRocketItem::new, () -> HEAVY_FLAK_ITEM.get());
        registerRocketVariants(bus, "big_cluster_rocket", BigClusterRocketItem::new, () -> com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.asItem());
        registerRocketVariants(bus, "big_flak_rocket", BigFlakRocketItem::new, () -> FLAK_SHELL_ITEM.get());
        registerRocketVariants(bus, "small_smoke_rocket", SmallSmokeRocketItem::new, () -> com.dsvv.cbcat.registry.ItemRegister.HA_SMOKE_ITEM.get());
        registerRocketVariants(bus, "ap_rocket", com.dsvv.cbcat.cannon.rocketpod.munitions.ap_rocket.AP_RocketItem::new,
            () -> rbasamoyai.createbigcannons.index.CBCItems.AP_AUTOCANNON_ROUND.get());
        registerRocketVariants(bus, "flak_rocket", com.dsvv.cbcat.cannon.rocketpod.munitions.flak_rocket.Flak_RocketItem::new,
            () -> rbasamoyai.createbigcannons.index.CBCItems.FLAK_AUTOCANNON_ROUND.get());
        registerRocketVariants(bus, "he_rocket", com.dsvv.cbcat.cannon.rocketpod.munitions.he_rocket.HE_RocketItem::new,
            () -> com.dsvv.cbcat.registry.ItemRegister.HE_ITEM.get());
        registerRocketVariants(bus, "hei_rocket", com.dsvv.cbcat.cannon.rocketpod.munitions.hei_rocket.HEI_RocketItem::new,
            () -> com.dsvv.cbcat.registry.ItemRegister.HEI_ITEM.get());
        registerRocketVariants(bus, "medium_ap_rocket", com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_ap_rocket.APMediumRocketItem::new,
            () -> com.dsvv.cbcat.registry.ItemRegister.HA_AP_ITEM.get());
        registerRocketVariants(bus, "medium_he_rocket", com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_he_rocket.HEMediumRocketItem::new,
            () -> com.dsvv.cbcat.registry.ItemRegister.HA_HE_ITEM.get());
        registerRocketVariants(bus, "medium_hef_rocket", com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_hef_rocket.HEFMediumRocketItem::new,
            () -> com.dsvv.cbcat.registry.ItemRegister.HA_HEF_ITEM.get());
        registerRocketVariants(bus, "medium_heat_rocket", com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_heat_rocket.HEATMediumRocketItem::new,
            () -> com.dsvv.cbcat.registry.ItemRegister.HA_HEAT_ITEM.get());
        registerRocketVariants(bus, "big_ap_rocket", BigAPRocketItem::new,
            () -> rbasamoyai.createbigcannons.index.CBCBlocks.AP_SHOT.asItem());
        registerRocketVariants(bus, "big_he_rocket", BigHERocketItem::new, () -> rbasamoyai.createbigcannons.index.CBCBlocks.HE_SHELL.asItem());
        registerRocketVariants(bus, "big_heat_rocket", BigHEATRocketItem::new, () -> HEAT_SHELL_ITEM.get());
    }

    private static void registerRocketVariants(IEventBus bus, String path,
            java.util.function.Function<Item.Properties, ? extends Item> factory,
            java.util.function.Supplier<Item> warhead) {
        var doubleFuel = ITEMS.register(path + "_double_fuel", () -> factory.apply(new Item.Properties()));
        var doublePayload = ITEMS.register(path + "_double_payload", () -> factory.apply(new Item.Properties()));
        // Resolve ammunition only after all item registries are ready. Defaults apply to /give,
        // recipes and creative stacks alike, without adding a second rocket identity system.
        bus.addListener((net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) -> {
            for (int count = 1; count <= 2; count++) {
                var item = count == 1 ? doubleFuel.get() : doublePayload.get();
                var payload = net.minecraft.world.item.component.ItemContainerContents.fromItems(
                    java.util.List.of(new net.minecraft.world.item.ItemStack(warhead.get(), count)));
                var data = new net.minecraft.nbt.CompoundTag();
                data.putBoolean("CbcatFixAssemblyFuel", true);
                data.putBoolean("CbcatFixLightweight", false);
                event.modify(item, patch -> patch
                    .set(rbasamoyai.createbigcannons.index.CBCDataComponents.PROJECTILE, payload)
                    .set(com.dsvv.cbcat.registry.DataComponentRegistry.ROCKET_FUEL, (byte) 127)
                    .set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(data)));
            }
        });
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            MunitionPropertiesHandler.registerProjectileHandler(FLAK_FRAGMENT_BURST.get(), CBCMunitionPropertiesHandlers.PROJECTILE_BURST);
            MunitionPropertiesHandler.registerProjectileHandler(HEAVY_FLAK_PROJECTILE.get(), CBCMunitionPropertiesHandlers.INERT_AUTOCANNON_PROJECTILE);
            MunitionPropertiesHandler.registerProjectileHandler(FLAK_SHELL_PROJECTILE.get(), CBCMunitionPropertiesHandlers.COMMON_SHELL_BIG_CANNON_PROJECTILE);
            MunitionPropertiesHandler.registerProjectileHandler(HEAVY_HE_SHELL_PROJECTILE.get(), CBCMunitionPropertiesHandlers.COMMON_SHELL_BIG_CANNON_PROJECTILE);
            MunitionPropertiesHandler.registerProjectileHandler(HEAT_SHELL_PROJECTILE.get(), CBCMunitionPropertiesHandlers.COMMON_SHELL_BIG_CANNON_PROJECTILE);
            MunitionPropertiesHandler.registerProjectileHandler(ROCKET_BLOCK_PROJECTILE.get(), CBCMunitionPropertiesHandlers.COMMON_SHELL_BIG_CANNON_PROJECTILE);
        });
    }

}
