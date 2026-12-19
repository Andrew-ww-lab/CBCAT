package com.cbcatfix.rocket;

import com.cbcatfix.CbcatFix;
import com.cbcatfix.munitions.CbcatFixMunitions;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.entity.BlockEntity;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Create owns arm selection, animation, simulation, capability caching and transfer. */
public final class RocketArmPoint extends DepositOnlyArmInteractionPoint {
    private RocketArmPoint(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state) {
        super(type, level, pos, state);
    }

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        var types = net.neoforged.neoforge.registries.DeferredRegister.create(
            CreateRegistries.ARM_INTERACTION_POINT_TYPE, CbcatFix.MOD_ID);
        types.register("rocket_launcher", () -> new ArmInteractionPointType() {
                @Override public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
                    if (state.getBlock() instanceof RocketRackBlock) return RocketRackBlock.rackAt(level, pos) != null;
                    return level.getBlockEntity(pos) instanceof MountedRocketStorage
                        || (state.isAir() && mountedAt(level, pos) != null);
                }
                @Override public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
                    return new RocketArmPoint(this, level, pos, state);
                }
            });
        types.register("rocket_pile", RocketPileArmPoint.Type::new);
        types.register(bus);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> {
            var rack = RocketRackBlock.rackAt(level, pos);
            return rack == null ? null : rack.inventory();
        }, CbcatFixMunitions.SMALL_ROCKET_RACK.get(), CbcatFixMunitions.MEDIUM_ROCKET_RACK.get(),
            CbcatFixMunitions.LARGE_ROCKET_RACK.get());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            com.dsvv.cbcat.registry.BlockEntityRegister.ROCKET_POD_BREECH_BLOCK_ENTITY.get(),
            (breech, side) -> breech.createItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            com.dsvv.cbcat.registry.BlockEntityRegister.MEDIUM_ROCKET_POD_BREECH_BLOCK_ENTITY.get(),
            (breech, side) -> breech.createItemHandler());
    }

    private record MountedSlotBank(BlockEntity breech, AbstractMountedCannonContraption owner) {}

    private static MountedSlotBank mountedAt(Level level, BlockPos pos) {
        for (var entity : level.getEntitiesOfClass(PitchOrientedContraptionEntity.class, new AABB(pos))) {
            if (!(entity.getContraption() instanceof AbstractMountedCannonContraption owner) || owner.disassembled) continue;
            var local = BlockPos.containing(entity.toLocalVector(Vec3.atCenterOf(pos), 1));
            var breech = owner.presentBlockEntities.get(local);
            if (breech instanceof MountedRocketStorage) return new MountedSlotBank(breech, owner);
        }
        return null;
    }

    @Override protected Direction getInteractionDirection() {
        return cachedState.hasProperty(BlockStateProperties.FACING)
            ? cachedState.getValue(BlockStateProperties.FACING).getOpposite() : Direction.UP;
    }
    @Override protected Vec3 getInteractionPositionVector() {
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(getInteractionDirection().getNormal()).scale(0.5));
    }
    @Override public ItemStack insert(ArmBlockEntity arm, ItemStack stack, boolean simulate) {
        var rack = RocketRackBlock.rackAt(level, pos);
        if (rack != null && !rack.isRemoved()) return ItemHandlerHelper.insertItem(rack.inventory(), stack, simulate);
        var breech = level.getBlockEntity(pos);
        if (breech instanceof MountedRocketStorage && !breech.isRemoved())
            return super.insert(arm, stack, simulate);
        if (!level.getBlockState(pos).isAir()) return stack;
        var mounted = mountedAt(level, pos);
        return mounted == null ? stack : new MountedRocketItemHandler(mounted.breech(), mounted.owner())
            .insertFirstAvailable(stack, simulate);
    }
}
