package com.cbcatfix.mixin;

import com.cbcatfix.balance.BalanceDefaults;
import com.dsvv.cbcat.cannon.rocketpod.contraption.MountedRocketPodContraption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = MountedRocketPodContraption.class, remap = false)
public class SmallPodLengthMixin {
    @ModifyConstant(method = "collectCannonBlocks", constant = @Constant(intValue = 2), require = 1, allow = 1)
    private int cbcatfix$minimumLength(int original) {
        return BalanceDefaults.SMALL_LAUNCHER_MIN_LENGTH;
    }
}
