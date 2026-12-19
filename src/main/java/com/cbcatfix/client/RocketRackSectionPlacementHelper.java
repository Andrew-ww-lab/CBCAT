package com.cbcatfix.client;

import com.cbcatfix.rocket.RocketRackBlock;
import com.cbcatfix.rocket.RocketRackSectionItem;
import java.util.function.Predicate;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class RocketRackSectionPlacementHelper implements IPlacementHelper {
    @Override public Predicate<ItemStack> getItemPredicate() {
        return stack -> stack.getItem() instanceof RocketRackSectionItem;
    }

    @Override public Predicate<BlockState> getStatePredicate() {
        return state -> state.getBlock() instanceof RocketRackBlock;
    }

    @Override public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult hit) {
        return getOffset(player, level, state, pos, hit, player.getMainHandItem());
    }

    @Override public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos,
                                               BlockHitResult hit, ItemStack held) {
        if (!(held.getItem() instanceof RocketRackSectionItem item)) return PlacementOffset.fail();
        var hand = held == player.getOffhandItem() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var extension = item.extension(new UseOnContext(player, hand, hit));
        if (extension == null) return PlacementOffset.fail();
        return PlacementOffset.success(extension.context().getClickedPos()).withGhostState(extension.state());
    }
}
