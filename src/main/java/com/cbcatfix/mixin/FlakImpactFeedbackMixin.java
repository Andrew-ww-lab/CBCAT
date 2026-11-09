package com.cbcatfix.mixin;

import com.cbcatfix.client.FlakImpactFeedback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.network.CBCClientHandlers;
import rbasamoyai.createbigcannons.network.ClientboundPlayBlockHitEffectPacket;

@Mixin(value = CBCClientHandlers.class, remap = false)
public final class FlakImpactFeedbackMixin {
    @Inject(method = "playBlockHitEffect", at = @At("HEAD"), cancellable = true)
    private static void cbcatfix$limitImpacts(ClientboundPlayBlockHitEffectPacket packet, CallbackInfo ci) {
        if (!FlakImpactFeedback.begin(packet)) ci.cancel();
    }
    @Inject(method = "playBlockHitEffect", at = @At("RETURN"))
    private static void cbcatfix$endImpact(ClientboundPlayBlockHitEffectPacket packet, CallbackInfo ci) {
        FlakImpactFeedback.end();
    }
}
