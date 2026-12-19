package com.cbcatfix.rocket;

import com.cbcatfix.CbcatFix;
import com.cbcatfix.munitions.CbcatFixMunitions;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;
import java.util.function.Supplier;

public final class RadioMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, CbcatFix.MOD_ID);
    public static final Supplier<MenuType<RadioMenu>> TYPE = MENUS.register("module_radio", () ->
        IMenuTypeExtension.create((id, inv, data) -> new RadioMenu(id, inv.player, null,
            data.readOptional(GlobalPos.STREAM_CODEC).orElse(null), ItemStack.STREAM_CODEC.decode(data))));
    private final Player owner;
    private final InteractionHand hand;
    private final ItemStack original;
    private final ItemStack initial;
    private final GlobalPos computer;
    private final DataSlot status = DataSlot.standalone();

    public static void register(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener((RegisterPayloadHandlersEvent event) ->
            event.registrar("1")
                .playToServer(Save.TYPE, Save.CODEC, (packet, context) -> packet.handle(context.player()))
                .playToServer(SaveNodes.TYPE, SaveNodes.CODEC, (packet, context) -> packet.handle(context.player())));
        if (ModuleRadio.available()) {
            bus.addListener(RadioTelemetry::register);
            NeoForge.EVENT_BUS.addListener(RadioLink::publish);
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> RadioLink.clear());
        }
    }

    public record Save(int menuId, int channel, String program, boolean unlink) implements CustomPacketPayload {
        static final Type<Save> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CbcatFix.MOD_ID, "save_module"));
        static final StreamCodec<ByteBuf, Save> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Save::menuId, ByteBufCodecs.VAR_INT, Save::channel,
            ByteBufCodecs.stringUtf8(ModuleScript.MAX_LENGTH), Save::program, ByteBufCodecs.BOOL, Save::unlink,
            Save::new);

        public void handle(Player player) {
            if (player.containerMenu instanceof RadioMenu menu && menu.containerId == menuId) {
                menu.save(player, this);
            }
        }

        @Override public Type<Save> type() { return TYPE; }
    }

    public record SaveNodes(int menuId, int channel, CompoundTag graph, boolean unlink) implements CustomPacketPayload {
        static final Type<SaveNodes> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CbcatFix.MOD_ID, "save_module_nodes"));
        public static final StreamCodec<ByteBuf, SaveNodes> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SaveNodes::menuId, ByteBufCodecs.VAR_INT, SaveNodes::channel,
            ByteBufCodecs.compoundTagCodec(() -> NbtAccounter.create(196608)), SaveNodes::graph,
            ByteBufCodecs.BOOL, SaveNodes::unlink, SaveNodes::new);

        public void handle(Player player) {
            if (player.containerMenu instanceof RadioMenu menu && menu.containerId == menuId) {
                menu.saveNodes(player, this);
            }
        }

        @Override public Type<SaveNodes> type() { return TYPE; }
    }

    private RadioMenu(int id, Player owner, InteractionHand hand, GlobalPos computer, ItemStack initial) {
        super(TYPE.get(), id);
        this.owner = owner;
        this.hand = hand;
        this.computer = computer;
        this.initial = initial;
        original = hand == null ? ItemStack.EMPTY : owner.getItemInHand(hand);
        addDataSlot(status);
    }

    static void open(Player player, InteractionHand hand, GlobalPos target) {
        if (!ModuleRadio.available() || !player.mayBuild()) return;
        ItemStack module = moduleOf(player.getItemInHand(hand));
        if (!module.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get())) return;
        GlobalPos binding = target != null ? target : module.get(RocketComponents.COMPUTER_BINDING.get());
        player.openMenu(new SimpleMenuProvider((id, inv, owner) -> new RadioMenu(id, owner, hand, binding, module),
            Component.translatable("gui.cbcatfix.radio.title")), data -> {
                data.writeOptional(Optional.ofNullable(binding), GlobalPos.STREAM_CODEC);
                ItemStack.STREAM_CODEC.encode(data, module);
            });
    }

    private static ItemStack moduleOf(ItemStack held) {
        return held.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get()) ? held.copyWithCount(1) : RocketControlModule.installed(held);
    }

    public GlobalPos computer() { return computer; }
    public CompoundTag graph() { return initial.getOrDefault(RocketComponents.GRAPH.get(), CustomData.EMPTY).copyTag(); }
    public int channel() { return initial.getOrDefault(RocketComponents.RADIO_CHANNEL.get(), 0); }
    public String program() { return initial.getOrDefault(RocketComponents.PROGRAM.get(), ""); }

    public Component reception() {
        var command = ModuleRadio.command(status.get());
        if (command != null) return Component.translatable("gui.cbcatfix.radio.received", command.message);
        return Component.translatable("gui.cbcatfix.radio." + switch (status.get()) {
            case ModuleRadio.OFFLINE -> "offline";
            case ModuleRadio.JAMMED -> "jammed";
            case ModuleRadio.NUMBER -> "number";
            case ModuleRadio.OTHER -> "unknown";
            default -> "silent";
        });
    }

    @Override public boolean stillValid(Player player) {
        return hand == null || (player == owner && player.mayBuild() && player.getItemInHand(hand) == original
            && ItemStack.isSameItemSameComponents(moduleOf(original), initial));
    }

    @Override public void broadcastChanges() {
        if (hand != null && ModuleRadio.available()) {
            status.set(RadioLink.preview(owner.level(), owner.blockPosition(), channel(), computer));
        }
        super.broadcastChanges();
    }

    private boolean canSave(Player player, int channel) {
        return hand != null && ModuleRadio.available() && stillValid(player) && channel >= 0 && channel <= 255;
    }

    private void save(Player player, Save packet) {
        if (!canSave(player, packet.channel()) || initial.has(RocketComponents.GRAPH.get())
            || ModuleScript.errorLine(packet.program()) != 0) return;
        ItemStack updated = initial.copy();
        if (packet.program().isBlank()) updated.remove(RocketComponents.PROGRAM.get());
        else updated.set(RocketComponents.PROGRAM.get(), packet.program());
        commit(player, updated, packet.channel(), packet.unlink());
    }

    private void saveNodes(Player player, SaveNodes packet) {
        if (!canSave(player, packet.channel())) return;
        ItemStack updated = initial.copy();
        if (packet.graph().isEmpty()) {
            updated.remove(RocketComponents.GRAPH.get());
        } else {
            var graph = new ModuleGraph(packet.graph());
            if (!graph.error().isEmpty()) {
                player.displayClientMessage(Component.translatable("gui.cbcatfix.radio." + graph.error()), true);
                return;
            }
            updated.set(RocketComponents.GRAPH.get(), CustomData.of(graph.snapshot()));
        }
        updated.remove(RocketComponents.PROGRAM.get());
        commit(player, updated, packet.channel(), packet.unlink());
    }

    private void commit(Player player, ItemStack updated, int channel, boolean unlink) {
        updated.remove(RocketComponents.BINDING.get());
        if (unlink || computer == null) updated.remove(RocketComponents.COMPUTER_BINDING.get());
        else updated.set(RocketComponents.COMPUTER_BINDING.get(), computer);
        updated.set(RocketComponents.RADIO_CHANNEL.get(), channel);
        if (!ItemStack.isSameItemSameComponents(initial, updated)) RocketControlModule.store(player, hand, updated);
        player.closeContainer();
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
