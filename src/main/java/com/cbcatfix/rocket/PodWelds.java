package com.cbcatfix.rocket;

import com.dsvv.cbcat.cannon.medium_rocketpod.MediumRocketPodBlock;
import com.dsvv.cbcat.cannon.rocketpod.RocketPodBlock;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import rbasamoyai.createbigcannons.cannons.ICannonBlockEntity;

public final class PodWelds {
    private PodWelds() {}

    public static boolean compatible(BlockState first, BlockState second, Direction face) {
        boolean firstBreech;
        boolean secondBreech;
        if (first.getBlock() instanceof RocketPodBlock a && second.getBlock() instanceof RocketPodBlock b) {
            if (a.getAutocannonMaterial() != b.getAutocannonMaterial()) return false;
            if (sideJoint(first, second, face)) return true;
            if (!a.canConnectToSide(first, face) || !b.canConnectToSide(second, face.getOpposite())) return false;
            firstBreech = a.isBreechMechanism(first);
            secondBreech = b.isBreechMechanism(second);
        } else if (RocketMounts.podSide(first) > 0 && RocketMounts.podSide(first) == RocketMounts.podSide(second)
            && first.getBlock() instanceof MediumRocketPodBlock a && second.getBlock() instanceof MediumRocketPodBlock b) {
            if (RocketMounts.podSide(first) == 3 && sideJoint(first, second, face)) return true;
            if (!a.canConnectToSide(first, face) || !b.canConnectToSide(second, face.getOpposite())) return false;
            firstBreech = a.isBreechMechanism(first);
            secondBreech = b.isBreechMechanism(second);
        } else return false;
        return !(firstBreech && secondBreech)
            && (!firstBreech || first.getValue(BlockStateProperties.FACING) == face)
            && (!secondBreech || second.getValue(BlockStateProperties.FACING) == face.getOpposite());
    }

    private static boolean sideJoint(BlockState first, BlockState second, Direction face) {
        Direction forward = first.getValue(BlockStateProperties.FACING);
        return forward.getAxis() == second.getValue(BlockStateProperties.FACING).getAxis()
            && face.getAxis() == LauncherAssembly.right(forward).getAxis();
    }

    public static boolean hasSideWeld(Level level, BlockPos root, Direction forward, int length, Direction side) {
        for (int i = 0; i < length; i++) {
            BlockPos section = root.relative(forward, i);
            if (attached(level.getBlockState(section), level, section, side) == CheckResult.SUCCESS) return true;
        }
        return false;
    }

    public static CheckResult attached(BlockState state, Level level, BlockPos pos, Direction face) {
        if (!(state.getBlock() instanceof RocketPodBlock) && RocketMounts.podSide(state) == 0) return CheckResult.PASS;
        BlockPos neighbor = pos.relative(face);
        if (compatible(state, level.getBlockState(neighbor), face)
            && level.getBlockEntity(pos) instanceof ICannonBlockEntity<?> first
            && level.getBlockEntity(neighbor) instanceof ICannonBlockEntity<?> second
            && first.cannonBehavior().isWeldedOn(face) && second.cannonBehavior().isWeldedOn(face.getOpposite()))
            return CheckResult.of(true);
        return CheckResult.PASS;
    }
}
