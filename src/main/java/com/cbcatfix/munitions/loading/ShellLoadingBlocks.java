package com.cbcatfix.munitions.loading;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.*;
import net.neoforged.bus.api.IEventBus;
import com.cbcatfix.munitions.CbcatFixMunitions;

public final class ShellLoadingBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, "cbcatfix");
    public static final Map<String, DeferredHolder<Block, ? extends Block>> BACKENDS = new LinkedHashMap<>();
    public static void register(IEventBus bus) {
        for (String shell : List.of("heat_shell", "heavy_he_shell", "flak_shell", "createbigcannons:drop_mortar_shell")) {
            for (String mode : List.of("charged", "caseless")) {
                var holder = BLOCKS.register(shell.replace(":", "_") + "_" + mode + "_adapter", () -> new LoadedShellBlock(
                    BlockBehaviour.Properties.of().strength(2).lootFrom(() -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                        net.minecraft.resources.ResourceLocation.parse(shell.contains(":") ? shell : "cbcatfix:" + shell))), shell, mode));
                BACKENDS.put((shell.contains(":") ? shell : "cbcatfix:" + shell) + "/" + mode, holder);
            }
        }
        for(String mode:List.of("charged","caseless")) BACKENDS.put("createbigcannons:mortar_stone/"+mode,
            BLOCKS.register("mortar_stone_"+mode+"_adapter",()->new LoadedInertShellBlock(BlockBehaviour.Properties.of().strength(2)
                .lootFrom(rbasamoyai.createbigcannons.index.CBCBlocks.MORTAR_STONE),mode.equals("charged"))));
        BLOCKS.register(bus);
        bus.addListener((net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent event) ->
            event.modify(com.dsvv.cbcat.registry.BlockEntityRegister.FUZED_PROJECTILE_CARTRIDGE_BLOCK_ENTITY.get(),
                BACKENDS.values().stream().map(DeferredHolder::get).filter(block -> block instanceof LoadedShellBlock).toArray(Block[]::new)));
        bus.addListener((net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent event) ->
            event.modify(com.dsvv.cbcat.registry.BlockEntityRegister.PROJECTILE_CARTRIDGE_BLOCK_ENTITY.get(),
                BACKENDS.values().stream().map(DeferredHolder::get).filter(block -> block instanceof LoadedInertShellBlock).toArray(Block[]::new)));
    }
}
