package com.cbcatfix.rocket;

import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;

public final class RocketControlModule extends Item {
    static final ResourceLocation COMPUTER = ResourceLocation.parse("radiologistics:main_computer");
    private static final ResourceLocation RADAR = ResourceLocation.parse("create_radar:network_filterer");

    public static void bind(PlayerInteractEvent.RightClickBlock event) {
        if (!integrationAvailable() || !event.getEntity().mayBuild()) return;
        var level = event.getLevel();
        var pos = event.getPos();
        var block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        boolean computer = COMPUTER.equals(block);
        if (!computer && !RADAR.equals(block)) return;
        ItemStack held = event.getItemStack();
        boolean standalone = held.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
        ItemStack module = standalone ? held.copyWithCount(1) : installed(held);
        if (!module.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        if (level.isClientSide()) return;
        if (computer) {
            RadioMenu.open(event.getEntity(), event.getHand(), GlobalPos.of(level.dimension(), pos));
            return;
        }
        var binding = GlobalPos.of(level.dimension(), pos);
        var selected = RocketComponents.BINDING.get();
        var previous = RocketComponents.COMPUTER_BINDING.get();
        if (!binding.equals(module.get(selected)) || module.has(previous) || module.has(RocketComponents.RADIO_CHANNEL.get())) {
            module.remove(RocketComponents.RADIO_CHANNEL.get());
            module.remove(previous);
            module.set(selected, binding);
            store(event.getEntity(), event.getHand(), module);
        }
        event.getEntity().displayClientMessage(bindingLabel(module), true);
    }

    static void store(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, ItemStack module) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack result = module;
        if (!held.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get())) {
            result = held.copyWithCount(1);
            result.set(RocketComponents.SOCKET.get(), ItemContainerContents.fromItems(List.of(module)));
        }
        if (held.getCount() == 1) player.setItemInHand(hand, result);
        else {
            held.shrink(1);
            if (!player.addItem(result)) player.drop(result, false);
        }
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (!ModList.get().isLoaded("radiologistics") || !player.mayBuild()) return super.use(level, player, hand);
        if (!level.isClientSide()) RadioMenu.open(player, hand, null);
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    public static net.minecraft.network.chat.MutableComponent bindingLabel(ItemStack module) {
        Integer channel = module.get(RocketComponents.RADIO_CHANNEL.get());
        if (channel != null) {
            var label = Component.translatable("tooltip.cbcatfix.control_module.radio", channel);
            var computer = module.get(RocketComponents.COMPUTER_BINDING.get());
            if (computer != null) label.append(" · ").append(computer.pos().toShortString());
            if (module.has(RocketComponents.GRAPH.get())) label.append(" · ").append(Component.translatable("gui.cbcatfix.radio.nodes"));
            else if (module.has(RocketComponents.PROGRAM.get())) label.append(" · ").append(Component.translatable("gui.cbcatfix.radio.program"));
            return label;
        }
        boolean computer = module.has(RocketComponents.COMPUTER_BINDING.get());
        var binding = module.get(computer ? RocketComponents.COMPUTER_BINDING.get() : RocketComponents.BINDING.get());
        if (binding == null) return Component.translatable("tooltip.cbcatfix.control_module.unlinked");
        return Component.translatable(computer ? "tooltip.cbcatfix.control_module.computer" : "tooltip.cbcatfix.control_module.linked", binding.dimension().location().toString(),
            binding.pos().toShortString());
    }

    public RocketControlModule() { super(new Properties()); }

    public static boolean integrationAvailable() { return ModList.get().isLoaded("create_radar") || ModList.get().isLoaded("radiologistics"); }

    public static ItemStack installed(ItemStack rocket) {
        return rocket.getOrDefault(RocketComponents.SOCKET.get(), ItemContainerContents.EMPTY).copyOne();
    }

    /** The caller has selected one rocket and verified the green attachment zone. */
    public static boolean interact(ItemStack rocket, ItemStack held, net.minecraft.world.entity.player.Player player) {
        if (rocket.isEmpty() || !player.mayBuild() || player.isShiftKeyDown()) return false;
        ItemStack module = installed(rocket);
        if (held.is(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get()) && module.isEmpty()) {
            if (!player.level().isClientSide()) {
                RocketComponents.setAttachment(rocket, RocketComponents.SOCKET.get(), held);
                held.consume(1, player);
            }
            return true;
        }
        if (module.isEmpty() || (!held.isEmpty() && !com.simibubi.create.AllItems.WRENCH.isIn(held))) return false;
        if (!player.level().isClientSide()) {
            rocket.remove(RocketComponents.SOCKET.get());
            if (!player.addItem(module)) player.drop(module, false);
        }
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add((integrationAvailable() ? bindingLabel(stack) : Component.translatable("tooltip.cbcatfix.control_module.inactive"))
            .withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
