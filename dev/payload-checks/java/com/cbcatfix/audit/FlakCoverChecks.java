package com.cbcatfix.audit;

import com.cbcatfix.munitions.CbcatFixMunitions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Real CBC swept collisions and entity damage in the existing disposable test world. */
final class FlakCoverChecks {
    private static int checks;
    private static void require(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
        checks++;
    }
    static int run(ServerLevel level, Vec3 origin) {
        // Fixture preparation only: make a 96-block corridor available before firing.
        // Production fragment code never requests a chunk or a force-load ticket.
        for (int x=0;x<=96;x+=16) level.getChunkAt(BlockPos.containing(origin.add(x,0,0)));
        for (double range : new double[]{7, 14, 26}) {
            require(fire(level, origin.add(0, 30, 0), null, 0, range - 1, range) > 0,
                "target inside caliber range " + range);
            require(fire(level, origin.add(0, 32, 0), null, 0, range + 1, range) == 0,
                "target outside caliber range " + range);
        }
        float open = fire(level, origin.add(0, 10, 0), null, 0, 8);
        float glass = fire(level, origin.add(0, 12, 0), Blocks.GLASS, 1, 8);
        float layers = fire(level, origin.add(0, 14, 0), Blocks.GLASS, 3, 8);
        float stone = fire(level, origin.add(0, 16, 0), Blocks.STONE, 1, 8);
        float crackedStone = fire(level, origin.add(0, 24, 0), Blocks.STONE, -1, 8);
        float armor = fire(level, origin.add(0, 18, 0), Blocks.IRON_BLOCK, 1, 8);
        float inside = fire(level, origin.add(0, 26, 0), null, 0, 18);
        float beyond = fire(level, origin.add(0, 20, 0), null, 0, 22);
        System.out.println("AIRBURST_COVER open="+open+" glass="+glass+" glass3="+layers+" stone="+stone+" crackedStone="+crackedStone+" armor="+armor+" beyond="+beyond);
        require(open > 0 && open < 7 && inside < open, "distance reduces fragment damage");
        require(glass > 0 && glass < open, "glass absorbs energy before target");
        require(layers < glass, "successive glass layers absorb more energy");
        require(stone == 0, "intact moderate cover stops first fragment");
        // Breaking the last crack still pays the full CBC resistance of the block.
        require(crackedStone == 0, "stone absorbs a fragment even on the final crack");
        require(armor == 0, "strong armor stops fragments");
        require(inside > 0, "target just inside 20 blocks receives damage");
        require(beyond == 0, "target beyond 20 blocks takes no damage");
        // A curved path must consume its length, not just radial displacement.
        var burst = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        burst.setPos(origin.add(0, 22, 0)); burst.addSubProjectile(0, 0, 0, 18, 0, 0);
        for (int tick=0;tick<7 && burst.getSubProjectileCount()>0;tick++) {
            var velocity = burst.getSubProjectiles().getFirst().velocity();
            velocity[0] = tick % 2 == 0 ? 5 : -5; velocity[1]=0; velocity[2]=0;
            burst.tick();
            if (tick == 1) {
                var tag = new net.minecraft.nbt.CompoundTag();burst.saveWithoutId(tag);
                var restored = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);restored.load(tag);
                burst.discard();burst = restored;
            }
        }
        require(burst.getSubProjectileCount()==0, "actual curved travel terminates despite small radial distance");
        burst.discard();
        var farBlock = BlockPos.containing(origin.add(27, 28, 0));
        var previousBlock = level.getBlockState(farBlock);
        try {
            level.setBlockAndUpdate(farBlock, Blocks.GLASS.defaultBlockState());
            var limited = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
            limited.setPos(origin.add(0,28,0));limited.addSubProjectile(0,0,0,18,0,0);
            for (int tick=0;tick<8 && limited.getSubProjectileCount()>0;tick++) limited.tick();
            require(level.getBlockState(farBlock).is(Blocks.GLASS), "block beyond range remains intact");
            require(limited.getSubProjectileCount()==0, "range removes fragment rather than leaving zero-speed hazard");
            limited.discard();
        } finally { level.setBlockAndUpdate(farBlock,previousBlock); }
        var exhausted = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        exhausted.setPos(origin);exhausted.addSubProjectile(0,0,0,1,0,0);exhausted.tick();exhausted.tick();
        require(exhausted.getSubProjectileCount()==0, "subthreshold fragment is removed");exhausted.discard();
        var unloaded = BlockPos.containing(origin.add(1000000,0,1000000));
        require(!level.hasChunkAt(unloaded), "unloaded fixture starts absent");
        var remote = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        remote.setPos(Vec3.atCenterOf(unloaded));remote.addSubProjectile(0,0,0,18,0,0);remote.tick();
        require(remote.getSubProjectileCount()==0 && !level.hasChunkAt(unloaded), "fragment stops without loading a chunk");
        remote.discard();
        return checks;
    }
    private static float fire(ServerLevel level, Vec3 origin, Block cover, int layers, double targetDistance) {
        return fire(level, origin, cover, layers, targetDistance, 20);
    }
    private static float fire(ServerLevel level, Vec3 origin, Block cover, int layers, double targetDistance, double range) {
        var previous = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        var target = EntityType.ZOMBIE.create(level);
        var burst = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        try {
            burst.setMaximumTravelDistance(range);
            // Use already loaded chunks only; the test must not hide an accidental chunk load by the fragment.
            require(level.hasChunkAt(BlockPos.containing(origin.add(targetDistance,0,0))), "fixture target chunk is loaded");
            for (int i=0;i<Math.abs(layers);i++) {
                var pos=BlockPos.containing(origin.add(2+i,0,0));previous.put(pos,level.getBlockState(pos));
                level.setBlockAndUpdate(pos,cover.defaultBlockState());
                // Clear CBC partial damage from earlier runs at this fixture position only.
                rbasamoyai.createbigcannons.CreateBigCannons.BLOCK_DAMAGE.damageBlock(pos, Float.MAX_VALUE,
                    cover.defaultBlockState(), level, (world, blockPos) -> {});
                if (layers < 0) {
                    var state = level.getBlockState(pos);
                    double resistance = rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesHandler.getProperties(state).toughness(level,state,pos,true);
                    rbasamoyai.createbigcannons.CreateBigCannons.BLOCK_DAMAGE.damageBlock(pos,
                        (float)(resistance * 9), state, level, rbasamoyai.createbigcannons.base.PartialBlockDamageManager::voidBlock);
                }
            }
            target.setPos(origin.add(targetDistance,-.4,0));target.setNoAi(true);target.setNoGravity(true);
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);
            level.addFreshEntity(target);
            burst.setPos(origin);burst.addSubProjectile(0,0,0,18,0,0);
            float before=target.getHealth();
            for (int i=0;i<12 && burst.getSubProjectileCount()>0;i++) burst.tick();
            require(burst.getSubProjectileCount()==0, "fragment ends after impact or range");
            return before-target.getHealth();
        } finally {
            target.discard();burst.discard();previous.forEach((pos,state)->level.setBlockAndUpdate(pos,state));
        }
    }
}
