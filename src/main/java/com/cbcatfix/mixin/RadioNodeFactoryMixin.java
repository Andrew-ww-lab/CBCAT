package com.cbcatfix.mixin;

import com.cbcatfix.rocket.RocketNode;
import com.radiologistics.create.node.AlgoNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Radiologistics uses this factory for palette clicks, undo, import and loading saved graphs. */
@Mixin(value = AlgoNode.class, remap = false)
abstract class RadioNodeFactoryMixin {
    @Inject(method = "createNode", at = @At("HEAD"), cancellable = true)
    private static void cbcatfix$create(String type, String id, double x, double y, CallbackInfoReturnable<AlgoNode> result) {
        var kind = RocketNode.Kind.find(type);
        if (kind != null) result.setReturnValue(new RocketNode(kind, id, x, y));
    }
}
