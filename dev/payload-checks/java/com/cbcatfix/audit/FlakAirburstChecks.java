package com.cbcatfix.audit;

import com.cbcatfix.munitions.*;
import com.cbcatfix.rocket.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.world.item.ItemStack;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import rbasamoyai.createbigcannons.munitions.big_cannon.shrapnel.ShrapnelBurst;

final class FlakAirburstChecks {
    private static int checks;
    private static void require(boolean value, String label) {
        if (!value) throw new AssertionError(label);
        checks++;
    }
    static int run(ServerLevel level, Vec3 origin) throws Exception {
        var item = CbcatFixMunitions.HEAVY_FLAK_ITEM.get();
        var stack = new ItemStack(item);
        stack.set(CBCDataComponents.FUZE, ItemContainerContents.fromItems(java.util.List.of(
            new ItemStack(rbasamoyai.createbigcannons.index.CBCItems.TIMED_FUZE.get()))));
        var shell = (HeavyFlakProjectile)item.getAutocannonProjectile(stack, level);
        require(!shell.getFuze().isEmpty(), "heavy FLAK transfers fuze");
        require(item.getAutocannonProperties(stack).addedRecoil() == 1, "heavy FLAK properties loaded");
        for (boolean strong : new boolean[]{false, true}) {
            var cartridge = item.getCreativeTabCartridgeItem(strong);
            require(cartridge.get(CBCDataComponents.PROJECTILE).copyOne().is(item), "heavy FLAK cartridge payload");
        }
        require(level.getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse("cbcatfix:ha_flak_item")).isPresent(), "heavy FLAK recipe loads");
        var bounds = new AABB(origin, origin).inflate(3);
        for (boolean large : new boolean[]{false, true}) {
            for (int payload : new int[]{1,2}) {
                var rocketStack = RocketStackFactory.create(large ? CbcatFixMunitions.BIG_FLAK_ROCKET_ITEM.get() : CbcatFixMunitions.MEDIUM_FLAK_ROCKET_ITEM.get(),
                    large ? CbcatFixMunitions.FLAK_SHELL_ITEM.get() : item, payload, 100);
                var rocket = RocketProjectileFactory.create(rocketStack, level);
                rocket.setPos(origin); rocket.setDeltaMovement(0, 20, 0);
                ((com.cbcatfix.mixin.RocketDetonationInvoker)rocket).cbcatfix$detonate(origin);
                ((com.cbcatfix.mixin.RocketDetonationInvoker)rocket).cbcatfix$detonate(origin);
                var bursts = level.getEntitiesOfClass(ShrapnelBurst.class, bounds);
                require(bursts.size() == 1, "one airburst despite repeated rocket detonation");
                var burst = bursts.getFirst();
                require(((FlakFragmentBurst)burst).getMaximumTravelDistance() == (large ? 26 : 14), "range follows caliber, not payload count");
                require(burst.getSubProjectileCount() == (large ? 200 : 80) * payload, "FLAK fragment count");
                int forward = 0, rear = 0;
                for (var fragment : burst.getSubProjectiles()) {
                    var v = new Vec3(fragment.velocity()[0], fragment.velocity()[1], fragment.velocity()[2]);
                    require(Math.abs(v.length() - 18) < 1e-5, "FLAK fixed fragment speed");
                    if (v.normalize().y >= Math.cos(Math.toRadians(com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_CONE)))) forward++;
                    else if (v.y < 0) rear++;
                }
                require(forward * 10 == burst.getSubProjectileCount() * 6 && rear * 10 == burst.getSubProjectileCount(), "60/30/10 distribution");
                require(level.getEntitiesOfClass(rbasamoyai.createbigcannons.munitions.autocannon.ap_round.APAutocannonProjectile.class,bounds).isEmpty(), "no AP round cloud");
                burst.discard();
            }
        }
        shell.setPos(origin);shell.setDeltaMovement(1,0,0);
        var detonate = HeavyFlakProjectile.class.getDeclaredMethod("detonate", net.minecraft.core.Position.class);
        detonate.setAccessible(true);detonate.invoke(shell,origin);detonate.invoke(shell,origin);
        var bursts = level.getEntitiesOfClass(ShrapnelBurst.class,bounds);
        require(bursts.size()==1 && bursts.getFirst().getSubProjectileCount()==80,"heavy shell uses same smaller airburst once");
        var fragmentBurst = bursts.getFirst();
        var spawnBuffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        var received = CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        try {
            ((FlakFragmentBurst)fragmentBurst).writeSpawnData(spawnBuffer);
            received.readSpawnData(spawnBuffer);
            require(received.getCaliber() == FlakCaliber.MEDIUM, "spawn retains caliber");
            require(received.getMaximumTravelDistance() == ((FlakFragmentBurst)fragmentBurst).getMaximumTravelDistance(), "spawn retains caliber range");
            require(received.getSubProjectileCount() == fragmentBurst.getSubProjectileCount(), "initial spawn includes all fragments");
            for (int index=0;index<received.getSubProjectileCount();index++) {
                require(java.util.Arrays.equals(received.getSubProjectiles().get(index).velocity(),
                    fragmentBurst.getSubProjectiles().get(index).velocity()), "spawn velocity roundtrip");
            }
        } finally { spawnBuffer.release(); received.discard(); }
        var properties = rbasamoyai.createbigcannons.index.CBCMunitionPropertiesHandlers.PROJECTILE_BURST.getPropertiesOf(fragmentBurst);
        require(!properties.damage().ignoresEntityArmor(), "FLAK respects entity armor");
        require(properties.ballistics().penetration() <= 2.0f, "FLAK limited penetration");
        var impact = ShrapnelBurst.class.getDeclaredMethod("onSubProjectileHitEntity", EntityHitResult.class,
            rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile.class);
        impact.setAccessible(true);
        float[] damage = new float[2];
        for (int i=0;i<2;i++) {
            var target = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            target.setPos(origin.add(1,0,0));
            target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(i==0 ? 0 : 12);
            target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(i==0 ? 0 : 2);
            float before = target.getHealth();
            impact.invoke(fragmentBurst,new EntityHitResult(target),fragmentBurst.getSubProjectiles().getFirst());
            damage[i] = before-target.getHealth();
            target.discard();
        }
        require(damage[0]>0 && damage[1]>0 && damage[1]<damage[0], "unarmored and light armor damaged; armor mitigates");
        bursts.forEach(net.minecraft.world.entity.Entity::discard);
        for (var axis : java.util.List.of(new Vec3(1,0,0),new Vec3(0,-1,0),new Vec3(0,0,-1))) {
            for (int i=0;i<=20;i++) {
                var v=FlakEffect.fragmentVelocity(axis,i/20.0,i/21.0);
                double dot=v.normalize().dot(axis);
                double cone=Math.cos(Math.toRadians(com.cbcatfix.config.CbcatFixConfig.value(com.cbcatfix.config.CbcatFixConfig.FLAK_CONE)));
                require(i<12 ? dot>=cone : i<18 ? dot<=cone+1e-8 && dot>=0 : dot<=1e-8,"arbitrary-axis bands");
            }
        }
        var probe=CbcatFixMunitions.FLAK_FRAGMENT_BURST.get().create(level);
        probe.setPos(origin);
        var clip=FlakFragmentBurst.class.getDeclaredMethod("clipAndDamage",rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile.class);
        clip.setAccessible(true);
        var hitMethod=FlakFragmentBurst.class.getDeclaredMethod("onSubProjectileHitBlock",BlockHitResult.class,rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst.SubProjectile.class);
        hitMethod.setAccessible(true);
        var blockPos=net.minecraft.core.BlockPos.containing(origin.add(2,0,0));
        for(var block:java.util.List.of(net.minecraft.world.level.block.Blocks.GLASS,net.minecraft.world.level.block.Blocks.OAK_PLANKS,net.minecraft.world.level.block.Blocks.STONE,net.minecraft.world.level.block.Blocks.IRON_BLOCK)) {
            var old=level.getBlockState(blockPos);level.setBlockAndUpdate(blockPos,block.defaultBlockState());
            rbasamoyai.createbigcannons.CreateBigCannons.BLOCK_DAMAGE.damageBlock(blockPos, Float.MAX_VALUE,
                block.defaultBlockState(), level, (world, pos) -> {});
            int hitsToBreak = 0;
            long started = System.nanoTime();
            for(int i=0;i<24;i++) {
                probe.addSubProjectile(0,0,0,18,0,0);
                var part=probe.getSubProjectiles().getLast();
                boolean solidBefore=!level.getBlockState(blockPos).isAir();
                var result=(HitResult)clip.invoke(probe,part);
                if(result instanceof BlockHitResult blockHit && result.getType()==HitResult.Type.BLOCK) hitMethod.invoke(probe,blockHit,part);
                if(solidBefore && level.getBlockState(blockPos).isAir() && result.getType()==HitResult.Type.MISS)
                    require(part.velocity()[0]>0 && part.velocity()[0]<18,"penetrating fragment loses energy");
                if (solidBefore && level.getBlockState(blockPos).isAir()) hitsToBreak = i + 1;
                // The override has already applied block damage when it attempted continuation.
                probe.getSubProjectiles().clear();
            }
            boolean destroyed=level.getBlockState(blockPos).isAir();
            System.out.println("AIRBURST_MATERIAL "+block+" destroyed="+destroyed+" hits="+hitsToBreak+" microseconds="+(System.nanoTime()-started)/1000);
            if(block==net.minecraft.world.level.block.Blocks.GLASS || block==net.minecraft.world.level.block.Blocks.OAK_PLANKS) require(destroyed,"weak blocks destroyed by direct fragments");
            if(block==net.minecraft.world.level.block.Blocks.IRON_BLOCK) require(!destroyed,"metal resists fragment burst");
            level.setBlockAndUpdate(blockPos,old);
        }
        probe.discard();
        for(int payload:new int[]{1,2}) {
            var smallStack=RocketStackFactory.create(com.dsvv.cbcat.registry.ItemRegister.FLAK_ROCKET_ITEM.get(),rbasamoyai.createbigcannons.index.CBCItems.FLAK_AUTOCANNON_ROUND.get(),payload,100);
            var small=RocketProjectileFactory.create(smallStack,level);small.setPos(origin);small.setDeltaMovement(8,0,0);
            ((com.cbcatfix.mixin.RocketDetonationInvoker)small).cbcatfix$detonate(origin);
            ((com.cbcatfix.mixin.RocketDetonationInvoker)small).cbcatfix$detonate(origin);
            var smallBursts=level.getEntitiesOfClass(rbasamoyai.createbigcannons.munitions.autocannon.flak.FlakBurst.class,bounds);
            require(smallBursts.size()==1 && smallBursts.getFirst() instanceof FlakFragmentBurst burst
                && burst.getCaliber()==FlakCaliber.SMALL && burst.getSubProjectileCount()==32*payload, "small rocket uses the shared FLAK burst");
            smallBursts.forEach(net.minecraft.world.entity.Entity::discard);
        }
        return checks + FlakCoverChecks.run(level, origin) + AirburstLifecycleChecks.run(level, origin);
    }
}
