package com.cbcatfix.rocket;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A second BlockItem for the extension state, leaving the default block-to-item mapping on the end. */
public final class RocketRackSectionItem extends BlockItem {
    public RocketRackSectionItem(RocketRackBlock block) {
        super(block, new Item.Properties());
    }

    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {}

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var state = context.getLevel().getBlockState(context.getClickedPos());
        if (!(state.getBlock() instanceof RocketRackBlock) || context.isSecondaryUseActive()) {
            return super.useOn(context);
        }
        if (!state.is(getBlock())) return InteractionResult.FAIL;
        Extension extension = extension(context);
        if (extension != null) return place(extension.context());
        if (RocketRackBlock.rackAt(context.getLevel(), context.getClickedPos()) == null) return super.useOn(context);
        return InteractionResult.FAIL;
    }

    public record Extension(BlockPlaceContext context, BlockState state) {}

    /** The Create ghost and actual placement must agree even when aiming at an interior section. */
    @Nullable
    public Extension extension(UseOnContext context) {
        var level = context.getLevel();
        BlockPos hit = context.getClickedPos();
        BlockState previous = level.getBlockState(hit);
        if (context.isSecondaryUseActive() || !previous.is(getBlock()) || RocketRackBlock.rackAt(level, hit) == null) {
            return null;
        }
        var block = (RocketRackBlock) getBlock();
        Direction facing = previous.getValue(RocketRackBlock.FACING);
        var player = context.getPlayer();
        int distance = block.assembledLength(level, hit, previous, Integer.MAX_VALUE);
        BlockPos target = hit.relative(facing, distance);
        if (!level.isInWorldBounds(target) || !level.hasChunkAt(target) || !level.getWorldBorder().isWithinBounds(target)
            || level.getBlockState(target).hasBlockEntity()) return null;
        if (player != null && ((distance > 1 && !player.canInteractWithBlock(target, 1))
            || !level.mayInteract(player, target) || !player.mayUseItemAt(target, facing, context.getItemInHand()))) return null;
        var placement = BlockPlaceContext.at(new BlockPlaceContext(context), target, facing);
        if (!placement.getClickedPos().equals(target) || !placement.canPlace()) return null;
        BlockState section = getPlacementState(placement);
        return section == null ? null : new Extension(placement, section);
    }

    @Override
    @Nullable
    protected BlockState getPlacementState(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        BlockState previous = context.getLevel().getBlockState(context.getClickedPos().relative(facing.getOpposite()));
        boolean append = context.replacingClickedOnBlock() && !context.isSecondaryUseActive()
            && previous.is(getBlock()) && previous.getValue(RocketRackBlock.FACING) == facing;
        BlockState reference = append ? previous : getBlock().getStateForPlacement(context);
        if (reference == null) return null;
        BlockState section = RocketRackBlock.sectionOf(reference);
        return canPlace(context, section) ? section : null;
    }
}
