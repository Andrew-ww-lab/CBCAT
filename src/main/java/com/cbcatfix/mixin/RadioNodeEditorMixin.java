package com.cbcatfix.mixin;

import com.cbcatfix.client.ModuleNodeScreen;
import com.cbcatfix.rocket.ModuleGraph;
import com.cbcatfix.rocket.RocketNode;
import com.cbcatfix.rocket.RadioTelemetry;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.radiologistics.create.gui.NodeEditorScreen;
import com.radiologistics.create.node.AlgoNode;
import com.radiologistics.create.node.NodeGraph;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scope palette changes and save routing to the handheld screen, never to a real computer. */
@Mixin(value = NodeEditorScreen.class, remap = false)
abstract class RadioNodeEditorMixin implements RadioTelemetry.View {
    @Shadow @Final private BlockPos pos;
    @Shadow @Final private List<String> nodeOrder;
    @Shadow protected abstract void showErrorMessage(String message);
    @Unique private int cbcatfix$previewTicks;

    @Inject(method = "tick", at = @At("TAIL"))
    private void cbcatfix$preview(CallbackInfo ci) {
        if (pos != null && cbcatfix$previewTicks++ % 5 == 0) {
            RadioTelemetry.request(pos, ((NodeEditorScreen) (Object) this).graph);
        }
    }

    @Override public void cbcatfix$receive(RadioTelemetry.Snapshot data) {
        if (data.pos().equals(pos)) data.applyTo(((NodeEditorScreen) (Object) this).graph);
    }

    @Shadow @Final private static String[][] CONSTANT_CARDS;
    @Shadow @Final private Set<String> connectedModules;

    @Shadow private double zoom;
    @Shadow private double panX;
    @Shadow private double panY;
    @Shadow private boolean initializedPan;
    @Shadow protected abstract int nodeHeight(AlgoNode node);

    @Inject(method = "init", at = @At("HEAD"))
    private void cbcatfix$fitDraft(CallbackInfo ci) {
        if (!initializedPan && (Object) this instanceof ModuleNodeScreen screen) cbcatfix$fit(screen);
    }

    @Unique private void cbcatfix$fit(ModuleNodeScreen screen) {
        if (screen.graph.getNodes().isEmpty()) return;
        double left = Double.POSITIVE_INFINITY, top = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY, bottom = Double.NEGATIVE_INFINITY;
        for (var node : screen.graph.getNodes().values()) {
            left = Math.min(left, node.getX());
            top = Math.min(top, node.getY());
            right = Math.max(right, node.getX() + 128);
            bottom = Math.max(bottom, node.getY() + nodeHeight(node));
        }
        int width = screen.width - 128, height = screen.height - 28;
        zoom = Math.clamp(Math.min(width / (right - left + 48), height / (bottom - top + 48)), 0.25, 1.0);
        panX = (width - (left + right) * zoom) / 2;
        panY = (height - (top + bottom) * zoom) / 2;
        initializedPan = true;
    }

    @Unique private boolean cbcatfix$module() {
        return (Object) this instanceof ModuleNodeScreen;
    }

    @Inject(method = "autosave", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$noComputerAutosave(CallbackInfo ci) {
        if (cbcatfix$module()) ci.cancel();
    }

    @Inject(method = "saveAndClose", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$saveDraft(CallbackInfo ci) {
        if ((Object) this instanceof ModuleNodeScreen module) {
            ci.cancel();
            var draft = new ModuleGraph(module.graph.toNBT());
            if (draft.error().isEmpty()) module.saveDraft(draft.snapshot());
            else showErrorMessage(Component.translatable("gui.cbcatfix.radio." + draft.error()).getString());
        }
    }

    // Native imports append nodes. A module always needs exactly one output, so load a complete
    // program into the draft instead. The editor has already taken its undo snapshot here.
    @WrapOperation(method = "handleFileDialogSubmit", at = @At(value = "INVOKE",
        target = "Lcom/radiologistics/create/node/NodeGraph;mergeNBT(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void cbcatfix$import(NodeGraph graph, CompoundTag data, Operation<Void> original) {
        if (!((Object) this instanceof ModuleNodeScreen screen)) {
            original.call(graph, data);
            return;
        }
        var imported = new ModuleGraph(data);
        if (!imported.error().isEmpty()) {
            throw new IllegalArgumentException(Component.translatable("gui.cbcatfix.radio." + imported.error()).getString());
        }
        graph.loadNBT(imported.snapshot());
        nodeOrder.retainAll(graph.getNodes().keySet());
        cbcatfix$fit(screen);
    }

    // The sidebar, its hit test, scroll extent and search must see the same cards.
    @ModifyExpressionValue(method = {"getSidebarContentHeight", "renderSidebarCards", "handleSidebarClick", "getSearchableNodes"},
        at = @At(value = "FIELD", target = "Lcom/radiologistics/create/gui/NodeEditorScreen;CONSTANT_CARDS:[[Ljava/lang/String;"))
    private String[][] cbcatfix$rocketCards(String[][] original) {
        return cbcatfix$module() ? ModuleNodeScreen.CARDS : original;
    }

    @ModifyExpressionValue(method = {"getSidebarContentHeight", "renderSidebarCards", "handleSidebarClick", "getSearchableNodes"},
        at = @At(value = "FIELD", target = "Lcom/radiologistics/create/gui/NodeEditorScreen;TEXT_CARDS:[[Ljava/lang/String;"))
    private String[][] cbcatfix$constants(String[][] original) {
        return cbcatfix$module() ? CONSTANT_CARDS : original;
    }

    @ModifyExpressionValue(method = {"getSidebarContentHeight", "renderSidebarCards", "handleSidebarClick", "getSearchableNodes"},
        at = @At(value = "FIELD", target = "Lcom/radiologistics/create/gui/NodeEditorScreen;MATH_CARDS:[[Ljava/lang/String;"))
    private String[][] cbcatfix$localMath(String[][] original) {
        return cbcatfix$module() ? Arrays.stream(original).filter(card -> ModuleGraph.allowed(card[1])).toArray(String[][]::new) : original;
    }

    @Inject(method = {"getSignalsCards", "getLinkControllerCards", "getMediaCards"}, at = @At("HEAD"), cancellable = true)
    private void cbcatfix$hideHardware(CallbackInfoReturnable<List<String[]>> cir) {
        if (cbcatfix$module()) cir.setReturnValue(List.of());
    }

    @Inject(method = "getSignalsCards", at = @At("RETURN"))
    private void cbcatfix$computerCards(CallbackInfoReturnable<List<String[]>> cir) {
        if (!cbcatfix$module() && connectedModules.contains("antenna")) {
            cir.getReturnValue().add(ModuleNodeScreen.card(RocketNode.Kind.TRANSMIT));
            cir.getReturnValue().add(ModuleNodeScreen.card(RocketNode.Kind.TELEMETRY));
        }
    }

    @Inject(method = "getSectionHeaderTitle", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$section(String title, CallbackInfoReturnable<String> cir) {
        if (!cbcatfix$module()) return;
        if ("CONSTANTS".equals(title)) cir.setReturnValue(Component.translatable("gui.cbcatfix.radio.section").getString());
        if ("TEXT OPS".equals(title)) cir.setReturnValue(Component.translatable("gui.cbcatfix.radio.constants").getString());
    }

    @Inject(method = "nodeTitle", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$title(String type, CallbackInfoReturnable<String> cir) {
        if (RocketNode.Kind.find(type) != null) cir.setReturnValue(Component.translatable("node.cbcatfix." + type).getString());
    }

    @Inject(method = "getCardTitle", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$card(String type, String fallback, CallbackInfoReturnable<String> cir) {
        if (RocketNode.Kind.find(type) != null) cir.setReturnValue(Component.translatable("node.cbcatfix." + type).getString());
    }

    @Inject(method = "getPortType", at = @At("HEAD"), cancellable = true)
    private void cbcatfix$port(AlgoNode node, String port, boolean output, CallbackInfoReturnable<String> cir) {
        if (node instanceof RocketNode rocket) cir.setReturnValue(rocket.portType(port, output));
    }
}
