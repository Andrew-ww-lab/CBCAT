package com.cbcatfix.rocket;

import com.cbcatfix.CbcatFix;
import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class RadioMenu extends AbstractContainerMenu {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, CbcatFix.MOD_ID);
    public static final Supplier<MenuType<RadioMenu>> TYPE = MENUS.register("module_radio", () ->
        new MenuType<>((id, inv) -> new RadioMenu(id, inv.player, null), FeatureFlags.VANILLA_SET));
    private final Player owner;
    private final InteractionHand hand;
    private final ItemStack original;
    private final DataSlot channel = DataSlot.standalone();
    private final DataSlot status = DataSlot.standalone();

    private RadioMenu(int id, Player owner, InteractionHand hand) {
        super(TYPE.get(), id);
        this.owner = owner;
        this.hand = hand;
        original = hand == null ? ItemStack.EMPTY : owner.getItemInHand(hand);
        channel.set(module().getOrDefault(RocketComponents.RADIO_CHANNEL.get(), -1));
        addDataSlot(channel);
        addDataSlot(status);
    }

    static void open(Player player, InteractionHand hand) {
        player.openMenu(new SimpleMenuProvider((id, inv, owner) -> new RadioMenu(id, owner, hand),
            Component.translatable("gui.cbcatfix.radio.title")));
    }

    private ItemStack module() {
        return original.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get()) ? original : RocketControlModule.installed(original);
    }

    public int channel() { return channel.get(); }

    public Component reception() {
        var command = ModuleRadio.command(status.get());
        if (command != null) return Component.translatable("gui.cbcatfix.radio.received", command.message);
        return Component.translatable("gui.cbcatfix.radio." + (channel() < 0 ? "untuned" :
            switch (status.get()) {
                case ModuleRadio.JAMMED -> "jammed";
                case ModuleRadio.OTHER -> "unknown";
                default -> "silent";
            }));
    }

    @Override public boolean stillValid(Player player) {
        return hand == null || (player == owner && player.mayBuild() && player.getItemInHand(hand) == original
            && module().is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get()));
    }

    @Override public void broadcastChanges() {
        if (hand != null && channel() >= 0)
            status.set(ModuleRadio.receive(owner.level(), owner.blockPosition(), channel()));
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (hand == null || id < 0 || id > 255 || !stillValid(player)) return false;
        if (id != channel()) {
            var updated = module().copyWithCount(1);
            updated.remove(RocketComponents.BINDING.get());
            updated.remove(RocketComponents.COMPUTER_BINDING.get());
            updated.set(RocketComponents.RADIO_CHANNEL.get(), id);
            RocketControlModule.store(player, hand, updated);
        }
        player.closeContainer();
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
