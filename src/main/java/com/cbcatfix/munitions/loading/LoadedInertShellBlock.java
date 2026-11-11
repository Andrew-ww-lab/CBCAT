package com.cbcatfix.munitions.loading;

import com.dsvv.cbcat.cartridge.ProjectileCartridgeBlock;
import net.minecraft.world.entity.EntityType;
import rbasamoyai.createbigcannons.index.CBCBlocks;
import rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile;

public final class LoadedInertShellBlock extends ProjectileCartridgeBlock {
    public LoadedInertShellBlock(Properties properties, boolean charged) {
        super(properties, null, "mortar stone", charged);
    }

    @Override
    public EntityType<? extends AbstractBigCannonProjectile> getAssociatedEntityType() {
        return CBCBlocks.MORTAR_STONE.get().getAssociatedEntityType();
    }
}
