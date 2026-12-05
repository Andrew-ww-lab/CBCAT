package com.cbcatfix.mixin;

import com.cbcatfix.munitions.loading.ShellLoading;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.index.CBCDataComponents;
import rbasamoyai.createbigcannons.munitions.big_cannon.BigCannonProjectileBlockEntity;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;

import java.util.List;

@Mixin(value = ProjectileBlock.class, remap = false)
public abstract class ShellLoadingProjectileMixin {
    @Inject(method = "getHandloadingInfo", at = @At("RETURN"), cancellable = true)
    private void cbcatfix$load(ItemStack stack, BlockPos pos, Direction direction, HolderLookup.Provider registries,
                              CallbackInfoReturnable<StructureBlockInfo> callback) {
        Block backend = ShellLoading.backend(stack);
        if (backend == null && !stack.has(com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE)) return;
        StructureBlockInfo original = callback.getReturnValue();
        CompoundTag tag = original.nbt() == null ? new CompoundTag() : original.nbt();
        // CBCAT reads the cluster payload from the block entity's "components" field when firing.
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ItemStack stored = stack;
        if (stack.getItem() instanceof com.cbcatfix.munitions.ClusterShellItem) {
            stored = stack.transmuteCopy(com.dsvv.cbcat.registry.BlockRegister.CLUSTER_BLOCK.asItem());
            stored.copyFrom(stack, com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE);
        }
        tag.put("components", DataComponentPatch.CODEC.encodeStart(ops, stored.getComponentsPatch()).getOrThrow());
        BlockState state = backend == null ? original.state() : backend.withPropertiesOf(original.state());
        callback.setReturnValue(new StructureBlockInfo(pos, state, tag));
    }

    @Inject(method = "getExtractedItem", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$extract(StructureBlockInfo info, HolderLookup.Provider registries,
                                 CallbackInfoReturnable<ItemStack> callback) {
        ItemStack shell = ShellLoading.base(info.state().getBlock());
        if (shell.isEmpty()) return;
        String mode = ShellLoading.mode(shell);
        CompoundTag tag = info.nbt();
        if (tag != null) {
            if (tag.contains("components")) {
                var ops = registries.createSerializationContext(NbtOps.INSTANCE);
                DataComponentPatch.CODEC.parse(ops, tag.getCompound("components")).result().ifPresent(shell::applyComponents);
            }
            ItemStack tracer = ItemStack.parseOptional(registries, tag.getCompound("Tracer"));
            if (!tracer.isEmpty()) shell.set(CBCDataComponents.TRACER, ItemContainerContents.fromItems(List.of(tracer)));
        }
        callback.setReturnValue(com.cbcatfix.munitions.ClusterPayload.identify(ShellLoading.withMode(shell, mode)));
    }

    @Inject(method = "getExtractedItem", at = @At("RETURN"), cancellable = true)
    private void cbcatfix$restoreClusterContents(StructureBlockInfo info, HolderLookup.Provider registries,
                                                CallbackInfoReturnable<ItemStack> callback) {
        if (!(info.state().getBlock() instanceof com.dsvv.cbcat.cluster_munition.FuzedClusterProjectileBlock)) return;
        CompoundTag tag = info.nbt();
        if (tag == null || !tag.contains("components")) return;
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        DataComponentPatch.CODEC.parse(ops, tag.getCompound("components")).result().ifPresent(patch -> {
            var stack = callback.getReturnValue();
            var stored = new ItemStack(stack.getItem());
            stored.applyComponents(patch);
            stack.copyFrom(stored, com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_PROJECTILE,
                com.dsvv.cbcat.registry.DataComponentRegistry.CLUSTER_FUZES);
            callback.setReturnValue(com.cbcatfix.munitions.ClusterPayload.identify(stack));
        });
    }

    @Inject(method = "getCloneItemStack", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$pick(LevelReader level, BlockPos pos, BlockState state, CallbackInfoReturnable<ItemStack> callback) {
        ItemStack shell = ShellLoading.base(state.getBlock());
        if (shell.isEmpty()) return;
        String mode = ShellLoading.mode(shell);
        var blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) shell.applyComponents(blockEntity.collectComponents());
        if (blockEntity instanceof BigCannonProjectileBlockEntity projectile) {
            shell.set(CBCDataComponents.TRACER, ItemContainerContents.fromItems(List.of(projectile.getTracer())));
        }
        callback.setReturnValue(com.cbcatfix.munitions.ClusterPayload.identify(ShellLoading.withMode(shell, mode)));
    }
}
