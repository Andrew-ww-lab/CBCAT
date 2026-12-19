package com.cbcatfix.rocket;

import com.cbcatfix.balance.BalanceDefaults;
import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedProjectileBlock;

public final class RocketRackBlockEntity extends BlockEntity implements Clearable {
    private final RackInventory slots;
    private int nextSlot;
    private int nextRack;
    private boolean legacyRack;

    private final class RackInventory extends ItemStackHandler {
        RackInventory(int capacity) {
            super(capacity);
        }

        @Override
        public int getSlotLimit(int index) {
            return 1;
        }

        @Override
        public boolean isItemValid(int index, ItemStack stack) {
            return RocketGroundPlacement.isRocket(stack) && RocketBalance.tierForRocketItem(stack.getItem()) == tier();
        }

        @Override
        public ItemStack insertItem(int index, ItemStack stack, boolean simulate) {
            return isComplete() ? super.insertItem(index, stack, simulate) : stack;
        }

        @Override
        protected void onContentsChanged(int index) {
            if (level instanceof ServerLevel server && !isRemoved()) {
                setChanged();
                BlockState state = getBlockState();
                server.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    public RocketRackBlockEntity(BlockPos pos, BlockState state) {
        super(CbcatFixMunitions.ROCKET_RACK_BLOCK_ENTITY.get(), pos, state);
        slots = new RackInventory(block().capacity());
    }

    private RocketRackBlock block() {
        return (RocketRackBlock) getBlockState().getBlock();
    }

    public IItemHandler inventory() {
        return slots;
    }

    @Override
    public void clearContent() {
        nextSlot = 0;
        for (int i = 0; i < slots.getSlots(); i++) slots.setStackInSlot(i, ItemStack.EMPTY);
    }

    int occupiedMask() {
        int mask = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            if (!slots.getStackInSlot(slot).isEmpty()) mask |= 1 << slot;
        }
        return mask;
    }

    public boolean isComplete() {
        int required = block().length();
        return level != null && !isRemoved()
            && block().assembledLength(level, worldPosition, getBlockState(), required) == required;
    }

    void dropContents() {
        if (!(level instanceof ServerLevel server)) return;
        for (int i = 0; i < slots.getSlots(); i++) {
            Block.popResource(server, worldPosition, slots.extractItem(i, 1, false));
        }
    }

    int nextRack(int groupSize) {
        return Math.floorMod(nextRack, groupSize);
    }

    void setNextRack(int index) {
        nextRack = index;
        setChanged();
    }

    public RocketBalance.Tier tier() {
        return block().tier();
    }

    public Direction facing() {
        return getBlockState().getValue(RocketRackBlock.FACING);
    }

    int loadingSlot(ItemStack stack, Vec3 hit) {
        if (!isComplete() || !slots.isItemValid(0, stack)) return -1;
        return nearestSlot(hit, true);
    }

    public int nearestOccupiedSlot(Vec3 hit) {
        return nearestSlot(hit, false);
    }

    public ItemStack fuze(int slot) {
        return FuzedProjectileBlock.getFuzeFromItemStack(slots.getStackInSlot(slot));
    }

    void setFuze(int slot, ItemStack fuze) {
        var rocket = slots.getStackInSlot(slot).copy();
        RocketComponents.setAttachment(rocket, CBCDataComponents.FUZE, fuze);
        slots.setStackInSlot(slot, rocket);
    }

    public RocketAttachmentZones attachmentZones(int slot) {
        var center = Vec3.atLowerCornerOf(worldPosition).add(modelCenter(slot));
        return new RocketAttachmentZones(center, facing(), tier(), RocketGeometry.stackBodyWidth(tier()));
    }

    boolean interactModule(int slot, ItemStack held, Player player) {
        var edited = slots.getStackInSlot(slot).copy();
        if (!RocketControlModule.interact(edited, held, player)) return false;
        if (!player.level().isClientSide()) slots.setStackInSlot(slot, edited);
        return true;
    }

    // All centres differ only across the rails. Distances work from any section and mount face.
    private int nearestSlot(Vec3 hit, boolean empty) {
        Vec3 local = hit.subtract(Vec3.atLowerCornerOf(worldPosition));
        double best = Double.POSITIVE_INFINITY;
        int slot = -1;
        for (int i = 0; i < slots.getSlots(); i++) {
            if (slots.getStackInSlot(i).isEmpty() != empty) continue;
            double distance = local.distanceToSqr(modelCenter(i));
            if (distance < best) {
                best = distance;
                slot = i;
            }
        }
        return slot;
    }

    // Continue around the rack after a shot, even if a Mechanical Arm refills the first slot.
    public int nextOccupiedSlot() {
        for (int i = 0; i < slots.getSlots(); i++) {
            int index = (nextSlot + i) % slots.getSlots();
            if (!slots.getStackInSlot(index).isEmpty()) return index;
        }
        return -1;
    }

    public Vec3 modelCenter(int slot) {
        return getBlockState().getValue(RocketRackBlock.MOUNT)
            .slotCenter(facing(), slot, slots.getSlots(), block().length());
    }

    /** Use the live inventory for both the ghost and the model, including the edges of parallel racks. */
    public RocketFinState fins(int slot) {
        return RocketFinState.onRack(hasNeighbor(slot - 1), hasNeighbor(slot + 1));
    }

    private boolean hasNeighbor(int slot) {
        if (slot >= 0 && slot < slots.getSlots()) return !slots.getStackInSlot(slot).isEmpty();
        if (level == null) return false;
        RocketRackMount mount = getBlockState().getValue(RocketRackBlock.MOUNT);
        var right = mount.right(facing());
        BlockPos adjacent = slot < 0 ? worldPosition.subtract(right) : worldPosition.offset(right);
        if (!level.hasChunkAt(adjacent) || !(level.getBlockEntity(adjacent) instanceof RocketRackBlockEntity other)
            || other.block() != block() || other.facing() != facing()
            || other.getBlockState().getValue(RocketRackBlock.MOUNT) != mount) return false;
        return !other.slots.getStackInSlot(slot < 0 ? slots.getSlots() - 1 : 0).isEmpty();
    }

    /** Distances in blocks from the centre of the end, in the moving rack's own frame. */
    public RocketFinState launchFins(double across, double along) {
        // On a long extension the rocket can pass its neighbors before leaving the rail.
        int length = block().length();
        if (along - length * 0.5 >= length - 0.5) return RocketFinState.RACK;
        return fins(RocketRackMount.slotAtOffset(across, slots.getSlots()));
    }

    boolean tryPulse() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return false;
        int slot = nextOccupiedSlot();
        if (slot < 0) return false;
        upgradeLegacyRack();
        Direction facing = facing();
        int length = block().assembledLength(server, worldPosition, getBlockState(), Integer.MAX_VALUE);
        if (length < block().length()) return false;
        for (int i = 0; i < block().length(); i++) {
            BlockPos ahead = worldPosition.relative(facing, length + i);
            if (!server.isInWorldBounds(ahead) || !server.hasChunkAt(ahead)
                || !server.getBlockState(ahead).getCollisionShape(server, ahead).isEmpty()) return false;
        }

        var projectile = RocketProjectileFactory.create(slots.getStackInSlot(slot).copy(), server);
        if (!(projectile instanceof RocketPayloadAccess payload)) return false;
        Vec3 forward = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 center = Vec3.atLowerCornerOf(worldPosition).add(modelCenter(slot));
        var frame = RocketSableCompat.launchFrame(server, center, forward);
        // Start at the loaded model. The same entity keeps its motion when the rear leaves the last section.
        projectile.setPos(frame.center());
        payload.cbcatfix$flightState().beginRackTravel(frame, worldPosition, facing, length);
        RocketFlightEffects.setForward(projectile, frame.forward());
        projectile.xRotO = projectile.getXRot();
        projectile.yRotO = projectile.getYRot();
        projectile.setDeltaMovement(frame.forward().scale(BalanceDefaults.EJECTION_SPEED).add(frame.inheritedVelocity()));

        // Reserve the item across the cancellable entity join event, which can also replace this block.
        ItemStack reserved = slots.extractItem(slot, 1, false);
        if (reserved.isEmpty()) return false;
        if (server.addFreshEntity(projectile)) {
            nextSlot = (slot + 1) % slots.getSlots();
            setChanged();
            return true;
        }
        ItemStack remainder = isRemoved() ? reserved : slots.insertItem(slot, reserved, false);
        if (!remainder.isEmpty()) Block.popResource(server, worldPosition, remainder);
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag rockets = new ListTag();
        for (int i = 0; i < slots.getSlots(); i++) rockets.add(slots.getStackInSlot(i).saveOptional(registries));
        tag.put("Rockets", rockets);
        tag.putInt("NextSlot", nextSlot);
        tag.putInt("NextRack", nextRack);
        if (legacyRack) tag.putBoolean("PendingRackUpgrade", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        boolean singleSlot = tag.contains("Rocket", Tag.TAG_COMPOUND);
        legacyRack = singleSlot || tag.getBoolean("PendingRackUpgrade");
        nextRack = tag.getInt("NextRack");
        ListTag rockets = tag.getList("Rockets", Tag.TAG_COMPOUND);
        nextSlot = Math.floorMod(tag.getInt("NextSlot"), slots.getSlots());
        for (int i = 0; i < slots.getSlots(); i++) {
            CompoundTag entry = singleSlot && i == 0 ? tag.getCompound("Rocket") : rockets.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(registries, entry);
            slots.setStackInSlot(i, slots.isItemValid(i, stack) ? stack.copyWithCount(1) : ItemStack.EMPTY);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            server.scheduleTick(worldPosition, block(), 1);
        }
    }

    void upgradeLegacyRack() {
        if (legacyRack && level instanceof ServerLevel server && block().extendLegacyRack(server, worldPosition, getBlockState())) {
            legacyRack = false;
            setChanged();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
