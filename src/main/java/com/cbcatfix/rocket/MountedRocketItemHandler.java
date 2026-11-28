package com.cbcatfix.rocket;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;

/** Automation accesses the same individual stacks that players see and launch. */
public record MountedRocketItemHandler(BlockEntity breech, rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption owner) implements IItemHandler {
    public MountedRocketItemHandler(BlockEntity breech) { this(breech, null); }

    private boolean mounted() {
        return owner != null && (RocketMounts.podSide(breech.getBlockState()) > 0 || breech.getBlockState().getBlock() instanceof com.dsvv.cbcat.cannon.rocketpod.RocketPodBlock) && !owner.disassembled && owner.entity != null && owner.entity.isAlive()
            && owner.entity.getContraption() == owner && owner.presentBlockEntities.get(breech.getBlockPos()) == breech
            && !LauncherTransfer.isLocked(breech) && !LauncherTransfer.isLocked(owner.entity.level(), owner.entity.blockPosition());
    }

    private MountedRocketStorage storage() { return (MountedRocketStorage) breech; }
    @Override public int getSlots() { return storage().cbcatfix$slotCount(); }
    @Override public ItemStack getStackInSlot(int slot) { return storage().cbcatfix$rocketInSlot(slot); }
    @Override public int getSlotLimit(int slot) { return 1; }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return slot >= 0 && slot < getSlots() && RocketGroundPlacement.isRocket(stack)
            && RocketBalance.tierForRocketItem(stack.getItem()) == RocketMounts.tier(breech)
            && (owner == null ? RocketMounts.length(breech) : RocketMounts.length(owner, breech.getBlockPos())) >= RocketGeometry.bodyLength(RocketMounts.tier(breech));
    }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!(owner == null ? LauncherAccess.canTransfer(breech) : mounted()) || !isItemValid(slot, stack) || !getStackInSlot(slot).isEmpty()) return stack;
        if (!simulate && (owner == null ? breech.getLevel() : owner.entity.level()).isClientSide()) return stack;
        if (!simulate) {
            storage().cbcatfix$setRocketInSlot(slot, stack);
            if (owner instanceof LauncherReadiness ready) {
                ready.cbcatfix$startSlot(breech.getBlockPos(), slot);
                var info = owner.getBlocks().get(breech.getBlockPos());
                if (info != null) rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock.writeAndSyncSingleBlockData(breech, info, owner.entity, owner);
            }
        }
        return stack.copyWithCount(stack.getCount() - 1);
    }
    public ItemStack insertFirstAvailable(ItemStack stack, boolean simulate) {
        for (int slot = 0; slot < getSlots(); slot++) {
            ItemStack remainder = insertItem(slot, stack, simulate);
            if (remainder.getCount() < stack.getCount()) return remainder;
        }
        return stack;
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (owner != null || !LauncherAccess.canTransfer(breech) || amount <= 0 || slot < 0 || slot >= getSlots()) return ItemStack.EMPTY;
        if (!simulate && breech.getLevel().isClientSide()) return ItemStack.EMPTY;
        ItemStack result = getStackInSlot(slot).copy();
        if (!simulate && !result.isEmpty()) storage().cbcatfix$setRocketInSlot(slot, ItemStack.EMPTY);
        return result;
    }
}
