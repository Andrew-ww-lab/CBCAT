package com.cbcatfix.mixin;

import com.cbcatfix.client.MountedPodPreview;
import com.cbcatfix.client.RocketAttachmentHint;
import com.cbcatfix.rocket.MountedRocketInteraction;
import com.cbcatfix.rocket.MountedRocketStorage;
import com.cbcatfix.rocket.RocketRackBlock;
import com.cbcatfix.rocket.RocketTargetResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.munitions.fuzes.FuzeSelectionHandler;

/** Makes CBC's fuze placement hint follow one stored rocket instead of its root block. */
@Mixin(value = FuzeSelectionHandler.class, remap = false)
public abstract class FuzeSelectionHandlerMixin {
    @Shadow private Object bbOutlineSlot;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$outlineIndividualRocketFuze(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!rbasamoyai.createbigcannons.config.CBCConfigs.client().highlightFuzeInputOnShellBlocks.get()) return;
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null
            || minecraft.player.isSpectator() || minecraft.player.isShiftKeyDown()) return;
        var held = minecraft.player.getMainHandItem();
        if (MountedPodPreview.showAttachmentHint(minecraft, held)) {
            ci.cancel();
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) return;

        var pos = blockHit.getBlockPos();
        var target = RocketTargetResolver.resolveInteraction(minecraft.level, blockHit, minecraft.player).orElse(null);
        if (target != null) {
            ci.cancel();
            var hint = RocketAttachmentHint.select(target.rocket(), held, target.attachmentZones(), target.localHit());
            if (hint != null) hint.show(bbOutlineSlot, Vec3.atLowerCornerOf(target.root().pos()));
            return;
        }

        var rack = RocketRackBlock.rackAt(minecraft.level, pos);
        if (rack != null) {
            ci.cancel();
            int slot = rack.nearestOccupiedSlot(blockHit.getLocation());
            if (slot < 0) return;
            var hint = RocketAttachmentHint.select(rack.inventory().getStackInSlot(slot), held,
                rack.attachmentZones(slot), blockHit.getLocation());
            if (hint != null) hint.show(bbOutlineSlot, Vec3.ZERO);
            return;
        }

        var breech = MountedRocketInteraction.findBreech(minecraft.level, pos);
        if (breech instanceof MountedRocketStorage storage) {
            ci.cancel();
            var selection = MountedRocketInteraction.viewed(breech, minecraft.player, false);
            if (selection == null) return;
            var hint = RocketAttachmentHint.select(storage.cbcatfix$rocketInSlot(selection.slot()), held,
                selection.mount().attachmentZones(), selection.hit());
            if (hint != null) hint.show(bbOutlineSlot, Vec3.atLowerCornerOf(breech.getBlockPos()));
        }
    }
}
