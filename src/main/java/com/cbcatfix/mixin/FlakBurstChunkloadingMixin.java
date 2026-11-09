package com.cbcatfix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.server.level.ServerLevel;
import rbasamoyai.createbigcannons.munitions.fragment_burst.CBCProjectileBurst;
import rbasamoyai.ritchiesprojectilelib.RitchiesProjectileLib;

@Mixin(value = CBCProjectileBurst.class, remap = false)
public abstract class FlakBurstChunkloadingMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lrbasamoyai/ritchiesprojectilelib/RitchiesProjectileLib;queueForceLoad(Lnet/minecraft/server/level/ServerLevel;II)V"))
    private void cbcatfix$skipFlakTickets(ServerLevel level, int x, int z) {
        if (!((Object)this instanceof com.cbcatfix.munitions.FlakFragmentBurst)) RitchiesProjectileLib.queueForceLoad(level,x,z);
    }
}
