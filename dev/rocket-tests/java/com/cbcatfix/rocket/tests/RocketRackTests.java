package com.cbcatfix.rocket.tests;

import com.cbcatfix.munitions.CbcatFixMunitions;
import com.cbcatfix.rocket.MountedRocketInteraction;
import com.cbcatfix.rocket.MountedRocketStorage;
import com.cbcatfix.rocket.RocketAttachmentZones.Part;
import com.cbcatfix.rocket.RocketBalance;
import com.cbcatfix.rocket.RocketBlock;
import com.cbcatfix.rocket.RocketBlockEntity;
import com.cbcatfix.rocket.RocketComponents;
import com.cbcatfix.rocket.RocketControlModule;
import com.cbcatfix.rocket.RocketFinState;
import com.cbcatfix.rocket.RocketFlightEffects;
import com.cbcatfix.rocket.RocketGeometry;
import com.cbcatfix.rocket.RocketGroundPlacement;
import com.cbcatfix.rocket.RocketMounts;
import com.cbcatfix.rocket.RocketPayloadAccess;
import com.cbcatfix.rocket.RocketPlacementCandidate;
import com.cbcatfix.rocket.RocketRackBlock;
import com.cbcatfix.rocket.RocketRackBlockEntity;
import com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumFuzedRocket;
import com.dsvv.cbcat.registry.ItemRegister;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.index.CBCItems;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedProjectileBlock;

@GameTestHolder("cbcatfix")
@PrefixGameTestTemplate(false)
public class RocketRackTests {
    private static final BlockPos ORIGIN = new BlockPos(5, 3, 3);

    private static RocketRackBlockEntity place(GameTestHelper helper, RocketRackBlock block, Direction facing) {
        var rack = placeEnd(helper, ORIGIN, block, facing);
        extend(helper, rack, block.length() - 1);
        return rack;
    }

    private static RocketRackBlockEntity placeEnd(GameTestHelper helper, BlockPos pos, RocketRackBlock block, Direction facing) {
        helper.setBlock(pos, block.defaultBlockState().setValue(RocketRackBlock.FACING, facing));
        return RocketRackBlock.rackAt(helper.getLevel(), helper.absolutePos(pos));
    }

    private static BlockHitResult slotHit(RocketRackBlockEntity rack, int slot, int section) {
        var facing = rack.facing();
        BlockPos pos = rack.getBlockPos().relative(facing, section);
        var model = rack.modelCenter(slot);
        var cursor = Vec3.atLowerCornerOf(pos).add(model.with(facing.getAxis(), 0.5));
        var outward = rack.getBlockState().getValue(RocketRackBlock.MOUNT).support(facing).getOpposite();
        return new BlockHitResult(cursor.relative(outward, 0.125), outward, pos, false);
    }

    private static BlockHitResult checkRackHit(GameTestHelper helper, RocketRackBlockEntity rack, int slot,
                                               int section, boolean loaded) {
        var facing = rack.facing();
        var out = rack.getBlockState().getValue(RocketRackBlock.MOUNT).support(facing).getOpposite();
        var pos = rack.getBlockPos().relative(facing, section);
        var level = helper.getLevel();
        var state = level.getBlockState(pos);
        var center = Vec3.atLowerCornerOf(pos).add(rack.modelCenter(slot).with(facing.getAxis(), 0.5));
        double y = loaded ? 8 + RocketGeometry.stackBodyWidth(rack.tier()) * 8 : switch (rack.tier()) {
            case SMALL -> section == 0 ? 6.875 : 6.5;
            case MEDIUM -> section == 0 ? 5.875 : 5.75;
            case BIG -> section == 0 ? 4.875 : 4.75;
        };
        var expected = center.relative(out, (y - 8) / 16);
        var start = center.relative(out, 0.6);
        var end = center.relative(out, -0.6);
        var hit = state.getShape(level, pos).clip(start, end, pos);
        var collision = state.getCollisionShape(level, pos).clip(start, end, pos);
        String label = rack.tier() + " " + facing + "/" + out + " slot " + slot + " section " + section;
        helper.assertTrue(hit != null && hit.getDirection() == out && hit.getLocation().distanceToSqr(expected) < 1e-12,
            "Outline does not match model " + label);
        helper.assertTrue(collision != null && collision.getLocation().distanceToSqr(expected) < 1e-12,
            "Collision does not match model " + label);
        return hit;
    }

    private static boolean addSection(Player player, BlockPos last) {
        var hit = new BlockHitResult(Vec3.atCenterOf(last), Direction.UP, last, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        return player.getMainHandItem().useOn(context).consumesAction();
    }

    private static void extend(GameTestHelper helper, RocketRackBlockEntity rack, int count) {
        if (count == 0) return;
        var block = (RocketRackBlock) rack.getBlockState().getBlock();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block.sectionItem(), count));
        for (int i = 0; i < count; i++) {
            helper.assertTrue(addSection(player, rack.getBlockPos().relative(rack.facing(), i)), "Failed to append " + i);
            helper.assertTrue(player.getMainHandItem().getCount() == count - 1 - i, "Expected exactly one item per extension");
        }
    }

    private static ItemStack small() {
        return ItemRegister.HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(18);
    }

    private static ItemStack medium() {
        return ItemRegister.MEDIUM_HE_ROCKET_ITEM.get().getCreativeTabCartridgeItem(36);
    }

    private static List<AbstractCannonProjectile> projectiles(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(AbstractCannonProjectile.class,
            new AABB(helper.absolutePos(ORIGIN)).inflate(5));
    }

    @GameTest(template = "rocket_empty")
    public static void rackSizesAndDirections(GameTestHelper helper) {
        var blocks = List.of(CbcatFixMunitions.SMALL_ROCKET_RACK.get(), CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(),
            CbcatFixMunitions.LARGE_ROCKET_RACK.get());
        var items = List.of(small(), medium(), new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get()));
        int[] capacities = {5, 3, 2};
        for (int i = 0; i < blocks.size(); i++) {
            for (Direction facing : Direction.values()) {
                // Keep the entire three-section rack and the space ahead inside the test structure.
                BlockPos origin = ORIGIN.relative(facing, facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? -3 : -2);
                helper.setBlock(origin, blocks.get(i).defaultBlockState().setValue(RocketRackBlock.FACING, facing));
                var rack = RocketRackBlock.rackAt(helper.getLevel(), helper.absolutePos(origin));
                extend(helper, rack, i);
                for (int j = 0; j <= i; j++) {
                    BlockPos pos = rack.getBlockPos().relative(facing, j);
                    helper.assertTrue(RocketRackBlock.rackAt(helper.getLevel(), pos) == rack, "Wrong rack section " + i + "/" + facing);
                    helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, facing) == rack.inventory(),
                        "Section has a different inventory");
                }
                helper.assertTrue(RocketRackBlock.rackAt(helper.getLevel(), rack.getBlockPos().relative(facing, i + 1)) == null,
                    "Rack extends beyond its length");
                var slot = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, rack.getBlockPos(), Direction.WEST);
                helper.assertTrue(slot != null && slot.getSlots() == capacities[i], "Wrong slot count");
                for (int j = 0; j < items.size(); j++) {
                    var remainder = slot.insertItem(0, items.get(j), true);
                    helper.assertTrue(remainder.isEmpty() == (i == j), "Size filter failed");
                }
                helper.assertTrue(slot.getStackInSlot(0).isEmpty(), "Simulation consumed a rocket");
                var rocket = items.get(i).copyWithCount(2);
                rocket.set(RocketComponents.PROPELLANT.get(), 1);
                var module = new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
                module.set(RocketComponents.PROGRAM.get(), "out = 12;");
                rocket.set(RocketComponents.SOCKET.get(), ItemContainerContents.fromItems(List.of(module)));
                helper.assertTrue(slot.insertItem(0, rocket, false).getCount() == 1, "Wrong slot capacity");
                BlockPos power = origin.relative(facing.getOpposite());
                helper.setBlock(power, Blocks.REDSTONE_BLOCK);
                var spawned = projectiles(helper);
                helper.assertTrue(spawned.size() == 1 && slot.getStackInSlot(0).isEmpty(), "Expected one launch " + i + "/" + facing);
                var entity = spawned.getFirst();
                helper.assertTrue(RocketBalance.tierForProjectile(entity) == rack.tier(), "Changed rocket size");
                helper.assertTrue(RocketFlightEffects.forward(entity).dot(Vec3.atLowerCornerOf(facing.getNormal())) > 0.999,
                    "Wrong facing " + facing);
                var flight = ((RocketPayloadAccess) entity).cbcatfix$flightState();
                Vec3 start = Vec3.atLowerCornerOf(rack.getBlockPos()).add(rack.modelCenter(0));
                helper.assertTrue(entity.position().distanceToSqr(start) < 1e-10 && flight.isOnRack(),
                    "Did not start at the loaded slot " + i + "/" + facing);
                var equipped = flight.controlModule;
                helper.assertTrue(ItemStack.isSameItemSameComponents(module, equipped), "Lost module on launch " + i);
                Vec3 axis = Vec3.atLowerCornerOf(facing.getNormal());
                double speed = entity.getDeltaMovement().dot(axis);
                entity.tick();
                helper.assertTrue(entity.isAlive() && entity.getDeltaMovement().dot(axis) > speed
                    && entity.position().subtract(start).dot(axis) > 0, "No initial acceleration " + i + "/" + facing);
                entity.discard();
                helper.setBlock(power, Blocks.AIR);
                helper.setBlock(origin, Blocks.AIR);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackAcceleratesThroughExtensions(GameTestHelper helper) {
        var block = CbcatFixMunitions.MEDIUM_ROCKET_RACK.get();
        // Leave enough room for the first free tick before the GameTest boundary.
        var origin = ORIGIN.west(3);
        var rack = placeEnd(helper, origin, block, Direction.EAST);
        int length = 7;
        extend(helper, rack, length - 1);
        var other = placeEnd(helper, origin.south(), block, Direction.EAST);
        extend(helper, other, 1);
        rack.inventory().insertItem(2, medium(), false);
        Vec3 start = Vec3.atLowerCornerOf(rack.getBlockPos()).add(rack.modelCenter(2));
        helper.setBlock(origin.east(length - 1).below(), Blocks.REDSTONE_BLOCK);
        var entity = projectiles(helper).getFirst();
        var flight = ((RocketPayloadAccess) entity).cbcatfix$flightState();
        helper.assertTrue(entity.position().distanceToSqr(start) < 1e-10, "Spawn skipped part of the rack");
        var level = helper.getLevel();
        var collision = CollisionContext.of(entity);
        var last = rack.getBlockPos().east(length - 1);
        helper.assertTrue(level.getBlockState(last).getCollisionShape(level, last, collision).isEmpty()
            && !level.getBlockState(last).getCollisionShape(level, last).isEmpty()
            && !other.getBlockState().getCollisionShape(level, other.getBlockPos(), collision).isEmpty(),
            "Rack collision exemption leaked to other entities or racks");
        int ticks = 0;
        while (flight.isOnRack() && ticks++ < 12) {
            double x = entity.getX();
            double speed = entity.getDeltaMovement().x;
            entity.tick();
            double next = entity.getDeltaMovement().x;
            helper.assertTrue(entity.isAlive() && next > speed && Math.abs(entity.getX() - x - (speed + next) * 0.5) < 1e-6,
                "Discontinuous movement on tick " + ticks);
            helper.assertTrue(entity.getY() == start.y && entity.getZ() == start.z, "Left the slot axis");
            boolean pastEnd = entity.getX() - start.x >= length;
            helper.assertTrue(flight.hasClearedLauncher() == pastEnd && flight.isOnRack() != pastEnd,
                "Release did not follow the rear past the final extension");
            if (pastEnd) {
                float split = (float) ((length - (x - start.x)) / (entity.getX() - x));
                helper.assertTrue(rack.getBlockPos().equals(flight.rackOrigin(split * 0.5f))
                    && !flight.isOnRack((1 + split) * 0.5f),
                    "Model changed before or after the interpolated rear reached the end");
            }
            if (ticks == 1) {
                helper.assertTrue(flight.isOnRack(), "Skipped the extended rack");
                checkRackPersistence(helper, entity, last);
            }
        }
        helper.assertTrue(flight.hasClearedLauncher() && !level.getBlockState(last).getCollisionShape(level, last, collision).isEmpty(),
            "Rocket never detached or kept bypassing the rack");
        double speed = entity.getDeltaMovement().x;
        entity.tick();
        helper.assertTrue(!flight.isOnRack(0) && entity.isAlive() && entity.getDeltaMovement().x >= speed, "Lost speed after detaching at "
            + entity.position() + " speed " + speed + " -> " + entity.getDeltaMovement());
        entity.discard();
        helper.succeed();
    }

    private static void checkRackPersistence(GameTestHelper helper, AbstractCannonProjectile entity, BlockPos last) {
        var level = helper.getLevel();
        var restored = (AbstractCannonProjectile) entity.getType().create(level);
        restored.load(entity.saveWithoutId(new CompoundTag()));
        var tracked = (AbstractCannonProjectile) entity.getType().create(level);
        var data = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            entity.writeSpawnData(data);
            tracked.readSpawnData(data);
            helper.assertTrue(!data.isReadable(), "Leftover bytes after reading rack spawn");
        } finally {
            data.release();
        }
        for (var copy : List.of(restored, tracked)) {
            var flight = ((RocketPayloadAccess) copy).cbcatfix$flightState();
            helper.assertTrue(flight.isOnRack() && !flight.hasClearedLauncher()
                && level.getBlockState(last).getCollisionShape(level, last, CollisionContext.of(copy)).isEmpty(),
                "Lost rack path on reload or late tracking");
        }
    }

    @GameTest(template = "rocket_empty")
    public static void rackNeedsNewPulse(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(), Direction.EAST);
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, medium().copyWithCount(2));
        helper.useBlock(ORIGIN, player);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "Manual load did not consume one");
        helper.setBlock(ORIGIN.north(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(ORIGIN.below(), Blocks.AIR);
        helper.assertTrue(projectiles(helper).isEmpty(), "Fired on reload or while continuously powered");
        helper.setBlock(ORIGIN.north(), Blocks.AIR);
        helper.setBlock(ORIGIN.east(2), Blocks.STONE);
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(ORIGIN.east(2), Blocks.AIR);
        helper.assertTrue(projectiles(helper).isEmpty() && rack.nextOccupiedSlot() == 1, "Blocked rack consumed item");
        helper.setBlock(ORIGIN.below(), Blocks.AIR);
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        var spawned = projectiles(helper);
        helper.assertTrue(spawned.size() == 1, "Missed next pulse");
        spawned.getFirst().discard();
        helper.useBlock(ORIGIN, player);
        helper.setBlock(ORIGIN.north(), Blocks.STONE);
        helper.assertTrue(projectiles(helper).isEmpty() && player.getMainHandItem().isEmpty(), "Fired twice on one pulse");
        helper.useBlock(ORIGIN, player);
        helper.assertTrue(rack.nextOccupiedSlot() == -1 && player.getInventory().contains(medium()), "Manual unload failed");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackRefusesExtraItems(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.SMALL_ROCKET_RACK.get(), Direction.NORTH);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = rack.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, medium());
        helper.useBlock(ORIGIN, player, hit);
        helper.assertTrue(ItemStack.matches(medium(), player.getMainHandItem()) && rack.inventory().getStackInSlot(0).isEmpty(),
            "Wrong size consumed a rocket");
        for (int i = 0; i < 5; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, small());
            helper.useBlock(ORIGIN, player, slotHit(rack, i, 0));
            helper.assertTrue(player.getMainHandItem().isEmpty() && !rack.inventory().getStackInSlot(i).isEmpty(), "Load failed " + i);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, small());
        helper.useBlock(ORIGIN, player, hit);
        helper.assertTrue(ItemStack.matches(small(), player.getMainHandItem()) && helper.getLevel().isEmptyBlock(pos.above()),
            "Full rack allowed ground placement");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void oneSignalTwoRacks(GameTestHelper helper) {
        var first = place(helper, CbcatFixMunitions.SMALL_ROCKET_RACK.get(), Direction.EAST);
        helper.setBlock(ORIGIN.south(2), CbcatFixMunitions.LARGE_ROCKET_RACK.get().defaultBlockState()
            .setValue(RocketRackBlock.FACING, Direction.EAST));
        var second = (RocketRackBlockEntity) helper.getLevel().getBlockEntity(first.getBlockPos().south(2));
        extend(helper, second, 2);
        first.inventory().insertItem(0, small(), false);
        second.inventory().insertItem(0, new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get()), false);
        helper.setBlock(ORIGIN.south(), Blocks.REDSTONE_BLOCK);
        var spawned = projectiles(helper);
        helper.assertTrue(spawned.size() == 2, "Shared signal did not activate both racks");
        for (var entity : spawned) {
            double start = entity.getX();
            entity.tick();
            helper.assertTrue(entity.isAlive() && entity.getX() > start, "Rocket did not leave its own rack");
            entity.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackArmTransfer(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(), Direction.NORTH);
        helper.setBlock(ORIGIN.south(2), AllBlocks.MECHANICAL_ARM.get());
        var arm = (ArmBlockEntity) helper.getLevel().getBlockEntity(rack.getBlockPos().south(2));
        var front = rack.getBlockPos().north();
        var point = ArmInteractionPoint.create(helper.getLevel(), front, helper.getLevel().getBlockState(front));
        helper.assertTrue(arm != null && point != null, "Create could not select the rack");
        helper.assertTrue(point.insert(arm, medium(), true).isEmpty() && rack.inventory().getStackInSlot(0).isEmpty(),
            "Arm simulation mutated or rejected an empty rack");
        helper.assertTrue(!point.insert(arm, small(), false).isEmpty(), "Arm loaded wrong size");
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(point.insert(arm, medium(), false).isEmpty(), "Arm could not load slot " + i);
        }
        helper.assertTrue(!point.insert(arm, medium(), false).isEmpty(), "Arm overfilled the rack");
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        var spawned = projectiles(helper);
        helper.assertTrue(spawned.size() == 1 && point.insert(arm, medium(), false).isEmpty(), "Arm could not reload");
        spawned.getFirst().discard();
        helper.assertTrue(rack.nextOccupiedSlot() == 1, "Refill skipped the remaining rockets");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackCancelledSpawn(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.SMALL_ROCKET_RACK.get(), Direction.EAST);
        var stack = small();
        rack.inventory().insertItem(0, stack.copy(), false);
        Consumer<EntityJoinLevelEvent> cancel = event -> {
            if (event.getLevel() == helper.getLevel() && event.getEntity() instanceof AbstractCannonProjectile rocket
                && rocket.blockPosition().equals(rack.getBlockPos())) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(cancel);
        try {
            helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        } finally {
            NeoForge.EVENT_BUS.unregister(cancel);
        }
        helper.assertTrue(projectiles(helper).isEmpty() && ItemStack.matches(stack, rack.inventory().getStackInSlot(0)),
            "Cancelled spawn lost the stored item");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackPersistenceAndDrop(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.SMALL_ROCKET_RACK.get(), Direction.NORTH);
        var registries = helper.getLevel().registryAccess();
        var empty = rack.getUpdateTag(registries);
        var original = small();
        original.set(RocketComponents.PROPELLANT.get(), 3);
        rack.inventory().insertItem(0, original.copy(), false);
        var copy = new RocketRackBlockEntity(rack.getBlockPos(), rack.getBlockState());
        copy.loadWithComponents(rack.getUpdateTag(registries), registries);
        helper.assertTrue(ItemStack.matches(original, copy.inventory().getStackInSlot(0)), "Lost stored components");
        var legacy = new CompoundTag();
        legacy.put("Rocket", original.saveOptional(registries));
        copy.loadWithComponents(legacy, registries);
        helper.assertTrue(ItemStack.matches(original, copy.inventory().getStackInSlot(0)) && copy.inventory().getSlots() == 5,
            "Old rack did not migrate into the first slot");
        copy.loadWithComponents(empty, registries);
        helper.assertTrue(copy.inventory().getStackInSlot(0).isEmpty(), "Empty update left a ghost item");
        helper.setBlock(ORIGIN, Blocks.AIR);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(rack.getBlockPos()).inflate(1));
        helper.assertTrue(drops.size() == 1 && ItemStack.matches(drops.getFirst().getItem(), original), "Wrong contents dropped");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackSequenceAndSharedSignal(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(), Direction.EAST);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 3; i++) {
            var stack = medium();
            stack.set(RocketComponents.PROPELLANT.get(), i + 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.useBlock(ORIGIN.east(), player, slotHit(rack, i, 1));
            helper.assertTrue(player.getMainHandItem().isEmpty(), "Front part did not load");
        }

        for (int i = 0; i < 3; i++) {
            helper.setBlock(ORIGIN.east().below(), Blocks.REDSTONE_BLOCK);
            helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
            helper.setBlock(ORIGIN.east().below(), Blocks.AIR);
            var spawned = projectiles(helper);
            helper.assertTrue(spawned.size() == 1, "More than one shot per shared pulse");
            var entity = spawned.getFirst();
            helper.assertTrue(((RocketPayloadAccess) entity).cbcatfix$flightState().propellantCount == i + 1, "Mixed up slots");
            helper.assertTrue(rack.inventory().getStackInSlot(i).isEmpty(), "Wrong slot emptied");
            entity.discard();
            helper.setBlock(ORIGIN.below(), Blocks.AIR);
        }
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(projectiles(helper).isEmpty(), "Empty rack fired");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackDropFromFront(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(), Direction.EAST);
        for (int i = 0; i < 3; i++) rack.inventory().insertItem(i, medium(), false);
        var level = helper.getLevel();
        var front = rack.getBlockPos().east();
        level.destroyBlock(front, true);
        helper.assertTrue(level.isEmptyBlock(front) && !rack.isRemoved() && !rack.isComplete(), "Broken extension removed the end");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(front).inflate(2));
        int extensions = 0;
        int rockets = 0;
        for (var entity : drops) {
            var item = entity.getItem();
            if (item.is(CbcatFixMunitions.MEDIUM_ROCKET_RACK_SECTION.get())) extensions += item.getCount();
            if (item.is(medium().getItem())) rockets += item.getCount();
        }
        helper.assertTrue(extensions == 1 && rockets == 3 && rack.nextOccupiedSlot() == -1, "Wrong extension or contents drops");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void fiveSlotsAndSavedOrder(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.SMALL_ROCKET_RACK.get(), Direction.EAST);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var level = helper.getLevel();
        for (int i : new int[]{4, 1, 3, 0, 2}) {
            var hit = slotHit(rack, i, 0);
            var stack = small();
            stack.set(RocketComponents.PROPELLANT.get(), i + 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var preview = RocketPlacementCandidate.resolve(level, player, hit, stack);
            helper.assertTrue(preview != null && preview.center().equals(rack.modelCenter(i)), "Wrong preview " + i);
            helper.useBlock(ORIGIN, player, hit);
        }
        helper.assertTrue(RocketPlacementCandidate.resolve(level, player, slotHit(rack, 0, 0), small()) == null, "Full rack has a ghost");
        for (int i = 0; i < 5; i++) {
            helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
            var spawned = projectiles(helper);
            helper.assertTrue(spawned.size() == 1, "Wrong number of entities on pulse " + i);
            var entity = spawned.getFirst();
            helper.assertTrue(((RocketPayloadAccess) entity).cbcatfix$flightState().propellantCount == i + 1, "Lost slot order");
            entity.discard();
            helper.setBlock(ORIGIN.below(), Blocks.AIR);
            if (i == 1) {
                rack.inventory().insertItem(0, small(), false);
                var saved = rack.saveWithoutMetadata(level.registryAccess());
                rack.clearContent();
                rack.loadWithComponents(saved, level.registryAccess());
                helper.assertTrue(rack.nextOccupiedSlot() == 2 && rack.inventory().getStackInSlot(1).isEmpty(),
                    "Reload changed the next slot or filled the gap");
            }
        }
        helper.assertTrue(rack.nextOccupiedSlot() == 0, "Did not wrap back to the refill");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void largeRackTwoSlotsAndLegacySave(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.LARGE_ROCKET_RACK.get(), Direction.EAST);
        var registries = helper.getLevel().registryAccess();
        var first = new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get());
        first.set(RocketComponents.PROPELLANT.get(), 1);
        var second = first.copy();
        second.set(RocketComponents.PROPELLANT.get(), 2);

        // 1.2.0.69 saved a one-entry list, distinct from the original "Rocket" field.
        var saved = new CompoundTag();
        var rockets = new net.minecraft.nbt.ListTag();
        rockets.add(first.saveOptional(registries));
        saved.put("Rockets", rockets);
        rack.loadWithComponents(saved, registries);
        var slots = rack.inventory();
        helper.assertTrue(slots.getSlots() == 2 && ItemStack.matches(slots.getStackInSlot(0), first)
            && slots.getStackInSlot(1).isEmpty(), "Old large rack did not keep exactly one rocket");

        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, second.copyWithCount(2));
        helper.useBlock(ORIGIN.east(2), player);
        helper.useBlock(ORIGIN.east(2), player);
        helper.assertTrue(player.getMainHandItem().getCount() == 1 && ItemStack.matches(slots.getStackInSlot(1), second),
            "Second slot not filled or third rocket accepted");
        var root = Vec3.atLowerCornerOf(rack.getBlockPos());
        for (int i = 0; i < 2; i++) {
            helper.setBlock(ORIGIN.east(2).below(), Blocks.REDSTONE_BLOCK);
            var shots = projectiles(helper);
            helper.assertTrue(shots.size() == 1 && slots.getStackInSlot(i).isEmpty(), "Wrong firing order");
            var entity = shots.getFirst();
            var expected = root.add(1.5, 0.5, (4.25 + i * 7.5) / 16.0);
            helper.assertTrue(entity.position().distanceToSqr(expected) < 1e-10
                && ((RocketPayloadAccess) entity).cbcatfix$flightState().propellantCount == i + 1,
                "Large rocket started outside its own lane");
            entity.tick();
            helper.assertTrue(entity.isAlive() && entity.getX() > expected.x && entity.getZ() == expected.z,
                "Large rocket did not travel along the rail");
            entity.discard();
            helper.setBlock(ORIGIN.east(2).below(), Blocks.AIR);
            if (i == 0) {
                helper.assertTrue(slots.insertItem(0, first.copy(), false).isEmpty(), "Reload failed");
                var both = rack.saveWithoutMetadata(registries);
                rack.clearContent();
                rack.loadWithComponents(both, registries);
                helper.assertTrue(rack.nextOccupiedSlot() == 1 && ItemStack.matches(slots.getStackInSlot(0), first)
                    && ItemStack.matches(slots.getStackInSlot(1), second), "Lost second rocket or order after save");
            }
        }
        helper.assertTrue(rack.nextOccupiedSlot() == 0, "Did not wrap around to the refilled slot");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackUpgradeProtectsOccupiedSpace(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.setBlock(ORIGIN.east(2), Blocks.STONE);
        var rack = placeEnd(helper, ORIGIN, CbcatFixMunitions.LARGE_ROCKET_RACK.get(), Direction.EAST);
        var legacy = new CompoundTag();
        var rocket = new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get());
        legacy.put("Rocket", rocket.saveOptional(level.registryAccess()));
        rack.loadWithComponents(legacy, level.registryAccess());
        rack.onLoad();
        helper.runAfterDelay(3, () -> {
            var origin = rack.getBlockPos();
            helper.assertTrue(level.getBlockState(origin.east(2)).is(Blocks.STONE) && level.isEmptyBlock(origin.east()),
                "Upgrade overwrote a block or created a partial rack");
            helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
            helper.assertTrue(ItemStack.matches(rocket, rack.inventory().getStackInSlot(0)), "Upgrade consumed stored item");
            helper.setBlock(ORIGIN.below(), Blocks.AIR);
            helper.setBlock(ORIGIN.east(2), Blocks.AIR);
            helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
            helper.assertTrue(RocketRackBlock.rackAt(level, origin.east(2)) == rack, "Upgrade did not finish");
            var spawned = projectiles(helper);
            helper.assertTrue(spawned.size() == 1, "Stored rocket did not launch");
            spawned.getFirst().discard();
            helper.succeed();
        });
    }

    private static BlockPlaceContext lookAlong(GameTestHelper helper, Player player, Direction support, Direction forward) {
        // Aim primarily at the support. Only the component in its face should select the rail direction.
        Vec3 look = Vec3.atLowerCornerOf(support.getNormal()).scale(2).relative(forward, 1);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot((float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())));
        BlockPos origin = helper.absolutePos(ORIGIN);
        var hit = new BlockHitResult(Vec3.atCenterOf(origin).relative(support, 0.5), support.getOpposite(),
            origin.relative(support), false);
        return new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit);
    }

    @GameTest(template = "rocket_empty")
    public static void rackEveryFaceAndDirection(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos origin = helper.absolutePos(ORIGIN);
        for (var block : List.of(CbcatFixMunitions.SMALL_ROCKET_RACK.get(), CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(),
                CbcatFixMunitions.LARGE_ROCKET_RACK.get())) {
            for (Direction support : Direction.values()) {
                helper.setBlock(ORIGIN.relative(support), Blocks.STONE);
                for (Direction forward : Direction.values()) {
                    if (forward.getAxis() == support.getAxis()) continue;
                    String label = block.tier() + " " + support + "/" + forward;
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block.sectionItem()));
                    var standalone = lookAlong(helper, player, support, forward);
                    helper.assertTrue(player.getMainHandItem().useOn(standalone).consumesAction(), "Standalone placement " + label);
                    var piece = level.getBlockState(origin);
                    helper.assertTrue(piece.is(block) && piece.getValue(RocketRackBlock.PART) == 1
                        && piece.getValue(RocketRackBlock.FACING) == forward
                        && piece.getValue(RocketRackBlock.MOUNT).support(forward) == support
                        && RocketRackBlock.rackAt(level, origin) == null, "Wrong standalone orientation " + label);
                    level.removeBlock(origin, false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
                    var context = lookAlong(helper, player, support, forward);
                    player.setShiftKeyDown(true);
                    var reversed = block.getStateForPlacement(context);
                    helper.assertTrue(reversed != null && reversed.getValue(RocketRackBlock.FACING) == forward.getOpposite()
                        && reversed.getValue(RocketRackBlock.MOUNT).support(forward.getOpposite()) == support,
                        "Reversing changed the base " + label);
                    player.setShiftKeyDown(false);
                    helper.assertTrue(player.getMainHandItem().useOn(context).consumesAction(), "Placement failed " + label);
                    var rack = RocketRackBlock.rackAt(level, origin);
                    helper.assertTrue(rack != null && rack.facing() == forward, "Wrong direction " + label);
                    extend(helper, rack, block.length() - 1);
                    for (int i = 0; i < block.length(); i++) {
                        var pos = origin.relative(forward, i);
                        var state = level.getBlockState(pos);
                        helper.assertTrue(RocketRackBlock.rackAt(level, pos) == rack
                            && state.getValue(RocketRackBlock.MOUNT).support(forward) == support, "Detached section " + label);
                        var shape = state.getShape(level, pos);
                        var axis = support.getAxis();
                        boolean positive = support.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                        helper.assertTrue(positive ? shape.max(axis) == 1 && shape.min(axis) > 0
                            : shape.min(axis) == 0 && shape.max(axis) < 1, "Base not flush " + label);
                    }
                    for (int i = 1; i < block.capacity(); i++) {
                        var offset = rack.modelCenter(i).subtract(rack.modelCenter(i - 1));
                        helper.assertTrue(offset.lengthSqr() > 0 && offset.get(support.getAxis()) == 0
                            && offset.get(forward.getAxis()) == 0, "Slots do not follow the mounting face " + label);
                    }
                    var rocket = switch (rack.tier()) {
                        case SMALL -> small();
                        case MEDIUM -> medium();
                        case BIG -> new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get());
                    };
                    int front = block.length() - 1;
                    for (int slot = block.capacity() - 1; slot >= 0; slot--) {
                        var hit = checkRackHit(helper, rack, slot, front, false);
                        player.setItemInHand(InteractionHand.MAIN_HAND, rocket.copy());
                        var preview = RocketPlacementCandidate.resolve(level, player, hit, player.getMainHandItem());
                        var expected = slot == block.capacity() - 1 ? RocketFinState.RACK : RocketFinState.RACK_RIGHT;
                        helper.assertTrue(preview != null && preview.fins() == expected && preview.center().equals(rack.modelCenter(slot)),
                            "Misaligned preview " + label + "/" + slot);
                        helper.useBlock(ORIGIN.relative(forward, front), player, hit);
                        helper.assertTrue(!rack.inventory().getStackInSlot(slot).isEmpty() && rack.fins(slot) == expected,
                            "Misaligned load " + label);
                        for (int section = 0; section < block.length(); section++) {
                            checkRackHit(helper, rack, slot, section, true);
                            if (slot > 0) checkRackHit(helper, rack, slot - 1, section, false);
                        }
                        var zones = rack.attachmentZones(slot);
                        var tip = zones.center().relative(forward, block.length() * 0.5);
                        helper.assertTrue(zones.at(tip.relative(forward, -2.99 / 16)) == Part.FUZE
                            && zones.at(tip.relative(forward, -3.0 / 16)) == Part.MODULE
                            && zones.at(tip.relative(forward, -8.99 / 16)) == Part.MODULE
                            && zones.at(tip.relative(forward, -9.0 / 16)) == Part.BODY
                            && zones.module().getCenter().equals(tip.relative(forward, -6.0 / 16))
                            && !zones.fuze().intersects(zones.module())
                            && zones.module().getCenter().distanceTo(zones.fuze().getCenter()) == 5.0 / 16,
                            "Attachment zones disagree at joint " + label);
                        Vec3 normal = Vec3.atLowerCornerOf(support.getNormal());
                        Vec3 axis = Vec3.atLowerCornerOf(forward.getNormal());
                        Vec3 center = rack.modelCenter(slot).subtract(0.5, 0.5, 0.5);
                        helper.assertTrue(rack.launchFins(center.dot(normal.cross(axis)), center.dot(axis)) == expected,
                            "Fins changed at launch " + label + "/" + slot);
                    }
                    int last = block.capacity() - 1;
                    helper.useBlock(ORIGIN, player, slotHit(rack, last, 0));
                    helper.assertTrue(rack.inventory().getStackInSlot(last).isEmpty() && rack.nextOccupiedSlot() == 0,
                        "Removed by firing order " + label);
                    checkRackHit(helper, rack, last, 0, false);
                    rack.clearContent();
                    var state = rack.getBlockState();
                    for (var rotation : Rotation.values()) {
                        var turned = state.rotate(rotation);
                        helper.assertTrue(turned.getValue(RocketRackBlock.MOUNT).support(turned.getValue(RocketRackBlock.FACING))
                            == rotation.rotate(support), "Rotation lost the attachment " + label);
                    }
                    for (var mirror : Mirror.values()) {
                        var mirrored = state.mirror(mirror);
                        helper.assertTrue(mirrored.getValue(RocketRackBlock.MOUNT).support(mirrored.getValue(RocketRackBlock.FACING))
                            == mirror.mirror(support), "Mirror lost the attachment " + label);
                    }
                    level.removeBlock(origin, false);
                }
                helper.setBlock(ORIGIN.relative(support), Blocks.AIR);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackDropsOnceWhenAnchorBreaks(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var level = helper.getLevel();
        var block = CbcatFixMunitions.MEDIUM_ROCKET_RACK.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
        helper.setBlock(ORIGIN.above(), Blocks.STONE);
        var context = lookAlong(helper, player, Direction.UP, Direction.EAST);
        helper.assertTrue(player.getMainHandItem().useOn(context).consumesAction(), "Ceiling mount failed");
        BlockPos root = helper.absolutePos(ORIGIN);
        extend(helper, RocketRackBlock.rackAt(level, root), 1);
        var rack = RocketRackBlock.rackAt(level, root.east());
        rack.inventory().insertItem(1, medium(), false);
        helper.setBlock(ORIGIN.above(), Blocks.AIR);
        helper.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(root.east()), "Rack floating without an anchor");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(2));
        helper.assertTrue(drops.size() == 3 && drops.stream().anyMatch(e -> e.getItem().is(block.sectionItem()))
            && drops.stream().anyMatch(e -> e.getItem().is(block.asItem()))
            && drops.stream().anyMatch(e -> ItemStack.matches(e.getItem(), medium())), "Incorrect drops after losing the anchor");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackNearestAvailableSlot(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.SMALL_ROCKET_RACK.get(), Direction.EAST);
        extend(helper, rack, 2);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var hit = slotHit(rack, 4, 2);
        for (int index : new int[]{4, 3, 2}) {
            var stack = small();
            stack.set(RocketComponents.PROPELLANT.get(), index + 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
            var preview = RocketPlacementCandidate.resolve(helper.getLevel(), player, hit, player.getMainHandItem());
            helper.assertTrue(preview != null && preview.center().equals(rack.modelCenter(index)), "Nearest free preview");
            helper.useBlock(ORIGIN.east(2), player, hit);
            helper.assertTrue(ItemStack.matches(stack, rack.inventory().getStackInSlot(index)), "Nearest free load");
        }
        for (int index : new int[]{4, 3}) {
            var expected = rack.inventory().getStackInSlot(index).copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.useBlock(ORIGIN.east(2), player, hit);
            helper.assertTrue(rack.inventory().getStackInSlot(index).isEmpty()
                && player.getInventory().contains(expected) && rack.nextOccupiedSlot() == 2, "Nearest occupied removal");
        }
        helper.succeed();
    }

    private static ItemStack programmedModule() {
        var module = new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get());
        module.set(RocketComponents.RADIO_CHANNEL.get(), 57);
        module.set(RocketComponents.PROGRAM.get(), "pitch = 0");
        return module;
    }

    @GameTest(template = "rocket_empty")
    public static void rackModuleByZone(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.LARGE_ROCKET_RACK.get(), Direction.UP);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        rack.inventory().insertItem(1, new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get()), false);
        var front = ORIGIN.above(2);
        var face = checkRackHit(helper, rack, 1, 2, true);
        var yellow = new BlockHitResult(face.getLocation().relative(Direction.UP, 6.0 / 16),
            face.getDirection(), face.getBlockPos(), false);
        var green = new BlockHitResult(face.getLocation().relative(Direction.UP, 5.0 / 16),
            face.getDirection(), face.getBlockPos(), false);
        var module = programmedModule();
        player.setItemInHand(InteractionHand.MAIN_HAND, module.copyWithCount(2));
        helper.useBlock(front, player, yellow);
        helper.useBlock(front, player, checkRackHit(helper, rack, 0, 2, false));
        helper.useBlock(ORIGIN.above(), player, checkRackHit(helper, rack, 1, 1, true));
        helper.assertTrue(player.getMainHandItem().getCount() == 2 && RocketControlModule.installed(
            rack.inventory().getStackInSlot(1)).isEmpty(), "Module fitted to nose, bare rail or center");
        helper.useBlock(front, player, green);
        helper.useBlock(front, player, green);
        helper.assertTrue(ItemStack.matches(player.getMainHandItem(), module) && ItemStack.matches(
            RocketControlModule.installed(rack.inventory().getStackInSlot(1)), module), "Duplicate or misconfigured module");
        var fuze = CBCItems.IMPACT_FUZE.asStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, fuze.copy());
        helper.useBlock(front, player, yellow);
        var registries = helper.getLevel().registryAccess();
        var copy = new RocketRackBlockEntity(rack.getBlockPos(), rack.getBlockState());
        copy.loadWithComponents(rack.getUpdateTag(registries), registries);
        helper.assertTrue(ItemStack.matches(fuze, copy.fuze(1)) && ItemStack.matches(module,
            RocketControlModule.installed(copy.inventory().getStackInSlot(1))), "Rack sync lost fitted attachments");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(front, player, green);
        helper.assertTrue(player.getInventory().contains(module) && ItemStack.matches(fuze, rack.fuze(1))
            && RocketControlModule.installed(rack.inventory().getStackInSlot(1)).isEmpty(), "Removing module lost rocket or fuze");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackFuzeBySlot(GameTestHelper helper) {
        var rack = placeEnd(helper, ORIGIN, CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(), Direction.EAST);
        extend(helper, rack, 2);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var timer = CBCItems.TIMED_FUZE.asStack().copyWithCount(2);
        timer.set(CBCDataComponents.FUZE_TIMER, 37);
        player.setItemInHand(InteractionHand.MAIN_HAND, timer);
        helper.useBlock(ORIGIN, player, checkRackHit(helper, rack, 2, 0, false));
        helper.assertTrue(timer.getCount() == 2, "Empty rack consumed a fuze");

        var rocket = medium();
        rocket.set(RocketComponents.PROPELLANT.get(), 4);
        rocket.set(RocketComponents.SOCKET.get(), ItemContainerContents.fromItems(
            List.of(new ItemStack(CbcatFixMunitions.ROCKET_CONTROL_MODULE.get()))));
        rack.inventory().insertItem(0, medium(), false);
        rack.inventory().insertItem(2, rocket.copy(), false);
        checkRackHit(helper, rack, 2, 2, false);
        var body = checkRackHit(helper, rack, 2, 1, true);
        var nose = new BlockHitResult(body.getLocation().relative(Direction.EAST, 0.45), Direction.UP, body.getBlockPos(), false);
        helper.useBlock(ORIGIN.east(), player, body);
        helper.assertTrue(timer.getCount() == 2 && rack.fuze(2).isEmpty(), "Fuze accepted in green zone");
        helper.useBlock(ORIGIN.east(), player, nose);
        helper.useBlock(ORIGIN.east(), player, nose);
        helper.assertTrue(timer.getCount() == 1 && rack.fuze(0).isEmpty() && ItemStack.matches(timer, rack.fuze(2)),
            "Repeated click consumed a second fuze, changed timer or equipped another slot");
        var registries = helper.getLevel().registryAccess();
        var copy = new RocketRackBlockEntity(rack.getBlockPos(), rack.getBlockState());
        copy.loadWithComponents(rack.getUpdateTag(registries), registries);
        helper.assertTrue(ItemStack.matches(copy.fuze(2), timer), "Configured fuze lost on sync");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(ORIGIN.east(), player, nose);
        helper.assertTrue(player.getInventory().contains(timer), "Nose click did not return the configured fuze");
        helper.assertTrue(rack.fuze(2).isEmpty(), "Fuze remained in the selected slot");
        helper.assertTrue(ItemStack.matches(rocket, rack.inventory().getStackInSlot(2)), "Unfuzing changed rocket components");

        var creative = helper.makeMockPlayer(GameType.CREATIVE);
        // GameTest's mock implements isCreative(), but does not apply instabuild for ItemStack.consume().
        GameType.CREATIVE.updatePlayerAbilities(creative.getAbilities());
        creative.setItemInHand(InteractionHand.MAIN_HAND, timer.copy());
        helper.useBlock(ORIGIN.east(), creative, nose);
        helper.assertTrue(ItemStack.matches(timer, creative.getMainHandItem()) && ItemStack.matches(timer, rack.fuze(2)),
            "Creative mode consumed the held fuze");
        var equipped = rack.inventory().getStackInSlot(2).copy();
        var collector = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.useBlock(ORIGIN, collector, checkRackHit(helper, rack, 2, 0, true));
        helper.assertTrue(rack.inventory().getStackInSlot(2).isEmpty() && collector.getInventory().contains(equipped),
            "Removing rocket by its body lost the fuze");
        checkRackHit(helper, rack, 2, 1, false);

        // The same timer must reach the native CBCAT projectile after unloading and reloading.
        rack.inventory().extractItem(0, 1, false);
        rack.inventory().insertItem(2, equipped, false);
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        var launched = projectiles(helper);
        helper.assertTrue(launched.size() == 1 && launched.getFirst() instanceof AbstractMediumFuzedRocket<?> projectile
            && ItemStack.matches(timer, projectile.getFuze()), "Launched projectile lost its configured timer");
        launched.getFirst().discard();
        checkRackHit(helper, rack, 2, 1, false);
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void groundFuzeFromSide(GameTestHelper helper) {
        helper.setBlock(ORIGIN, CbcatFixMunitions.ROCKET_BLOCK.get().defaultBlockState()
            .setValue(RocketBlock.FACING, Direction.NORTH));
        var pos = helper.absolutePos(ORIGIN);
        var pile = (RocketBlockEntity) helper.getLevel().getBlockEntity(pos);
        helper.assertTrue(pile.addRocket(small()) && pile.addRocket(small()), "Cannot set up rocket pile");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var center = Vec3.atLowerCornerOf(pos).add(RocketGeometry.bodyCenter(RocketBalance.Tier.SMALL, Direction.NORTH, 1, false));
        var side = center.relative(Direction.UP, 1.0 / 16);
        var fuze = CBCItems.IMPACT_FUZE.asStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, fuze.copy());
        var green = new BlockHitResult(side.relative(Direction.NORTH, 2.0 / 16), Direction.UP, pos, false);
        var yellow = new BlockHitResult(side.relative(Direction.NORTH, 6.0 / 16), Direction.UP, pos, false);
        helper.useBlock(ORIGIN, player, green);
        helper.assertTrue(ItemStack.matches(fuze, player.getMainHandItem()), "Pile accepted a fuze behind the nose");
        helper.useBlock(ORIGIN, player, yellow);
        helper.assertTrue(player.getMainHandItem().isEmpty()
            && FuzedProjectileBlock.getFuzeFromItemStack(pile.getRockets().getFirst()).isEmpty()
            && ItemStack.matches(fuze, FuzedProjectileBlock.getFuzeFromItemStack(pile.getRockets().get(1))),
            "Side click did not equip the selected ground rocket");
        var module = programmedModule();
        player.setItemInHand(InteractionHand.MAIN_HAND, module.copy());
        helper.useBlock(ORIGIN, player, yellow);
        helper.assertTrue(ItemStack.matches(module, player.getMainHandItem()), "Pile accepted module on the nose");
        helper.useBlock(ORIGIN, player, green);
        helper.assertTrue(player.getMainHandItem().isEmpty()
            && RocketControlModule.installed(pile.getRockets().getFirst()).isEmpty()
            && ItemStack.matches(module, RocketControlModule.installed(pile.getRockets().get(1))), "Pile module slot");
        helper.useBlock(ORIGIN, player, green);
        helper.assertTrue(pile.getRockets().size() == 2 && player.getInventory().contains(module)
            && ItemStack.matches(fuze, FuzedProjectileBlock.getFuzeFromItemStack(pile.getRockets().get(1))),
            "Green zone did not return just the module");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(ORIGIN, player, yellow);
        helper.assertTrue(pile.getRockets().size() == 2 && player.getInventory().contains(fuze)
            && FuzedProjectileBlock.getFuzeFromItemStack(pile.getRockets().get(1)).isEmpty(), "Cannot unfuze from nose side");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void longGroundRocketZones(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var origin = helper.absolutePos(ORIGIN);
        var facing = player.getDirection();
        helper.setBlock(ORIGIN.below(), Blocks.STONE);
        var floor = new BlockHitResult(Vec3.atBottomCenterOf(origin), Direction.UP, origin.below(), false);
        player.setItemInHand(hand, new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get()));
        helper.assertTrue(RocketGroundPlacement.place(new UseOnContext(player, hand, floor)).consumesAction(),
            "Large ground rocket setup");
        var pile = (RocketBlockEntity) helper.getLevel().getBlockEntity(origin);
        var front = ORIGIN.relative(facing, 2);
        var tip = Vec3.atLowerCornerOf(origin).add(RocketGeometry.nosePoint(RocketBalance.Tier.BIG, facing, 0, false))
            .relative(Direction.UP, 3.0 / 16);
        var module = programmedModule();
        var green = new BlockHitResult(tip.relative(facing, -6.0 / 16), Direction.UP, helper.absolutePos(front), false);
        var yellow = new BlockHitResult(tip.relative(facing, -2.5 / 16), Direction.UP, helper.absolutePos(front), false);
        player.setItemInHand(hand, module.copy());
        helper.useBlock(front, player, green);
        helper.assertTrue(ItemStack.matches(module, RocketControlModule.installed(pile.getPrimaryRocket())),
            "Module did not reach ground rocket root through the front extension");
        player.setItemInHand(hand, CBCItems.IMPACT_FUZE.asStack());
        helper.useBlock(front, player, yellow);
        helper.assertTrue(!pile.getFuze().isEmpty(), "Fuze rejected in last half pixel of yellow zone");
        player.setItemInHand(hand, com.simibubi.create.AllItems.WRENCH.asStack());
        helper.useBlock(front, player, green);
        helper.assertTrue(player.getInventory().contains(module) && !pile.getFuze().isEmpty()
            && RocketControlModule.installed(pile.getPrimaryRocket()).isEmpty(), "Wrench removed more than the module");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void podFuzeFromSide(GameTestHelper helper) {
        helper.setBlock(ORIGIN, CbcatFixMunitions.MEDIUM_ROCKET_POD_BREECH.get().defaultBlockState());
        var breech = helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN));
        var storage = (MountedRocketStorage) breech;
        storage.cbcatfix$setRocketInSlot(0, medium());
        storage.cbcatfix$setRocketInSlot(1, medium());
        var mount = RocketMounts.transform(breech, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var fuze = CBCItems.IMPACT_FUZE.asStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, fuze.copy());
        var green = new MountedRocketInteraction.Selection(1, mount, mount.nose().relative(mount.facing(), -6.0 / 16));
        var yellow = new MountedRocketInteraction.Selection(1, mount, mount.nose().relative(mount.facing(), -2.0 / 16));
        MountedRocketInteraction.interact(breech, green, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(ItemStack.matches(fuze, player.getMainHandItem()), "Pod accepted a fuze on the band");
        helper.assertTrue(MountedRocketInteraction.interact(breech, yellow, player, InteractionHand.MAIN_HAND)
            && player.getMainHandItem().isEmpty()
            && FuzedProjectileBlock.getFuzeFromItemStack(storage.cbcatfix$rocketInSlot(0)).isEmpty()
            && ItemStack.matches(fuze, FuzedProjectileBlock.getFuzeFromItemStack(storage.cbcatfix$rocketInSlot(1))),
            "Pod interaction did not equip the selected tube");
        var module = programmedModule();
        player.setItemInHand(InteractionHand.MAIN_HAND, module.copy());
        MountedRocketInteraction.interact(breech, yellow, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(ItemStack.matches(module, player.getMainHandItem()), "Pod accepted module on the nose");
        MountedRocketInteraction.interact(breech, green, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().isEmpty() && RocketControlModule.installed(storage.cbcatfix$rocketInSlot(0)).isEmpty()
            && ItemStack.matches(module, RocketControlModule.installed(storage.cbcatfix$rocketInSlot(1))), "Pod module slot");
        MountedRocketInteraction.interact(breech, green, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getInventory().contains(module)
            && ItemStack.matches(fuze, FuzedProjectileBlock.getFuzeFromItemStack(storage.cbcatfix$rocketInSlot(1))),
            "Pod lost fuze on module removal");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rocketFuzeCrafting(GameTestHelper helper) {
        var level = helper.getLevel();
        var fuze = CBCItems.TIMED_FUZE.asStack();
        fuze.set(CBCDataComponents.FUZE_TIMER, 57);
        for (var rocket : List.of(small(), medium(), new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get()))) {
            var input = CraftingInput.of(2, 1, List.of(rocket, fuze));
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(recipe.isPresent(), "No fuze recipe for " + rocket);
            var result = recipe.orElseThrow().value().assemble(input, level.registryAccess());
            helper.assertTrue(result.is(rocket.getItem()) && ItemStack.matches(fuze, FuzedProjectileBlock.getFuzeFromItemStack(result)),
                "Fuze recipe lost the timer for " + rocket);
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackFinsFollowLoadedNeighbors(GameTestHelper helper) {
        var rack = place(helper, CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(), Direction.NORTH);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var stacks = rack.inventory();
        stacks.insertItem(0, medium(), false);
        stacks.insertItem(2, medium(), false);
        helper.assertTrue(rack.fins(0) == RocketFinState.RACK && rack.fins(2) == RocketFinState.RACK,
            "Empty middle slot folded an outer rocket");
        player.setItemInHand(InteractionHand.MAIN_HAND, medium());
        var hit = slotHit(rack, 1, 1);
        var ghost = RocketPlacementCandidate.resolve(helper.getLevel(), player, hit, player.getMainHandItem());
        helper.assertTrue(ghost != null && ghost.fins() == RocketFinState.RACK_BOTH, "Middle preview did not fold both sides");
        helper.useBlock(ORIGIN.north(), player, hit);
        helper.assertTrue(rack.fins(0) == RocketFinState.RACK_RIGHT && rack.fins(1) == RocketFinState.RACK_BOTH
            && rack.fins(2) == RocketFinState.RACK_LEFT, "Fins folded on the wrong side");
        helper.useBlock(ORIGIN.north(), player, hit);
        helper.assertTrue(rack.fins(0) == RocketFinState.RACK && rack.fins(2) == RocketFinState.RACK,
            "Unloading did not reopen adjacent fins");
        stacks.insertItem(1, medium(), false);
        helper.setBlock(ORIGIN.south(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(stacks.getStackInSlot(0).isEmpty() && rack.fins(1) == RocketFinState.RACK_RIGHT
            && rack.fins(2) == RocketFinState.RACK_LEFT, "Launching did not reopen only the empty side");
        helper.assertTrue(rack.launchFins(-5 / 16.0, 0.5) == RocketFinState.RACK_RIGHT
            && rack.launchFins(-5 / 16.0, 2.5) == RocketFinState.RACK, "Wrong fin state along launch path");
        projectiles(helper).forEach(entity -> entity.discard());
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackFinsBetweenParallelRacks(GameTestHelper helper) {
        var block = CbcatFixMunitions.SMALL_ROCKET_RACK.get();
        var first = placeEnd(helper, ORIGIN, block, Direction.NORTH);
        var second = placeEnd(helper, ORIGIN.east(), block, Direction.NORTH);
        first.inventory().insertItem(4, small(), false);
        second.inventory().insertItem(0, small(), false);
        helper.assertTrue(first.fins(4) == RocketFinState.RACK_RIGHT && second.fins(0) == RocketFinState.RACK_LEFT,
            "Touching edge slots were ignored");
        first.inventory().extractItem(4, 1, false);
        helper.assertTrue(second.fins(0) == RocketFinState.RACK, "Empty edge kept a fin folded");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackBuildInEitherOrder(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(ORIGIN);
        var block = CbcatFixMunitions.MEDIUM_ROCKET_RACK.get();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(origin.south(2)));
        helper.setBlock(ORIGIN.below(), Blocks.STONE);
        helper.setBlock(ORIGIN.east().below(), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block.sectionItem()));
        lookAlong(helper, player, Direction.DOWN, Direction.EAST);
        helper.assertTrue(addSection(player, origin.east().below()), "Cannot mount an isolated section");
        var section = level.getBlockState(origin.east());
        helper.assertTrue(section.is(block) && section.getValue(RocketRackBlock.PART) == 1
            && RocketRackBlock.rackAt(level, origin.east()) == null, "Isolated section became an end");
        var cache = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, origin.east(), Direction.UP);
        helper.assertTrue(cache.getCapability() == null, "Isolated extension exposed an inventory");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
        helper.assertTrue(addSection(player, origin.below()), "End placement failed");
        var rack = RocketRackBlock.rackAt(level, origin.east());
        helper.assertTrue(rack != null && rack.isComplete() && cache.getCapability() == rack.inventory(),
            "Placing end last did not connect");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block.sectionItem(), 3));
        for (int i = 0; i < 2; i++) {
            var pos = origin.east(i);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            var preview = block.sectionItem().extension(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            var target = origin.east(i + 2);
            helper.assertTrue(preview != null && preview.context().getClickedPos().equals(target)
                && preview.state().equals(section), "Extension preview missed the tip");
            helper.assertTrue(addSection(player, pos) && level.getBlockState(target).equals(section),
                "Appended section did not match preview");
        }
        helper.setBlock(ORIGIN.east(4), Blocks.STONE);
        helper.assertTrue(!addSection(player, origin) && player.getMainHandItem().getCount() == 1, "Obstruction was bypassed");
        var tipCache = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, origin.east(3), Direction.UP);
        helper.assertTrue(tipCache.getCapability() == rack.inventory(), "Extended tip has no inventory");
        level.removeBlock(origin, false);
        helper.assertTrue(cache.getCapability() == null && tipCache.getCapability() == null, "Detached sections kept old inventory");
        helper.assertTrue(level.getBlockState(origin.east()).equals(section) && RocketRackBlock.rackAt(level, origin.east()) == null,
            "Removing end destroyed separately supported section");
        var neighbor = placeEnd(helper, ORIGIN.east().north(), block, Direction.EAST);
        extend(helper, neighbor, 1);
        neighbor.inventory().insertItem(0, medium(), false);
        helper.setBlock(ORIGIN.east().south(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(neighbor.nextOccupiedSlot() == 0 && projectiles(helper).isEmpty(), "Isolated section relayed power");
        helper.setBlock(ORIGIN.east().below(), Blocks.AIR);
        helper.assertTrue(level.isEmptyBlock(origin.east()) && level.isEmptyBlock(origin.east(3)), "Floating run after support loss");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackManualSections(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var block = CbcatFixMunitions.LARGE_ROCKET_RACK.get();
        var rack = placeEnd(helper, ORIGIN, block, Direction.EAST);
        var base = rack.getBlockPos();
        var rocket = new ItemStack(CbcatFixMunitions.BIG_HE_ROCKET_ITEM.get());
        helper.assertTrue(level.isEmptyBlock(base.east()) && !rack.isComplete(), "End created free extensions");
        helper.assertTrue(!rack.inventory().insertItem(0, rocket, false).isEmpty(), "Short rack accepted a rocket");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CbcatFixMunitions.MEDIUM_ROCKET_RACK_SECTION.get()));
        helper.assertTrue(!addSection(player, base) && !player.getMainHandItem().isEmpty(), "Wrong size extension accepted");
        helper.setBlock(ORIGIN.east(), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block.sectionItem()));
        helper.assertTrue(!addSection(player, base) && !player.getMainHandItem().isEmpty(), "Blocked section consumed an item");
        helper.setBlock(ORIGIN.east(), Blocks.AIR);
        extend(helper, rack, 6);
        helper.assertTrue(RocketRackBlock.rackAt(level, base.east(6)) == rack && rack.isComplete(), "Extra sections lost the end");
        helper.assertTrue(rack.inventory().insertItem(0, rocket, false).isEmpty(), "Completed rack rejected rocket");
        level.destroyBlock(base.east(4), true);
        helper.assertTrue(level.isEmptyBlock(base.east(5)) && level.isEmptyBlock(base.east(6)), "Detached tail left behind");
        helper.assertTrue(RocketRackBlock.rackAt(level, base.east(3)) == rack && rack.nextOccupiedSlot() == 0,
            "Shortening an extra section unloaded a usable rack");
        helper.setBlock(ORIGIN.east(3).below(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(rack.nextOccupiedSlot() == -1, "Pulse at extension did not reach end");
        level.getEntitiesOfClass(AbstractCannonProjectile.class, new AABB(base).inflate(9)).forEach(e -> e.discard());
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void parallelRacksTakeTurns(GameTestHelper helper) {
        var block = CbcatFixMunitions.SMALL_ROCKET_RACK.get();
        var ends = new java.util.ArrayList<RocketRackBlockEntity>();
        for (int i = 0; i < 3; i++) {
            var rack = placeEnd(helper, ORIGIN.south(i), block, Direction.EAST);
            ends.add(rack);
            for (int j = 0; j < 3; j++) rack.inventory().insertItem(j, small(), false);
        }
        for (int i = 0; i < 6; i++) {
            BlockPos input = ORIGIN.south(2 - i % 3).below();
            BlockPos other = ORIGIN.south((i + 1) % 3).above();
            helper.setBlock(input, Blocks.REDSTONE_BLOCK);
            helper.setBlock(other, Blocks.REDSTONE_BLOCK);
            helper.setBlock(input, Blocks.AIR);
            var shots = projectiles(helper);
            helper.assertTrue(shots.size() == 1, "Overlapping inputs gave " + shots.size() + " shots");
            helper.assertTrue(ends.get(i % 3).inventory().getStackInSlot(i / 3).isEmpty(), "Wrong rack on pulse " + i);
            helper.assertTrue(ends.stream().allMatch(r -> r.getBlockState().getValue(RocketRackBlock.POWERED)), "Latch split");
            shots.getFirst().discard();
            helper.setBlock(other, Blocks.AIR);
            if (i == 0) {
                var leader = ends.getFirst();
                var registries = helper.getLevel().registryAccess();
                var saved = leader.saveWithoutMetadata(registries);
                var reset = saved.copy();
                reset.remove("NextRack");
                leader.loadWithComponents(reset, registries);
                leader.loadWithComponents(saved, registries);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void parallelContactThroughExtensions(GameTestHelper helper) {
        var block = CbcatFixMunitions.MEDIUM_ROCKET_RACK.get();
        var first = placeEnd(helper, ORIGIN, block, Direction.EAST);
        var second = placeEnd(helper, ORIGIN.south().east(2), block, Direction.EAST);
        extend(helper, first, 4);
        extend(helper, second, 2);
        for (var rack : List.of(first, second)) {
            rack.inventory().insertItem(0, medium(), false);
            rack.inventory().insertItem(1, medium(), false);
        }
        var input = ORIGIN.south().east(4).below();
        helper.setBlock(input, Blocks.REDSTONE_BLOCK);
        helper.assertTrue(first.inventory().getStackInSlot(0).isEmpty() && second.nextOccupiedSlot() == 0,
            "Distant contact did not reach the first rack");
        helper.setBlock(input, Blocks.AIR);
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(second.inventory().getStackInSlot(0).isEmpty() && first.nextOccupiedSlot() == 1,
            "Changing the input reset the group order");
        helper.setBlock(ORIGIN.below(), Blocks.AIR);
        helper.setBlock(ORIGIN.east(2), Blocks.AIR);
        helper.setBlock(input, Blocks.REDSTONE_BLOCK);
        helper.assertTrue(second.nextOccupiedSlot() < 0 && first.nextOccupiedSlot() == 1
            && !first.getBlockState().getValue(RocketRackBlock.POWERED), "Shortened racks still connected");
        var shots = helper.getLevel().getEntitiesOfClass(AbstractCannonProjectile.class, new AABB(first.getBlockPos()).inflate(9));
        helper.assertTrue(shots.size() == 3, "Expected exactly three shots");
        shots.forEach(e -> e.discard());
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void rackLegacySectionsAndNewExtension(GameTestHelper helper) {
        var block = CbcatFixMunitions.LARGE_ROCKET_RACK.get();
        var rack = placeEnd(helper, ORIGIN, block, Direction.EAST);
        var level = helper.getLevel();
        BlockPos origin = rack.getBlockPos();
        for (int i = 1; i <= 2; i++) {
            helper.setBlock(ORIGIN.east(i), rack.getBlockState().setValue(RocketRackBlock.PART, i));
        }
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block.sectionItem()));
        helper.assertTrue(addSection(player, origin.east(2)) && RocketRackBlock.rackAt(level, origin.east(3)) == rack,
            "Old PART=2 was not compatible with new extensions");
        helper.assertTrue(new ItemStack(block).is(CbcatFixMunitions.LARGE_ROCKET_RACK.get().asItem())
            && !new ItemStack(block).is(block.sectionItem()), "Default item was overwritten");
        helper.succeed();
    }

    @GameTest(template = "rocket_empty")
    public static void parallelGroupBoundaries(GameTestHelper helper) {
        var smallBlock = CbcatFixMunitions.SMALL_ROCKET_RACK.get();
        var blocked = placeEnd(helper, ORIGIN, smallBlock, Direction.EAST);
        placeEnd(helper, ORIGIN.south(), smallBlock, Direction.EAST);
        var ready = placeEnd(helper, ORIGIN.south(2), smallBlock, Direction.EAST);
        var opposite = placeEnd(helper, ORIGIN.north(), smallBlock, Direction.WEST);
        var other = placeEnd(helper, ORIGIN.above(), CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(), Direction.EAST);
        extend(helper, other, 1);
        for (var rack : List.of(blocked, ready, opposite)) rack.inventory().insertItem(0, small(), false);
        other.inventory().insertItem(0, medium(), false);
        helper.setBlock(ORIGIN.east(), Blocks.STONE);
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        var shots = projectiles(helper);
        helper.assertTrue(shots.size() == 1 && ready.nextOccupiedSlot() < 0 && blocked.nextOccupiedSlot() == 0,
            "Blocked and empty racks must yield their turn");
        helper.assertTrue(!opposite.getBlockState().getValue(RocketRackBlock.POWERED)
            && !other.getBlockState().getValue(RocketRackBlock.POWERED), "Incompatible neighbour joined the group");
        shots.getFirst().discard();
        helper.setBlock(ORIGIN.below(), Blocks.AIR);
        helper.setBlock(ORIGIN.south(), Blocks.AIR);
        ready.inventory().insertItem(0, small(), false);
        helper.setBlock(ORIGIN.below(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(ready.nextOccupiedSlot() == 0 && projectiles(helper).isEmpty(), "Signal crossed a gap");
        helper.succeed();
    }
}
