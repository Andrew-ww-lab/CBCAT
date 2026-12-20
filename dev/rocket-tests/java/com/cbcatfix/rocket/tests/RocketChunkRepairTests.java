package com.cbcatfix.rocket.tests;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketBlock;
import com.cbcatfix.rocket.RocketBlockEntity;
import com.cbcatfix.rocket.RocketChunkRepair;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketStackFactory;
import com.cbcatfix.rocket.RocketTargetResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkType;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;

import java.util.List;
import java.util.stream.Stream;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class RocketChunkRepairTests {
    // Same saved large HEAT loadout in two old worlds, with different missing parts.
    private static CompoundTag legacyRocket(BlockPos pos) {
        try {
            var tag = TagParser.parseTag("""
                {id:"cbcatfix:rocket",IndependentRocket:0b,Tracer:{},Fuze:{},keepPacked:0b,
                 Rockets:[{id:"cbcatfix:big_heat_rocket",count:1,components:{"cbc_at:rocket_fuel":127b,
                  "createbigcannons:projectile":[{item:{count:1,id:"cbcatfix:heat_shell"},slot:0}],
                  "createbigcannons:fuze":[],"minecraft:custom_data":{CbcatFixLightweight:1b,CbcatFixFuelTicks:130}}}]}
                """);
            tag.putInt("x", pos.getX());
            tag.putInt("y", pos.getY());
            tag.putInt("z", pos.getZ());
            return tag;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            throw new AssertionError(ex);
        }
    }

    @GameTest(template = "rocket_empty", batch = "rocket_repair")
    public static void repairLegacyGroundRockets(GameTestHelper helper) {
        var level = helper.getLevel();
        var lost = helper.absolutePos(new BlockPos(2, 2, 1));
        var gap = lost.south(2);
        var empty = lost.south(4);
        var orphan = lost.east(6);
        var protectedRoot = gap.east(6);
        var removed = empty.east(6);
        var root = CbcatFixMunitions.ROCKET_BLOCK.get().defaultBlockState()
            .setValue(RocketBlock.FACING, Direction.EAST).setValue(RocketBlock.TIER, RocketBalance.Tier.BIG.ordinal());
        var segment = CbcatFixMunitions.ROCKET_BODY_EXTENSION.get().defaultBlockState()
            .setValue(RocketBlock.FACING, Direction.EAST).setValue(RocketBlock.TIER, RocketBalance.Tier.BIG.ordinal());
        level.setBlockAndUpdate(lost.east(), segment);
        level.setBlockAndUpdate(gap, root);
        level.setBlockAndUpdate(gap.east(2), segment);
        var pile = (RocketBlockEntity) level.getBlockEntity(gap);
        pile.loadWithComponents(legacyRocket(gap), level.registryAccess());
        var item = pile.getPrimaryRocket().copy();
        item.set(CBCDataComponents.FUZE, ItemContainerContents.fromItems(List.of(CBCItems.IMPACT_FUZE.asStack())));
        item.set(RocketComponents.SOCKET.get(), ItemContainerContents.fromItems(List.of(
            new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get()))));
        helper.assertTrue(pile.addRocket(item), "Invalid test stack");
        level.setBlockAndUpdate(empty, root);
        level.setBlockAndUpdate(empty.east(), segment);
        level.setBlockAndUpdate(orphan, segment);
        level.setBlockAndUpdate(protectedRoot, root);
        ((RocketBlockEntity) level.getBlockEntity(protectedRoot)).addRocket(item);
        level.setBlockAndUpdate(protectedRoot.east(), Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(removed, root);
        var ap = legacyRocket(removed);
        ap.getList("Rockets", Tag.TAG_COMPOUND).getCompound(0).putString("id", "cbcatfix:big_ap_rocket");
        ((RocketBlockEntity) level.getBlockEntity(removed)).loadWithComponents(ap, level.registryAccess());
        level.setBlockAndUpdate(removed.east(), segment);

        var data = new CompoundTag();
        var entities = new ListTag();
        entities.add(legacyRocket(lost));
        entities.add(legacyRocket(gap));
        data.put("block_entities", entities);
        var chunk = level.getChunkAt(lost);
        RocketChunkRepair.read(new ChunkDataEvent.Load(chunk, data, ChunkType.LEVELCHUNK));
        helper.assertTrue(entities.size() == 1 && entities.getCompound(0).equals(legacyRocket(gap)), "Captured a live rocket");
        var earlySave = new CompoundTag();
        RocketChunkRepair.save(new ChunkDataEvent.Save(chunk, level, earlySave));
        helper.assertTrue(earlySave.getList("block_entities", Tag.TAG_COMPOUND).contains(legacyRocket(lost)),
            "Early unload lost detached data");
        Runnable reload = () -> Stream.of(lost, gap, empty, orphan, protectedRoot, removed)
            .flatMap(p -> Stream.of(p, p.east(), p.east(2))).map(level::getChunkAt).distinct()
            .forEach(c -> RocketChunkRepair.loaded(new ChunkEvent.Load(c, false)));
        reload.run();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(level.getBlockEntity(lost) instanceof RocketBlockEntity, "Did not restore missing HEAT root");
            reload.run();
        });
        helper.runAfterDelay(6, () -> {
            var recovered = (RocketBlockEntity) level.getBlockEntity(lost);
            helper.assertTrue(recovered.getRockets().size() == 1 && ItemStack.matches(recovered.getPrimaryRocket(), pile.getPrimaryRocket())
                && RocketStackFactory.getFuelTicks(recovered.getPrimaryRocket()) == 130, "Legacy loadout changed or duplicated");
            helper.assertTrue(pile.getRockets().size() == 2 && ItemStack.matches(item, pile.getRockets().getLast()),
                "Lost a fuze, module or rocket in an existing pile");
            for (var pos : List.of(lost, gap)) {
                for (int i = 1; i <= 2; i++) {
                    helper.assertTrue(level.getBlockState(pos.east(i)).equals(segment)
                        && RocketTargetResolver.findRoot(level, pos.east(i)).orElseThrow().pos().equals(pos), "Missing body segment");
                }
            }
            for (var pos : List.of(empty, empty.east(), orphan, removed, removed.east())) {
                helper.assertTrue(level.isEmptyBlock(pos), "Invisible collision at " + pos);
            }
            helper.assertTrue(level.getBlockState(protectedRoot.east()).is(Blocks.IRON_BLOCK), "Overwrote a player block");
            helper.succeed();
        });
    }

    @GameTest(template = "rocket_empty", batch = "rocket_border")
    public static void segmentWaitsForAdjacentChunk(GameTestHelper helper) {
        var level = helper.getLevel();
        var start = helper.absolutePos(new BlockPos(0, 3, 2));
        var pos = start.east(15 - (start.getX() & 15));
        var segment = CbcatFixMunitions.ROCKET_BODY_EXTENSION.get().defaultBlockState()
            .setValue(RocketBlock.FACING, Direction.EAST).setValue(RocketBlock.TIER, RocketBalance.Tier.BIG.ordinal());
        level.setBlockAndUpdate(pos.east(), segment);
        var owner = level.getChunkAt(pos);
        var next = level.getChunkAt(pos.east());
        var mixed = legacyRocket(pos);
        var oldAp = new CompoundTag();
        oldAp.putString("id", "cbcatfix:big_ap_rocket");
        oldAp.putInt("count", 1);
        mixed.getList("Rockets", Tag.TAG_COMPOUND).add(0, oldAp);
        var data = new CompoundTag();
        var entities = new ListTag();
        entities.add(mixed);
        data.put("block_entities", entities);
        RocketChunkRepair.read(new ChunkDataEvent.Load(owner, data, ChunkType.LEVELCHUNK));
        RocketChunkRepair.loaded(new ChunkEvent.Load(next, false));
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(level.getBlockState(pos.east()).equals(segment), "Deleted a segment while its root was pending");
            RocketChunkRepair.loaded(new ChunkEvent.Load(owner, false));
        });
        helper.runAfterDelay(7, () -> {
            helper.assertTrue(level.getBlockEntity(pos) instanceof RocketBlockEntity pile
                && pile.getRockets().size() == 1 && pile.getPrimaryRocket().is(CbcatFixMunitions.BIG_HEAT_ROCKET_ITEM.get()),
                "Mixed AP/HEAT pile lost the surviving rocket");
            helper.assertTrue(level.getBlockState(pos.east(2)).equals(segment), "Missing segment across chunk boundary");
            helper.succeed();
        });
    }
}
