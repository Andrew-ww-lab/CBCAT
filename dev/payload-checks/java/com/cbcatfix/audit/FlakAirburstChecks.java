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
                require(burst.getSubProjectileCount() == (large ? 75 : 24) * payload, "FLAK fragment count");
                for (var fragment : burst.getSubProjectiles()) {
                    var v = new Vec3(fragment.velocity()[0], fragment.velocity()[1], fragment.velocity()[2]);
                    require(Math.abs(v.length() - 8) < 1e-5, "FLAK fixed fragment speed");
                    require(v.normalize().y >= Math.cos(Math.toRadians(22)) - 1e-5, "FLAK forward cone");
                }
                require(level.getEntitiesOfClass(rbasamoyai.createbigcannons.munitions.autocannon.ap_round.APAutocannonProjectile.class,bounds).isEmpty(), "no AP round cloud");
                burst.discard();
            }
        }
        shell.setPos(origin);shell.setDeltaMovement(1,0,0);
        var detonate = HeavyFlakProjectile.class.getDeclaredMethod("detonate", net.minecraft.core.Position.class);
        detonate.setAccessible(true);detonate.invoke(shell,origin);detonate.invoke(shell,origin);
        var bursts = level.getEntitiesOfClass(ShrapnelBurst.class,bounds);
        require(bursts.size()==1 && bursts.getFirst().getSubProjectileCount()==24,"heavy shell uses same smaller airburst once");
        bursts.forEach(net.minecraft.world.entity.Entity::discard);
        for (var axis : java.util.List.of(new Vec3(1,0,0),new Vec3(0,-1,0),new Vec3(0,0,-1))) {
            for (int i=0;i<=20;i++) {
                var v=FlakEffect.fragmentVelocity(axis,i/20.0,i/21.0);
                require(v.normalize().dot(axis)>=Math.cos(Math.toRadians(22))-1e-8,"arbitrary-axis cone");
            }
        }
        return checks;
    }
}
