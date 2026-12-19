package com.cbcatfix.rocket;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.rocket.RocketAttachmentZones.Part;
import com.simibubi.create.AllItems;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.fuzes.FuzeItem;

/** Part zero owns the inventory and redstone latch. Other sections forward to that same block. */
public final class RocketRackBlock extends DirectionalBlock implements EntityBlock {
    // The block model generator reads the same slot counts to align each runner.
    private static final int SMALL_RACK_SLOTS = 5;
    private static final int MEDIUM_RACK_SLOTS = 3;
    private static final int LARGE_RACK_SLOTS = 2;

    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    // 0 is the end. Both positive values are repeatable sections, including old PART=2 saves.
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
    public static final EnumProperty<RocketRackMount> MOUNT = EnumProperty.create("mount", RocketRackMount.class);
    private final RocketBalance.Tier tier;
    private final MapCodec<RocketRackBlock> codec;
    private record ShapeKey(Direction facing, RocketRackMount mount, boolean end, int occupied) {}
    private final Map<ShapeKey, VoxelShape> shapes = new ConcurrentHashMap<>();

    public RocketRackBlock(Properties properties, RocketBalance.Tier tier) {
        super(properties);
        this.tier = tier;
        codec = simpleCodec(props -> new RocketRackBlock(props, tier));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false)
            .setValue(PART, 0).setValue(MOUNT, RocketRackMount.FREE));
    }

    @Override
    protected MapCodec<RocketRackBlock> codec() {
        return codec;
    }

    public RocketBalance.Tier tier() {
        return tier;
    }

    public int capacity() {
        return switch (tier) {
            case SMALL -> SMALL_RACK_SLOTS;
            case MEDIUM -> MEDIUM_RACK_SLOTS;
            case BIG -> LARGE_RACK_SLOTS;
        };
    }

    public RocketRackSectionItem sectionItem() {
        return switch (tier) {
            case SMALL -> CbcatFixMunitions.SMALL_ROCKET_RACK_SECTION.get();
            case MEDIUM -> CbcatFixMunitions.MEDIUM_ROCKET_RACK_SECTION.get();
            case BIG -> CbcatFixMunitions.LARGE_ROCKET_RACK_SECTION.get();
        };
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new ItemStack(this) : new ItemStack(sectionItem());
    }

    /** Minimum usable length including the end. Extra sections are counted from the world. */
    public int length() {
        return (int) RocketGeometry.bodyLength(tier);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, PART, MOUNT);
    }

    @Override
    @Nullable
    public RocketRackBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new RocketRackBlockEntity(pos, state) : null;
    }

    @Nullable
    public static RocketRackBlockEntity rackAt(Level level, BlockPos pos) {
        return findRack(level, pos, level.getBlockState(pos), Integer.MAX_VALUE);
    }

    @Nullable
    private static RocketRackBlockEntity findRack(BlockGetter level, BlockPos pos, BlockState state, int limit) {
        if (!(state.getBlock() instanceof RocketRackBlock block)) return null;
        Direction back = state.getValue(FACING).getOpposite();
        BlockPos origin = pos;
        BlockState piece = state;
        while (piece.getValue(PART) != 0) {
            if (--limit <= 0) return null;
            origin = origin.relative(back);
            if (level instanceof LevelReader reader && !reader.hasChunkAt(origin)) return null;
            piece = level.getBlockState(origin);
            if (piece == null || !block.aligned(piece, state)) return null;
        }
        return level.getBlockEntity(origin) instanceof RocketRackBlockEntity rack ? rack : null;
    }

    private boolean aligned(BlockState state, BlockState reference) {
        return state.is(this) && state.getValue(FACING) == reference.getValue(FACING)
            && state.getValue(MOUNT) == reference.getValue(MOUNT);
    }

    static BlockState sectionOf(BlockState previous) {
        return previous.setValue(PART, 1).setValue(POWERED, false);
    }

    /** Stop at a gap, another end or the loaded world boundary, without loading chunks. */
    int assembledLength(Level level, BlockPos origin, BlockState root, int limit) {
        Direction facing = root.getValue(FACING);
        int length = 1;
        while (length < limit) {
            BlockPos pos = origin.relative(facing, length);
            if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) break;
            BlockState next = level.getBlockState(pos);
            if (!aligned(next, root) || next.getValue(PART) == 0) break;
            length++;
        }
        return length;
    }

    private static Direction inPlane(BlockPlaceContext context, Direction support) {
        if (support.getAxis().isVertical()) return context.getHorizontalDirection();
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis() != support.getAxis()) return direction;
        }
        return Direction.UP;
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction support = context.getClickedFace().getOpposite();
        Direction facing = inPlane(context, support);
        if (context.isSecondaryUseActive()) facing = facing.getOpposite();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        BlockState root = defaultBlockState().setValue(FACING, facing)
            .setValue(MOUNT, RocketRackMount.forSupport(facing, support));
        if (!root.canSurvive(level, origin)) return null;
        return root.setValue(POWERED, level.hasNeighborSignal(origin));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        RocketRackMount mount = state.getValue(MOUNT);
        Direction facing = state.getValue(FACING);
        if (mount != RocketRackMount.FREE) {
            BlockPos anchor = pos.relative(mount.support(facing));
            if (!level.hasChunkAt(anchor) || !level.getBlockState(anchor).canBeReplaced()) return true;
        }
        if (state.getValue(PART) == 0) return mount == RocketRackMount.FREE;
        // A section can sit on its own base or cantilever from the previous piece.
        BlockPos previous = pos.relative(facing.getOpposite());
        return !level.hasChunkAt(previous) || aligned(level.getBlockState(previous), state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        Direction facing = state.getValue(FACING);
        boolean previous = state.getValue(PART) != 0 && side == facing.getOpposite();
        if ((previous || side == state.getValue(MOUNT).support(facing)) && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == 0 && level.getBlockEntity(pos) instanceof RocketRackBlockEntity rack) {
            rack.upgradeLegacyRack();
            RocketRackSignal.update(level, pos, false);
        }
    }

    // Only .64 saves are entitled to automatic extensions. Never replace another build.
    boolean extendLegacyRack(Level level, BlockPos origin, BlockState root) {
        int start = assembledLength(level, origin, root, length());
        Direction facing = root.getValue(FACING);
        BlockState section = sectionOf(root);
        for (int i = start; i < length(); i++) {
            BlockPos pos = origin.relative(facing, i);
            if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.isEmptyBlock(pos) || !level.isUnobstructed(section, pos, CollisionContext.empty())) return false;
        }
        for (int i = start; i < length(); i++) {
            if (!level.setBlock(origin.relative(facing, i), section, Block.UPDATE_CLIENTS)) return false;
        }
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Only the first length() blocks carry the stationary rocket, even on a long rail.
        var rack = findRack(level, pos, state, length());
        var key = new ShapeKey(state.getValue(FACING), state.getValue(MOUNT), state.getValue(PART) == 0,
            rack == null ? 0 : rack.occupiedMask());
        return shapes.computeIfAbsent(key, k -> k.mount().shape(k.facing(), tier, capacity(), k.end(), k.occupied()));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext collision
            && collision.getEntity() instanceof AbstractCannonProjectile projectile
            && projectile instanceof RocketPayloadAccess payload
            && payload.cbcatfix$flightState().passesRackSection(pos, state)
            && RocketBalance.tierForProjectile(projectile) == tier) {
            return Shapes.empty();
        }
        return getShape(state, level, pos, context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction facing = state.getValue(FACING);
        Direction rotated = rotation.rotate(facing);
        RocketRackMount mount = state.getValue(MOUNT);
        if (mount != RocketRackMount.FREE) {
            mount = RocketRackMount.forSupport(rotated, rotation.rotate(mount.support(facing)));
        }
        return state.setValue(FACING, rotated).setValue(MOUNT, mount);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction facing = state.getValue(FACING);
        Direction mirrored = mirror.mirror(facing);
        RocketRackMount mount = state.getValue(MOUNT);
        if (mount != RocketRackMount.FREE) {
            mount = RocketRackMount.forSupport(mirrored, mirror.mirror(mount.support(facing)));
        }
        return state.setValue(FACING, mirrored).setValue(MOUNT, mount);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        if (level instanceof ServerLevel server) {
            Direction facing = state.getValue(FACING);
            if (state.getValue(PART) != 0 && from.relative(facing).equals(pos)) {
                // A cut or a newly placed end can change the inventory of every surviving section.
                int count = assembledLength(server, pos, state, Integer.MAX_VALUE);
                for (int i = 0; i < count; i++) server.invalidateCapabilities(pos.relative(facing, i));
            }
            RocketRackSignal.update(server, pos, !(neighbor instanceof RocketRackBlock));
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                            Player player, InteractionHand hand, BlockHitResult hit) {
        boolean fittingFuze = stack.getItem() instanceof FuzeItem;
        boolean fittingModule = stack.getItem() instanceof RocketControlModule;
        boolean wrench = AllItems.WRENCH.isIn(stack);
        if (!fittingFuze && !fittingModule && !wrench && !RocketGroundPlacement.isRocket(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // Consume rejected interactions too, otherwise Item.useOn can place the rocket on top of the rack.
        var rack = rackAt(level, pos);
        if (rack == null) {
            if (wrench) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.cbcatfix.rocket_rack.no_end"), true);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (fittingFuze || fittingModule || wrench) {
            var rejected = wrench ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.CONSUME;
            int slot = rack.nearestOccupiedSlot(hit.getLocation());
            if (slot < 0 || hand != InteractionHand.MAIN_HAND || !player.mayBuild() || player.isShiftKeyDown()) return rejected;
            var part = rack.attachmentZones(slot).at(hit.getLocation());
            if (fittingFuze) {
                if (part != Part.FUZE || !rack.fuze(slot).isEmpty()) return rejected;
                if (!level.isClientSide) {
                    rack.setFuze(slot, stack);
                    stack.consume(1, player);
                }
            } else if (part != Part.MODULE || !rack.interactModule(slot, stack, player)) {
                return rejected;
            }
            if (!level.isClientSide) {
                level.playSound(null, pos, wrench ? SoundEvents.ITEM_PICKUP : SoundEvents.ITEM_FRAME_ADD_ITEM,
                    SoundSource.BLOCKS, 0.7f, 1);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        int slot = rack.loadingSlot(stack, hit.getLocation());
        if (slot < 0) {
            if (!level.isClientSide) {
                String reason = !rack.isComplete() ? "short" : rack.inventory().isItemValid(0, stack) ? "full" : "size";
                player.displayClientMessage(Component.translatable("message.cbcatfix.rocket_rack." + reason), true);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (!level.isClientSide) {
            if (!rack.inventory().insertItem(slot, stack.copyWithCount(1), false).isEmpty()) return ItemInteractionResult.CONSUME;
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        var rack = rackAt(level, pos);
        if (rack == null) return InteractionResult.PASS;
        int slot = rack.nearestOccupiedSlot(hit.getLocation());
        if (slot < 0) return InteractionResult.PASS;
        var part = rack.attachmentZones(slot).at(hit.getLocation());
        if (part == Part.MODULE && rack.interactModule(slot, ItemStack.EMPTY, player)) {
            if (!level.isClientSide) level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7f, 1);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            var fuze = rack.fuze(slot);
            if (part == Part.FUZE && !fuze.isEmpty()) {
                rack.setFuze(slot, ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(fuze);
            } else {
                player.getInventory().placeItemBackInInventory(rack.inventory().extractItem(slot, 1, false));
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7f, 1.0f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide && !replacement.is(this)) {
            if (state.getValue(PART) == 0) {
                if (level.getBlockEntity(pos) instanceof RocketRackBlockEntity rack) rack.dropContents();
            } else {
                // Only a cut within the minimum footprint dislodges the stored items.
                for (int i = 1; i < length(); i++) {
                    BlockPos behind = pos.relative(state.getValue(FACING), -i);
                    if (!level.hasChunkAt(behind)) break;
                    BlockState previous = level.getBlockState(behind);
                    if (!aligned(previous, state)) break;
                    if (previous.getValue(PART) == 0) {
                        if (level.getBlockEntity(behind) instanceof RocketRackBlockEntity rack) rack.dropContents();
                        break;
                    }
                }
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
}
