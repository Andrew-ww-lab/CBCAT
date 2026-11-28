package com.cbcatfix.audit;

import com.cbcatfix.config.CbcatFixConfig;
import com.cbcatfix.munitions.BigClusterRocketProjectile;
import com.cbcatfix.munitions.ClusterPayload;
import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketProjectileFactory;
import com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractFuzedHeavyAutocannonProjectile;
import com.dsvv.cbcat.cluster_munition.FuzedClusterProjectile;
import com.dsvv.cbcat.registry.DataComponentRegistry;
import com.dsvv.cbcat.registry.EntityRegister;
import net.minecraft.core.Position;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Exercises the real detonation entry points while intercepting spawned entities before world insertion. */
final class ClusterDispersionChecks {
    static int run(ServerLevel level) throws Exception {
        var parts = new ArrayList<AbstractFuzedHeavyAutocannonProjectile>();
        Consumer<EntityJoinLevelEvent> capture = event -> {
            if (event.getEntity() instanceof AbstractFuzedHeavyAutocannonProjectile part) {
                parts.add(part);
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(capture);
        int checks = 0;
        try {
            for (String type : List.of("tooltip.cbc_at.ha_he", "tooltip.cbc_at.ha_hef",
                ClusterPayload.FLAK, "tooltip.cbc_at.ha_smoke")) {
                for (Vec3 velocity : List.of(new Vec3(8, 0, 0), new Vec3(-8, 0, 0),
                    new Vec3(0, 8, 0), new Vec3(0, -8, 0), new Vec3(0, 0, 8),
                    new Vec3(0, 0, -8), new Vec3(3, -4, 5), new Vec3(-3, 4, -5), Vec3.ZERO)) {
                    for (int payloads = 0; payloads <= 2; payloads++) {
                        parts.clear();
                        int count = payloads == 2 ? 16 : 8;
                        ItemStack[] fuzes = new ItemStack[count];
                        for (int i = 0; i < count; i++) {
                            fuzes[i] = CBCItems.TIMED_FUZE.asStack();
                            fuzes[i].set(CBCDataComponents.FUZE_TIMER, 100 + i);
                        }
                        AbstractCannonProjectile carrier;
                        Class<?> carrierClass;
                        if (payloads == 0) {
                            var shell = EntityRegister.CLUSTER_PROJECTILE.create(level);
                            shell.setProjectile(type);
                            shell.setSecondaryFuze(fuzes);
                            carrier = shell;
                            carrierClass = FuzedClusterProjectile.class;
                        } else {
                            var stack = BuiltInRegistries.ITEM.get(ResourceLocation.parse("cbcatfix:big_cluster_rocket")).getDefaultInstance();
                            var rocket = (BigClusterRocketProjectile) RocketProjectileFactory.create(stack, level);
                            var payload = com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.asStack();
                            payload.set(DataComponentRegistry.CLUSTER_PROJECTILE, type);
                            payload.set(DataComponentRegistry.CLUSTER_FUZES, ItemContainerContents.fromItems(Arrays.asList(fuzes)));
                            rocket.setPayload(payload);
                            ((RocketPayloadAccess) rocket).cbcatfix$configurePayload(payloads, ItemStack.EMPTY, false);
                            carrier = rocket;
                            carrierClass = BigClusterRocketProjectile.class;
                        }
                        carrier.setPos(Vec3.atCenterOf(level.getSharedSpawnPos()).add(0, 20, 0));
                        carrier.setDeltaMovement(velocity);
                        // Deliberately disagree with velocity to catch use of stale visual orientation.
                        carrier.setOrientation(new Vec3(0, 0, 1));
                        var detonate = carrierClass.getDeclaredMethod("detonate", Position.class);
                        detonate.setAccessible(true);
                        detonate.invoke(carrier, carrier.position());
                        require(parts.size() == count, "part count");
                        checks++;
                        Vec3 axis = velocity.lengthSqr() > 0 ? velocity.normalize() : carrier.getOrientation().normalize();
                        double speed = payloads == 0
                            ? velocity.length() * CbcatFixConfig.value(CbcatFixConfig.CLUSTER_SUBMUNITION_SPEED_SCALE)
                            : Math.min(CbcatFixConfig.value(CbcatFixConfig.CLUSTER_ROCKET_MAX_SPEED),
                                Math.max(.5, velocity.length() * CbcatFixConfig.value(CbcatFixConfig.CLUSTER_ROCKET_SPEED_SCALE)));
                        for (int i = 0; i < count; i++) {
                            var part = parts.get(i);
                            Vec3 movement = part.getDeltaMovement();
                            require(Double.isFinite(movement.lengthSqr()), "finite movement");
                            require(Math.abs(movement.length() - speed) < 1e-5, "configured speed");
                            require(movement.lengthSqr() < 1e-12
                                || movement.normalize().dot(axis) >= Math.cos(Math.toRadians(30)) - 1e-6, "forward cone");
                            require(ItemStack.isSameItemSameComponents(part.getFuze(), fuzes[i]), "individual fuze");
                            checks += 4;
                        }
                        if (payloads == 0) {
                            detonate.invoke(carrier, carrier.position());
                            require(parts.size() == count, "single shell deployment");
                            checks++;
                        }
                    }
                }
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(capture);
        }
        System.out.println("CLUSTER DISPERSION CHECKS PASSED: " + checks);
        return checks;
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Cluster dispersion: " + description);
    }
}
