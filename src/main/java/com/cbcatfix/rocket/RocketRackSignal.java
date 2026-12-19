package com.cbcatfix.rocket;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import static com.cbcatfix.rocket.RocketRackBlock.*;

/** Rebuild connectivity from loaded blocks on a redstone change. No global network or ticking list. */
final class RocketRackSignal {
    private RocketRackSignal() {}

    static void update(ServerLevel level, BlockPos start, boolean allowPulse) {
        BlockState initial = level.getBlockState(start);
        if (!(initial.getBlock() instanceof RocketRackBlock block) || rackAt(level, start) == null) return;
        Direction facing = initial.getValue(FACING);
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        var ends = new ArrayList<RocketRackBlockEntity>();
        queue.add(start.immutable());
        visited.add(start.immutable());
        boolean powered = false;
        boolean latched = false;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            BlockState current = level.getBlockState(pos);
            if (!powered) powered = level.hasNeighborSignal(pos);
            if (current.getValue(PART) == 0 && level.getBlockEntity(pos) instanceof RocketRackBlockEntity rack) {
                ends.add(rack);
                latched |= current.getValue(POWERED);
            }
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (visited.contains(next) || !level.hasChunkAt(next)) continue;
                BlockState other = level.getBlockState(next);
                if (!other.is(block) || other.getValue(FACING) != facing) continue;
                // Side contact joins parallel runs. Along the length, never cross a second end.
                if (side.getAxis() == facing.getAxis()) {
                    BlockState ahead = side == facing ? other : current;
                    if (ahead.getValue(PART) == 0 || current.getValue(MOUNT) != other.getValue(MOUNT)) continue;
                } else if (other.getValue(PART) != 0 && rackAt(level, next) == null) {
                    // A separately mounted extension cannot bridge two independent redstone groups.
                    visited.add(next);
                    continue;
                }
                visited.add(next);
                queue.addLast(next);
            }
        }

        // Latch every end before spawning, including empty racks. Multiple inputs share a single edge.
        for (var rack : ends) {
            BlockState state = rack.getBlockState();
            if (state.getValue(POWERED) != powered) {
                level.setBlock(rack.getBlockPos(), state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
            }
        }
        if (!allowPulse || !powered || latched || ends.isEmpty()) return;

        // The same end owns the group cursor no matter which section received the signal.
        ends.sort(Comparator.comparing(RocketRackBlockEntity::getBlockPos));
        var leader = ends.getFirst();
        int startIndex = leader.nextRack(ends.size());
        for (int i = 0; i < ends.size(); i++) {
            int index = (startIndex + i) % ends.size();
            if (ends.get(index).tryPulse()) {
                leader.setNextRack((index + 1) % ends.size());
                return;
            }
        }
    }
}
