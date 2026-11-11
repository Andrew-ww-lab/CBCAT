package com.cbcatfix.munitions.loading;

import com.dsvv.cbcat.cartridge.FuzedProjectileCartridgeBlock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBigCannonProjectile;

/** Hidden physical adapter. No separate item is registered. */
public final class LoadedShellBlock extends FuzedProjectileCartridgeBlock<FuzedBigCannonProjectile> {
    private final String shell;
    public LoadedShellBlock(Properties properties, String shell, String mode) {
        super(properties, null, shell, mode.equals("charged")); this.shell = shell;
    }
    @Override public boolean isBaseFuze() {
        var original=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(shell.contains(":")?shell:"cbcatfix:"+shell));
        return original instanceof rbasamoyai.createbigcannons.munitions.big_cannon.FuzedProjectileBlock<?,?> fuzed && fuzed.isBaseFuze();
    }
    @Override @SuppressWarnings("unchecked") public EntityType<? extends FuzedBigCannonProjectile> getAssociatedEntityType() {
        return (EntityType<? extends FuzedBigCannonProjectile>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(shell.contains(":") ? shell : "cbcatfix:" + shell));
    }
}
