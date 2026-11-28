package com.cbcatfix.mixin;

import com.cbcatfix.rocket.RocketMounts;
import com.dsvv.cbcat.cannon.rocketpod.RocketPodBlock;
import com.dsvv.cbcat.cannon.medium_rocketpod.MediumRocketPodBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.cannons.ICannonBlockEntity;
import rbasamoyai.createbigcannons.crafting.welding.WeldableBlock;

@Mixin(value = {RocketPodBlock.class, MediumRocketPodBlock.class}, remap = false)
public interface PodWeldingMixin {
    @Inject(method = "onRemoveCannon", at = @At("HEAD"))
    private void cbcatfix$clearRemovedJoint(BlockState state, Level level, BlockPos pos, BlockState replacement,
            boolean moving, org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        if (level.isClientSide() || state.is(replacement.getBlock()) ||
            (!(state.getBlock() instanceof RocketPodBlock) && RocketMounts.podSide(state) == 0)) return;
        for (Direction face : Direction.values()) {
            BlockPos neighbor = pos.relative(face);
            if (com.cbcatfix.rocket.PodWelds.compatible(state, level.getBlockState(neighbor), face)
                && level.getBlockEntity(neighbor) instanceof ICannonBlockEntity<?> other
                && other.cannonBehavior().isWeldedOn(face.getOpposite())) {
                other.cannonBehavior().setWelded(face.getOpposite(), false);
                other.cannonBehavior().setConnectedFace(face.getOpposite(), false);
                if (other instanceof com.simibubi.create.foundation.blockEntity.SmartBlockEntity blockEntity)
                    blockEntity.notifyUpdate();
            }
        }
    }

    @Inject(method = "canWeldSide", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$allowPodJoint(Level level, Direction face, BlockState state, BlockState other,
            BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        int size = RocketMounts.podSide(state);
        if (size != RocketMounts.podSide(other)) {
            result.setReturnValue(false);
            return;
        }
        if (size == 0 && !(state.getBlock() instanceof RocketPodBlock)) return;
        result.setReturnValue(com.cbcatfix.rocket.PodWelds.compatible(state, other, face) && ((WeldableBlock)state.getBlock()).isWeldable(state)
            && ((WeldableBlock)other.getBlock()).isWeldable(other)
            && level.getBlockEntity(pos) instanceof ICannonBlockEntity<?> first
            && level.getBlockEntity(pos.relative(face)) instanceof ICannonBlockEntity<?> second
            && !(first.cannonBehavior().isWeldedOn(face) && second.cannonBehavior().isWeldedOn(face.getOpposite())));
    }
}
