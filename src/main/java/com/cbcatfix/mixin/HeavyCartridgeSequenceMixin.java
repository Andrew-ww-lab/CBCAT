package com.cbcatfix.mixin;

import com.cbcatfix.munitions.loading.HeavyCartridgeDeployment;
import com.dsvv.cbcat.registry.ItemRegister;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SequencedAssemblyRecipe.class, remap = false)
public abstract class HeavyCartridgeSequenceMixin {
    @Inject(method = "advance", at = @At("RETURN"))
    private void cbcatfix$keepCasing(ResourceLocation id, ItemStack input, RandomSource random,
                                    CallbackInfoReturnable<ItemStack> callback) {
        if (!id.equals(HeavyCartridgeDeployment.fillingRecipeId("gunpowder"))
            && !id.equals(HeavyCartridgeDeployment.fillingRecipeId("nitropowder"))) return;

        var output = callback.getReturnValue();
        if (ItemRegister.HEAVY_AUTOCANNON_EMPTY_CARTRIDGE.isIn(input)) {
            var powder = id.equals(HeavyCartridgeDeployment.fillingRecipeId("nitropowder"))
                ? rbasamoyai.createbigcannons.index.CBCItems.NITROPOWDER.get() : net.minecraft.world.item.Items.GUNPOWDER;
            output.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(input.copyWithCount(1), new ItemStack(powder))));
            return;
        }
        var casing = input.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyOne();
        var filled = output.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).stream().toList();
        if (!casing.isEmpty() && filled.size() == 2) {
            output.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(casing, filled.get(1))));
        }
    }
}
