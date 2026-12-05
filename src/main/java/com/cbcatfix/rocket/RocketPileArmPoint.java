package com.cbcatfix.rocket;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The exposed slot is always the last rocket placed in the pile. */
final class RocketPileArmPoint extends ArmInteractionPoint {
    static final class Type extends ArmInteractionPointType {
        @Override public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return state.getBlock() instanceof RocketBlock || state.getBlock() instanceof RocketBodyExtensionBlock;
        }

        @Override public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new RocketPileArmPoint(this, level, pos, state);
        }
    }

    private RocketPileArmPoint(Type type, Level level, BlockPos pos, BlockState state) {
        super(type, level, pos, state);
        mode = Mode.TAKE;
    }

    @Override public void cycleMode() {
        // Piles are pickup points. The player places rockets in them.
    }

    @Override public int getSlotCount(ArmBlockEntity arm) {
        return 1;
    }

    @Override public ItemStack insert(ArmBlockEntity arm, ItemStack stack, boolean simulate) {
        return stack;
    }

    @Override public ItemStack extract(ArmBlockEntity arm, int slot, int amount, boolean simulate) {
        if (slot != 0 || amount <= 0) return ItemStack.EMPTY;
        var root = RocketTargetResolver.findRoot(level, pos).orElse(null);
        if (root == null) return ItemStack.EMPTY;
        var pile = root.blockEntity();
        var rockets = pile.getRockets();
        if (rockets.isEmpty()) return ItemStack.EMPTY;
        if (simulate) return rockets.getLast().copyWithCount(1);
        if (level.isClientSide()) return ItemStack.EMPTY;
        var taken = pile.removeRocket(rockets.size() - 1);
        if (rockets.isEmpty()) level.removeBlock(root.pos(), false);
        return taken;
    }
}
