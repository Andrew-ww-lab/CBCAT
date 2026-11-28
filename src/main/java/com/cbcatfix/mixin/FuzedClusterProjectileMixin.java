package com.cbcatfix.mixin;

import com.dsvv.cbcat.cluster_munition.FuzedClusterProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBigCannonProjectile;

/** CBCAT omits its cluster payload from saves; serialize its native fields directly. */
@Mixin(value = FuzedClusterProjectile.class, remap = false)
public abstract class FuzedClusterProjectileMixin extends FuzedBigCannonProjectile {
    @Shadow protected ItemStack[] secondaryFuzes;
    @Shadow protected String projectile;
    @org.spongepowered.asm.mixin.Unique private boolean cbcatfix$released;

    protected FuzedClusterProjectileMixin(EntityType<? extends FuzedBigCannonProjectile> type, Level level) {
        super(type, level);
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "detonate", at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true)
    private void cbcatfix$sharedRelease(net.minecraft.core.Position position, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (level().isClientSide() || cbcatfix$released) {
            ci.cancel();
            return;
        }
        cbcatfix$released = true;
        com.cbcatfix.munitions.ClusterEffect.release(this, projectile, com.cbcatfix.munitions.ClusterPayload.normalizeFuzes(secondaryFuzes));
        ci.cancel();
    }

    @Override public void writeSpawnData(net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        super.writeSpawnData(buffer);
        buffer.writeUtf(projectile);
    }

    @Override public void readSpawnData(net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        super.readSpawnData(buffer);
        projectile = buffer.readUtf();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (cbcatfix$released) tag.putBoolean("CbcatFixClusterReleased", true);
        ListTag fuzes = new ListTag();
        for (ItemStack fuze : secondaryFuzes) fuzes.add(fuze.saveOptional(level().registryAccess()));
        tag.put("SecondaryFuzes", fuzes);
        tag.putString("Projectile", projectile);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        cbcatfix$released = tag.getBoolean("CbcatFixClusterReleased");
        if (tag.contains("SecondaryFuzes", 9)) {
            ListTag fuzes = tag.getList("SecondaryFuzes", 10);
            secondaryFuzes = new ItemStack[fuzes.size()];
            for (int i = 0; i < fuzes.size(); i++)
                secondaryFuzes[i] = ItemStack.parseOptional(level().registryAccess(), fuzes.getCompound(i));
        }
        if (tag.contains("Projectile", 8)) projectile = tag.getString("Projectile");
    }
}
