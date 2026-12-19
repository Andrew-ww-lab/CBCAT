package com.cbcatfix.client;

import com.cbcatfix.rocket.ModuleGraph;
import com.cbcatfix.rocket.RadioMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Item pairing and node draft. No edit is applied to the held stack until Save. */
public final class ModuleSetupScreen extends AbstractContainerScreen<RadioMenu> {
    private static final int GOLD = 0xffffd796, IVORY = 0xffeee6db, GREEN = 0xffa9e3ab;
    private final Inventory inventory;
    private CompoundTag draft;
    private EditBox channel;
    private Button save;
    private boolean unlink;
    private boolean legacy;
    private String error;

    public ModuleSetupScreen(RadioMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.inventory = inventory;
        imageWidth = 308;
        imageHeight = 216;
        setDraft(menu.graph());
        legacy = draft.isEmpty() && !menu.program().isBlank();
    }

    void setDraft(CompoundTag graph) {
        draft = graph;
        legacy = false;
        error = graph.isEmpty() ? "" : new ModuleGraph(graph).error();
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.cbcatfix.radio." + key, args);
    }

    private Button button(String key, int x, int y, int w, Button.OnPress action) {
        return addRenderableWidget(Button.builder(label(key), action).bounds(leftPos + x, topPos + y, w, 18).build());
    }

    @Override protected void init() {
        String number = channel == null ? Integer.toString(menu.channel()) : channel.getValue();
        super.init();
        channel = addRenderableWidget(new EditBox(font, leftPos + 78, topPos + 32, 36, 16, label("channel")));
        channel.setMaxLength(3);
        channel.setFilter(s -> s.matches("[0-9]{0,3}"));
        channel.setValue(number);
        channel.setResponder(s -> validate());
        if (menu.computer() != null) button(unlink ? "restore" : "unlink", 208, 52, 87, b -> {
            unlink = !unlink;
            b.setMessage(label(unlink ? "restore" : "unlink"));
        });
        button("edit_nodes", 13, 96, 168, b -> minecraft.setScreen(new ModuleNodeScreen(this, draft)));
        button("direct", 185, 96, 110, b -> {
            setDraft(new CompoundTag());
            validate();
        });
        button("example_auto", 13, 138, 105, b -> openExample(ModuleGraph.Example.AUTO));
        button("example_radio", 121, 138, 89, b -> openExample(ModuleGraph.Example.RADIO));
        button("example_hybrid", 213, 138, 82, b -> openExample(ModuleGraph.Example.HYBRID));
        if (legacy) button("legacy_editor", 13, 187, 105, b -> minecraft.setScreen(new RadioScreen(menu, inventory, title)));
        button("cancel", 121, 187, 83, b -> onClose());
        save = button("save", 208, 187, 87, b -> {
            int id = Integer.parseInt(channel.getValue());
            if (legacy) PacketDistributor.sendToServer(new RadioMenu.Save(menu.containerId, id, menu.program(), unlink));
            else PacketDistributor.sendToServer(new RadioMenu.SaveNodes(menu.containerId, id, draft, unlink));
        });
        validate();
    }

    private void openExample(ModuleGraph.Example example) {
        minecraft.setScreen(new ModuleNodeScreen(this, ModuleGraph.example(example)));
    }

    private boolean validChannel() {
        return !channel.getValue().isBlank() && Integer.parseInt(channel.getValue()) <= 255;
    }

    private void validate() {
        save.active = validChannel() && error.isEmpty();
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key != 256 && channel.isFocused()) {
            channel.keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xff947950);
        g.fill(x + 2, y + 2, x + 306, y + 214, 0xff312e29);
        g.fill(x + 4, y + 4, x + 304, y + 25, 0xff493c2f);
        g.fill(x + 8, y + 75, x + 300, y + 181, 0xff172520);
        g.fill(x + 8, y + 75, x + 10, y + 181, 0xff8fc0a0);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 13, 11, GOLD);
        g.drawString(font, label("channel"), 13, 36, IVORY);
        boolean preview = validChannel() && Integer.parseInt(channel.getValue()) == menu.channel() && !unlink;
        var computer = menu.computer();
        Component reception = preview ? menu.reception() : label("pending");
        if ((computer == null || unlink) && (legacy || !draft.isEmpty())) reception = label("local_graph");
        g.drawString(font, reception, 125, 36, GREEN);
        g.drawString(font, computer == null || unlink ? label("unpaired") : label("bound", computer.pos().toShortString()), 13, 57, IVORY);
        Component status = legacy ? label("legacy") : draft.isEmpty() ? label("direct_mode")
            : label("counts", draft.getList("nodes", Tag.TAG_COMPOUND).size(), draft.getList("links", Tag.TAG_COMPOUND).size());
        g.drawString(font, status, 15, 82, GREEN);
        g.drawString(font, label("templates"), 15, 123, GOLD);
        var hint = !validChannel() ? label("bad_channel") : !error.isEmpty() ? label(error) : label("draft");
        g.drawWordWrap(font, hint, 15, 161, 278, save.active ? IVORY : 0xffff9999);
    }
}
