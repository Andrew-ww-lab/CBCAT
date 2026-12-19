package com.cbcatfix.audit;

import com.cbcatfix.balance.BalanceDefaults;
import com.cbcatfix.rocket.MountedRocketStorage;
import com.cbcatfix.rocket.RadarLauncherCompat;
import com.cbcatfix.rocket.RadarRocketModel;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketFlightEffects;
import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketProjectileFactory;
import com.cbcatfix.rocket.RocketStackFactory;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketSteering;
import com.happysg.radar.api.weapon.WeaponShotAdapterRegistry;
import com.happysg.radar.api.weapon.WeaponShotContext;
import com.happysg.radar.api.weapon.WeaponShotProfile;
import com.happysg.radar.api.weapon.ballistics.RadarProjectileStep;
import com.happysg.radar.compat.cbc.CannonMountContext;
import com.happysg.radar.compat.cbc.CbcRadarWeaponAdapter;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;
import rbasamoyai.createbigcannons.cannons.CannonContraptionProviderBlock;
import rbasamoyai.createbigcannons.index.CBCBlocks;

/** Exercises the installed Radars adapter registry with in-memory CBC mounts. */
final class OptionalRadarWeaponChecks {
    static int run(ServerLevel world) throws Exception {
        // Two observed low paths also reached the target while the mount was still elevating.
        require(!RadarLauncherCompat.artilleryPitchAligned(new Vec3(0, 0, -1), 48.35), "medium early launch");
        require(!RadarLauncherCompat.artilleryPitchAligned(new Vec3(0, Math.tan(Math.toRadians(0.3)), -1), 50.25),
            "small early launch");
        require(RadarLauncherCompat.artilleryPitchAligned(new Vec3(1, 1, 0), 45.1), "aligned at another yaw");
        require(!RadarLauncherCompat.artilleryPitchAligned(new Vec3(1, 1, 0), 44.8), "past requested elevation");
        require(!RadarLauncherCompat.artilleryPitchAligned(Vec3.ZERO, 0), "invalid launcher direction");
        int checks = 5;
        String[][] tiers = {
            {"cbc_at:steel_rocket_pod_breech", "cbc_at:steel_rocket_pod_rail", "cbc_at:he_rocket_item"},
            {"cbc_at:wrought_iron_medium_rocket_rail_breech", "cbc_at:wrought_iron_medium_rocket_rail", "cbc_at:medium_he_rocket_item"},
            {"cbcatfix:big_rocket_rail_breech", "cbcatfix:big_rocket_rail", "cbcatfix:big_he_rocket"}
        };
        for (int tier = 0; tier < tiers.length; tier++) {
            var fixture = new SchematicLevel(world) {
                @Override public void blockEntityChanged(BlockPos pos) {}
            };
            var root = new BlockPos(0, 81, 0);
            for (int i = 0; i < (tier == 2 ? 3 : 2); i++) {
                var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(tiers[tier][i == 0 ? 0 : 1]));
                var pos = root.north(i);
                fixture.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH), 3);
                if (fixture.getBlockEntity(pos) instanceof com.simibubi.create.foundation.blockEntity.SmartBlockEntity be)
                    be.initialize();
            }
            var provider = (CannonContraptionProviderBlock) fixture.getBlockState(root).getBlock();
            var cannon = provider.getCannonContraption();
            require(cannon.assemble(fixture, root), "assembly");
            fixture.setBlock(root.below(), CBCBlocks.CANNON_MOUNT.getDefaultState(), 3);
            var mount = (CannonMountBlockEntity) fixture.getBlockEntity(root.below());
            mount.initialize();
            var entity = PitchOrientedContraptionEntity.create(world, cannon, Direction.NORTH, mount);
            var field = CannonMountBlockEntity.class.getDeclaredField("mountedContraption");
            field.setAccessible(true);
            field.set(mount, entity);
            var adapter = new CbcRadarWeaponAdapter(world, CannonMountContext.of(mount));
            var context = new WeaponShotContext(world, adapter.createContext(world));
            if (tier == 0 && net.neoforged.fml.ModList.get().isLoaded("kaboom_radars_fix")) {
                checks += KaboomRadarBridgeChecks.run(world, mount, entity, field);
            }
            var empty = WeaponShotAdapterRegistry.resolve(context);
            require(empty != null && !empty.canTriggerFire() && "rocket_launcher_empty".equals(empty.diagnosticReason()), "empty launcher disabled");
            var storage = (MountedRocketStorage) cannon.presentBlockEntities.get(cannon.getStartPos());
            var rocket = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(tiers[tier][2])));
            require(!rocket.isEmpty(), "registered rocket");
            rocket.set(RocketComponents.PROPELLANT.get(), 1);
            storage.cbcatfix$setRocketInSlot(0, rocket);
            ((com.cbcatfix.rocket.LauncherReadiness)cannon).cbcatfix$startSlot(cannon.getStartPos(), 0);
            var before = cannon.writeNBT(world.registryAccess(), false);
            var loaded = WeaponShotAdapterRegistry.resolve(context);
            require(loaded != null && loaded.fingerprint().startsWith("cbcatfix:"), "native registry selects rocket adapter");
            require(before.equals(cannon.writeNBT(world.registryAccess(), false)), "profile lookup is read-only");
            require(!loaded.canTriggerFire() && "rocket_launcher_arming".equals(loaded.diagnosticReason()),
                "arming reports the existing firing lock");
            for (int tick = 0; tick < com.cbcatfix.rocket.LauncherReadiness.duration(com.cbcatfix.rocket.RocketBalance.Tier.values()[tier]); tick++)
                cannon.tick(world, entity);
            var ready = WeaponShotAdapterRegistry.resolve(context);
            require(ready != null && ready.canTriggerFire() && ready.aimMode() == WeaponShotProfile.AimMode.BALLISTIC,
                "armed rocket provides a ballistic profile");
            require(ready.projectileModel() instanceof RadarRocketModel && ready.projectileModel().usesCustomDynamics(),
                "the launcher uses ART motor dynamics");
            var model = (RadarRocketModel) ready.projectileModel();
            rocket.set(RocketComponents.SOCKET.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(com.cbcatfix.munitions.CbcatFixMunitions.ROCKET_CONTROL_MODULE.get().getDefaultInstance())));
            var projectile = RocketProjectileFactory.create(rocket, world);
            var payload = (RocketPayloadAccess) projectile;
            require(payload.cbcatfix$flightState().activeRadarEquipped,
                "launch without network has equipment but no homing");
            storage.cbcatfix$setRocketInSlot(0, rocket);
            var equipped = WeaponShotAdapterRegistry.resolve(context);
            require(equipped != null && model.equals(equipped.projectileModel()),
                "a module does not change pre-launch motion");
            require(model.muzzleSpeed() == BalanceDefaults.EJECTION_SPEED
                && model.fuelTicks() == payload.cbcatfix$getPoweredFlightTicks()
                && model.cruiseSpeed() == payload.cbcatfix$getMaxPoweredSpeed(), "match spawned projectile");

            var forward = new Vec3(0, 0, -1);
            var inherited = new Vec3(0.4, 0, 0);
            var velocity = forward.scale(model.muzzleSpeed()).add(inherited);
            RocketFlightEffects.setForward(projectile, forward);
            var forces = RocketSteering.poweredForces(projectile, velocity, payload.cbcatfix$getMaxPoweredSpeed());
            var dynamics = model.createDynamics(Vec3.ZERO, forward, inherited);
            var result = new RadarProjectileStep();
            dynamics.step(0, 0, 0, 0, velocity.x, velocity.y, velocity.z, null, result);
            require(velocity.add(forces).distanceTo(new Vec3(result.velocityX, result.velocityY, result.velocityZ)) < 1e-8,
                "inherited motion and thrust agree with the projectile");
            require(velocity.add(forces.scale(0.5)).distanceTo(new Vec3(result.positionX, result.positionY, result.positionZ)) < 1e-8,
                "CBC integrates half the acceleration into position");
            dynamics.step(model.fuelTicks(), 0, 0, 0, 0, 0, -1, null, result);
            require(Math.abs(result.velocityY - model.gravity()) < 1e-8
                && Math.abs(result.velocityZ + 1 - Math.min(1, model.drag() * model.dragDensity())) < 1e-8,
                "first unpowered tick uses airframe gravity and drag");
            double flightTime = model.estimateFlightTicks(96);
            require(flightTime > 96 / model.cruiseSpeed() && flightTime < 96 / model.muzzleSpeed(),
                "flight time includes acceleration");
            var heavier = rocket.copy();
            heavier.set(RocketComponents.PROPELLANT.get(), RocketStackFactory.maxPropellant(RocketBalance.Tier.values()[tier]));
            storage.cbcatfix$setRocketInSlot(0, heavier);
            var updated = WeaponShotAdapterRegistry.resolve(context);
            require(updated != null && !updated.fingerprint().equals(equipped.fingerprint()), "changed loadout invalidates aim");
            var heavyModel = (RadarRocketModel) updated.projectileModel();
            require(heavyModel.gravity() == model.gravity() && heavyModel.drag() < model.drag(),
                "heavier rocket has less deceleration with the same gravity");
            var heavyProjectile = RocketProjectileFactory.create(heavier, world);
            heavyProjectile.setPos(world.getSharedSpawnPos().above(100).getCenter());
            heavyProjectile.setDeltaMovement(forward);
            RocketFlightEffects.setForward(heavyProjectile, forward);
            ((RocketPayloadAccess) heavyProjectile).cbcatfix$setPoweredFlightTicks(0);
            heavyModel.createDynamics(Vec3.ZERO, forward, Vec3.ZERO)
                .step(heavyModel.fuelTicks(), 0, 0, 0, 0, 0, -1, null, result);
            heavyProjectile.tick();
            require(heavyProjectile.getDeltaMovement().distanceTo(new Vec3(result.velocityX, result.velocityY, result.velocityZ)) < 1e-8,
                "heavy rocket coast agrees with the radar prediction");
            field.set(mount, null);
            require(WeaponShotAdapterRegistry.resolve(context) == null, "detached mount ignored");
            checks += 19;
        }
        System.out.println("CBCAT RADARS WEAPON: " + checks + " assertions passed");
        return checks;
    }

    private static void require(boolean value, String label) {
        if (!value) throw new AssertionError(label);
    }
}
