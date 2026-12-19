package com.cbcatfix.rocket;

import com.cbcatfix.CbcatFix;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class RocketComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, CbcatFix.MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> SOCKET =
        COMPONENTS.register("control_module", () -> DataComponentType.<ItemContainerContents>builder()
            .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> BINDING =
        COMPONENTS.register("control_binding", () -> DataComponentType.<GlobalPos>builder()
            .persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> COMPUTER_BINDING =
        COMPONENTS.register("computer_binding", () -> DataComponentType.<GlobalPos>builder()
            .persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PROPELLANT =
        COMPONENTS.register("propellant_count", () -> DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(1, 7)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RADIO_CHANNEL =
        COMPONENTS.register("radio_channel", () -> DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(0, 255)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> GRAPH =
        COMPONENTS.register("module_graph", () -> DataComponentType.<CustomData>builder()
            .persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> PROGRAM =
        COMPONENTS.register("module_program", () -> DataComponentType.<String>builder()
            .persistent(Codec.string(0, ModuleScript.MAX_LENGTH))
            .networkSynchronized(ByteBufCodecs.stringUtf8(ModuleScript.MAX_LENGTH)).build());

    static void setAttachment(ItemStack rocket, DataComponentType<ItemContainerContents> type, ItemStack item) {
        // Restore the item default so an unfuzed rocket stacks with untouched ammunition.
        rocket.set(type, item.isEmpty() ? rocket.getPrototype().get(type)
            : ItemContainerContents.fromItems(List.of(item.copyWithCount(1))));
    }

    private RocketComponents() {}
}
