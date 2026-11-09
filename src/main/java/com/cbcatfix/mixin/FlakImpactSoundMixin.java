package com.cbcatfix.mixin;

import com.cbcatfix.client.FlakImpactFeedback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.CBCClientCommon;
import rbasamoyai.createbigcannons.block_hit_effects.BlockHitEffect;
import rbasamoyai.createbigcannons.block_hit_effects.ProjectileHitEffect;
import net.minecraft.world.level.Level;

@Mixin(value = CBCClientCommon.class, remap = false)
public final class FlakImpactSoundMixin {
    @Inject(method = "playCustomSound", at = @At("HEAD"), cancellable = true)
    private static void cbcatfix$limitSounds(BlockHitEffect.HitSound sound, Level level,
            double x, double y, double z, double dx, double dy, double dz, ProjectileHitEffect effect, CallbackInfo ci) {
        if (!FlakImpactFeedback.allowSound()) ci.cancel();
    }
}
