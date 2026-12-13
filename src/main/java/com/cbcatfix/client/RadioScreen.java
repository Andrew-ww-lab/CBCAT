package com.cbcatfix.client;

import com.cbcatfix.CbcatFix;
import com.cbcatfix.rocket.RadioMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = CbcatFix.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RadioScreen extends AbstractContainerScreen<RadioMenu> {
    private EditBox input;
    private Button tune;
    private boolean edited;
    private int displayedChannel = -2;

    public RadioScreen(RadioMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 236;
        imageHeight = 136;
    }

    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        event.register(RadioMenu.TYPE.get(), RadioScreen::new);
    }

    @Override protected void init() {
        String draft = edited && input != null ? input.getValue() : null;
        super.init();
        input = new EditBox(font, leftPos + 12, topPos + 48, 80, 20, Component.translatable("gui.cbcatfix.radio.channel"));
        input.setMaxLength(3);
        input.setFilter(s -> s.matches("[0-9]{0,3}"));
        addRenderableWidget(input);
        tune = addRenderableWidget(Button.builder(Component.translatable("gui.cbcatfix.radio.tune"), b -> apply())
            .bounds(leftPos + 103, topPos + 48, 120, 20).build());
        displayedChannel = menu.channel();
        input.setValue(draft == null ? Integer.toString(Math.max(0, displayedChannel)) : draft);
        input.setResponder(s -> { edited = true; tune.active = valid(); });
        tune.active = valid();
        setInitialFocus(input);
    }

    private boolean valid() {
        return !input.getValue().isEmpty() && Integer.parseInt(input.getValue()) <= 255;
    }

    private void apply() {
        if (valid() && minecraft != null && minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, Integer.parseInt(input.getValue()));
    }

    @Override protected void containerTick() {
        if (!edited && displayedChannel != menu.channel()) {
            displayedChannel = menu.channel();
            input.setValue(Integer.toString(Math.max(0, displayedChannel)));
            edited = false;
        }
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (input.isFocused() && (key == 257 || key == 335)) { apply(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff947950);
        g.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xff312e29);
        g.fill(leftPos + 9, topPos + 80, leftPos + imageWidth - 9, topPos + 109, 0xff172520);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 12, 12, 0xffffddaa);
        g.drawString(font, Component.translatable("gui.cbcatfix.radio.channel"), 12, 32, 0xffeeeeee);
        g.drawString(font, menu.reception(), 14, 90, 0xffa9e3ab);
        g.drawString(font, Component.translatable("gui.cbcatfix.radio.commands"), 12, 116, 0xffeeeeee);
    }
}
