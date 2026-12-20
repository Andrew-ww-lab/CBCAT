package com.cbcatfix.rocket;

import com.cbcatfix.CbcatFix;
import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** One server-side check when a saved chunk containing ground rockets starts ticking. */
@EventBusSubscriber(modid = CbcatFix.MOD_ID)
public final class RocketChunkRepair {
    // Chunk deserialization can run on a worker. Never look up neighbours or change blocks there.
    private static final Map<LevelChunk, List<CompoundTag>> DETACHED = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<LevelChunk, List<BlockPos>> PENDING = new IdentityHashMap<>();

    private RocketChunkRepair() {}

    @SubscribeEvent
    public static void read(ChunkDataEvent.Load event) {
        if (!(event.getChunk() instanceof LevelChunk chunk) || !(chunk.getLevel() instanceof ServerLevel)) return;
        // Vanilla's post-load processor would try to construct a rocket block entity on air and discard it.
        var entities = event.getData().getList("block_entities", Tag.TAG_COMPOUND);
        List<CompoundTag> detached = new ArrayList<>();
        for (int i = entities.size() - 1; i >= 0; i--) {
            var tag = entities.getCompound(i);
            if (!"cbcatfix:rocket".equals(tag.getString("id")) || !tag.contains("x", Tag.TAG_INT)
                || !tag.contains("y", Tag.TAG_INT) || !tag.contains("z", Tag.TAG_INT)) continue;
            BlockPos pos = BlockEntity.getPosFromTag(tag);
            if (!chunk.getPos().equals(new ChunkPos(pos)) || chunk.isOutsideBuildHeight(pos)
                || !chunk.getBlockState(pos).isAir()) continue;
            detached.add(tag);
            entities.remove(i);
        }
        if (!detached.isEmpty()) DETACHED.put(chunk, detached);
    }

    @SubscribeEvent
    public static void save(ChunkDataEvent.Save event) {
        // A chunk can unload again before the neighbouring chunks are ready.
        var tags = DETACHED.get(event.getChunk());
        if (tags == null) return;
        var entities = event.getData().getList("block_entities", Tag.TAG_COMPOUND);
        for (var tag : tags) {
            if (event.getChunk().getBlockState(BlockEntity.getPosFromTag(tag)).isAir()) entities.add(tag.copy());
        }
        event.getData().put("block_entities", entities);
    }

    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        if (event.isNewChunk() || !(event.getChunk() instanceof LevelChunk chunk)
            || !(chunk.getLevel() instanceof ServerLevel)) return;
        var positions = new ArrayList<BlockPos>();
        // findBlocks skips sections whose palette contains neither block.
        chunk.findBlocks(state -> state.getBlock() instanceof RocketBlock || state.getBlock() instanceof RocketBodyExtensionBlock,
            (pos, state) -> positions.add(pos.immutable()));
        if (!positions.isEmpty() || DETACHED.containsKey(chunk)) PENDING.put(chunk, positions);
    }

    @SubscribeEvent
    public static void unloaded(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel) PENDING.remove(event.getChunk());
    }

    @SubscribeEvent
    public static void unloadedLevel(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel) PENDING.keySet().removeIf(chunk -> chunk.getLevel() == event.getLevel());
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || PENDING.isEmpty()) return;
        // A ticking chunk has a full one-chunk border. ChunkEvent.Load itself is too early for level access.
        var source = level.getChunkSource();
        for (var chunk : List.copyOf(PENDING.keySet())) {
            if (chunk.getLevel() != level || !source.isPositionTicking(chunk.getPos().toLong())) continue;
            var positions = PENDING.get(chunk);
            if (positions == null || source.getChunkNow(chunk.getPos().x, chunk.getPos().z) != chunk) continue;
            var tags = DETACHED.remove(chunk);
            if (tags != null) {
                for (var tag : tags) restore(level, tag);
                chunk.setUnsaved(true);
            }
            positions.removeIf(pos -> repair(level, pos));
            if (positions.isEmpty()) PENDING.remove(chunk);
        }
    }

    private static boolean repair(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (RocketSableCompat.isSubLevel(level, pos)) return true;
        if (state.getBlock() instanceof RocketBlock) {
            if (!(level.getBlockEntity(pos) instanceof RocketBlockEntity rocket) || rocket.getRockets().isEmpty()) {
                level.removeBlock(pos, false);
            } else if (state.getValue(RocketBlock.FACING).getAxis().isHorizontal()) {
                RocketFootprint.fillGaps(level, pos, state);
            }
        } else if (state.getBlock() instanceof RocketBodyExtensionBlock) {
            Direction back = RocketGeometry.horizontalFacing(state.getValue(RocketBlock.FACING)).getOpposite();
            for (int i = 1; i < RocketGeometry.bodyLength(RocketBlock.tier(state)); i++) {
                BlockPos candidate = pos.relative(back, i);
                var chunk = level.getChunkSource().getChunkNow(candidate.getX() >> 4, candidate.getZ() >> 4);
                if (chunk == null) return false;
                var waiting = DETACHED.get(chunk);
                if (waiting != null && waiting.stream().anyMatch(tag -> BlockEntity.getPosFromTag(tag).equals(candidate))) {
                    return false;
                }
            }
            if (RocketTargetResolver.findRoot(level, pos).isEmpty()) level.removeBlock(pos, false);
        }
        return true;
    }

    private static void restore(ServerLevel level, CompoundTag tag) {
        BlockPos pos = BlockEntity.getPosFromTag(tag);
        if (!level.getBlockState(pos).isAir() || RocketSableCompat.isSubLevel(level, pos)) return;
        var root = CbcatFixMunitions.ROCKET_BLOCK.get().defaultBlockState();
        if (!(BlockEntity.loadStatic(pos, root, tag, level.registryAccess()) instanceof RocketBlockEntity rocket)
            || rocket.getRockets().isEmpty()) return;
        var tier = RocketBalance.tierForRocketItem(rocket.getPrimaryRocket().getItem());
        if (rocket.getRockets().size() > RocketBlock.capacity(tier)
            || rocket.getRockets().stream().anyMatch(item -> !RocketGroundPlacement.isRocket(item)
                || RocketBalance.tierForRocketItem(item.getItem()) != tier)) return;
        var witness = survivingSegment(level, pos, tier);
        if (witness == null) return;
        var recovered = root.setValue(RocketBlock.FACING, witness.getValue(RocketBlock.FACING))
            .setValue(RocketBlock.TIER, tier.ordinal())
            .setValue(RocketBlock.INDEPENDENT, witness.getValue(RocketBlock.INDEPENDENT) || tag.getBoolean("IndependentRocket"));
        if (!level.setBlock(pos, recovered, 11)) return;
        rocket.setBlockState(recovered);
        level.setBlockEntity(rocket);
        rocket.setChangedAndSync();
        RocketFootprint.fillGaps(level, pos, recovered);
        CbcatFix.LOGGER.info("Restored {} saved rocket(s) at {}", rocket.getRockets().size(), pos);
    }

    /** Require one unambiguous direction, with only air or unclaimed matching parts along the entire body. */
    private static BlockState survivingSegment(ServerLevel level, BlockPos pos, RocketBalance.Tier tier) {
        BlockState match = null;
        directions:
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState segment = null;
            for (int i = 1; i < RocketGeometry.bodyLength(tier); i++) {
                BlockPos part = pos.relative(facing, i);
                BlockState state = level.getBlockState(part);
                if (state.isAir()) continue;
                if (!RocketFootprint.matches(state, facing, tier) || RocketTargetResolver.findRoot(level, part).isPresent()) {
                    continue directions;
                }
                segment = state;
            }
            if (segment == null) continue;
            if (match != null) return null;
            match = segment;
        }
        return match;
    }
}
