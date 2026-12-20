package com.cbcatfix.rocket;

import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class RocketFootprint {
    private RocketFootprint() {
    }

    static boolean canPlace(Level level, BlockPos root, Direction facing, RocketBalance.Tier tier) {
        if (!facing.getAxis().isHorizontal()) {
            return false;
        }
        for (int segment = 1; segment < (int) RocketGeometry.bodyLength(tier); segment++) {
            BlockPos position = root.relative(facing, segment);
            BlockState state = level.getBlockState(position);
            if (state.is(CbcatFixMunitions.ROCKET_BODY_EXTENSION.get())) {
                boolean belongsToThisRocket = RocketTargetResolver.findRoot(level, position)
                    .map(existing -> existing.pos().equals(root))
                    .orElse(false);
                if (!belongsToThisRocket) {
                    return false;
                }
            } else if (!state.canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    static void place(Level level, BlockPos root, Direction facing, RocketBalance.Tier tier) {
        BlockState extension = extension(level.getBlockState(root), facing, tier);
        for (int segment = 1; segment < (int) RocketGeometry.bodyLength(tier); segment++) {
            level.setBlock(root.relative(facing, segment), extension, 11);
        }
    }

    private static BlockState extension(BlockState root, Direction facing, RocketBalance.Tier tier) {
        return CbcatFixMunitions.ROCKET_BODY_EXTENSION.get().defaultBlockState()
            .setValue(RocketBodyExtensionBlock.FACING, facing)
            .setValue(RocketBodyExtensionBlock.TIER, tier.ordinal())
            .setValue(RocketBodyExtensionBlock.INDEPENDENT,
                root.hasProperty(RocketBlock.INDEPENDENT) && root.getValue(RocketBlock.INDEPENDENT));
    }

    static void fillGaps(Level level, BlockPos root, BlockState state) {
        Direction facing = state.getValue(RocketBlock.FACING);
        RocketBalance.Tier tier = RocketBlock.tier(state);
        for (int segment = 1; segment < RocketGeometry.bodyLength(tier); segment++) {
            BlockPos position = root.relative(facing, segment);
            BlockState current = level.getBlockState(position);
            if (current.isAir()) level.setBlock(position, extension(state, facing, tier), 11);
            else if (!matches(current, facing, tier)) break;
        }
    }

    static boolean matches(BlockState state, Direction facing, RocketBalance.Tier tier) {
        return state.is(CbcatFixMunitions.ROCKET_BODY_EXTENSION.get())
            && state.getValue(RocketBodyExtensionBlock.FACING) == facing && RocketBlock.tier(state) == tier;
    }

    static void remove(Level level, BlockPos root, Direction facing, RocketBalance.Tier tier) {
        for (int segment = 1; segment < (int) RocketGeometry.bodyLength(tier); segment++) {
            BlockPos position = root.relative(facing, segment);
            BlockState state = level.getBlockState(position);
            if (state.getBlock() instanceof RocketBlock) break;
            if (matches(state, facing, tier)) level.removeBlock(position, false);
        }
    }
}
