package com.cbcatfix.client;

import com.cbcatfix.rocket.ModuleGraph;
import com.cbcatfix.rocket.RocketNode;
import com.radiologistics.create.gui.NodeEditorScreen;
import com.radiologistics.create.node.NodeGraph;
import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;

/** Native editor over a private draft. The outer item menu owns the only network save. */
public final class ModuleNodeScreen extends NodeEditorScreen {
    public static final String[][] CARDS = Arrays.stream(RocketNode.Kind.values()).filter(RocketNode.Kind::onboard)
        .map(ModuleNodeScreen::card).toArray(String[][]::new);
    private final ModuleSetupScreen parent;

    public static String[] card(RocketNode.Kind kind) {
        return new String[]{kind.type, kind.type, kind.icon};
    }

    ModuleNodeScreen(ModuleSetupScreen parent, CompoundTag draft) {
        super(null, load(draft), new CompoundTag());
        this.parent = parent;
    }

    private static NodeGraph load(CompoundTag draft) {
        var graph = new NodeGraph();
        if (draft.isEmpty() || !new ModuleGraph(draft).error().isEmpty()) {
            graph.addNode(new RocketNode(RocketNode.Kind.OUTPUT, "output", 2580, 1560));
        } else graph.loadNBT(draft);
        return graph;
    }

    public void saveDraft(CompoundTag draft) {
        parent.setDraft(draft);
        onClose();
    }

    @Override public void onClose() {
        if (minecraft.player != null && minecraft.player.containerMenu == parent.getMenu()) minecraft.setScreen(parent);
        else minecraft.setScreen(null);
    }

    @Override public void tick() {
        if (minecraft.player == null || minecraft.player.containerMenu != parent.getMenu()) {
            minecraft.setScreen(null);
            return;
        }
        super.tick();
    }
}
