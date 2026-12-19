package com.cbcatfix.client;

import com.cbcatfix.CbcatFix;
import com.cbcatfix.rocket.ModuleScript;
import com.cbcatfix.rocket.RadioMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = CbcatFix.MOD_ID, value = Dist.CLIENT)
public final class RadioScreen extends AbstractContainerScreen<RadioMenu> {
    private static final int LABEL = 0xffffddaa;
    private static final int TEXT = 0xffeee6db;
    private EditBox channel;
    private MultiLineEditBox editor;
    private Button save;
    private Button connection;
    private Button copy;
    private Button paste;
    private Button help;
    private boolean showHelp;
    private boolean unlink;
    private int error;

    public RadioScreen(RadioMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 308;
        imageHeight = 220;
    }

    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("radiologistics")) {
            event.register(RadioMenu.TYPE.get(), ModuleSetupScreen::new);
        }
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.cbcatfix.radio." + key, args);
    }

    private Button button(String key, int x, int y, int width, Button.OnPress action) {
        return addRenderableWidget(Button.builder(label(key), action)
            .bounds(leftPos + x, topPos + y, width, 18).build());
    }

    @Override protected void init() {
        String draft = editor == null ? menu.program() : editor.getValue();
        String number = channel == null ? Integer.toString(menu.channel()) : channel.getValue();
        super.init();
        channel = addRenderableWidget(new EditBox(font, leftPos + 94, topPos + 25, 36, 16, label("channel")));
        channel.setMaxLength(3);
        channel.setFilter(s -> s.matches("[0-9]{0,3}"));
        channel.setValue(number);
        channel.setResponder(s -> validate());

        connection = button("unlink", 213, 48, 84, b -> {
            unlink = !unlink;
            updateView();
        });
        connection.visible = menu.computer() != null;
        editor = addRenderableWidget(new MultiLineEditBox(font, leftPos + 11, topPos + 73, 286, 97,
            label("placeholder"), label("program")));
        editor.setCharacterLimit(ModuleScript.MAX_LENGTH);
        editor.setValue(draft);
        editor.setValueListener(s -> validate());
        copy = button("copy", 11, 192, 61, b -> minecraft.keyboardHandler.setClipboard(editor.getValue()));
        paste = button("paste", 75, 192, 65, b -> {
            String text = minecraft.keyboardHandler.getClipboard().replace("\r", "");
            if (text.length() > ModuleScript.MAX_LENGTH) {
                minecraft.player.displayClientMessage(label("long", ModuleScript.MAX_LENGTH), false);
                return;
            }
            editor.setValue(text);
            setFocused(editor);
        });
        help = button("help", 143, 192, 69, b -> {
            showHelp = !showHelp;
            updateView();
        });
        save = button("save", 215, 192, 82, b -> {
            PacketDistributor.sendToServer(new RadioMenu.Save(menu.containerId,
                Integer.parseInt(channel.getValue()), editor.getValue(), unlink));
        });
        updateView();
        validate();
    }

    private boolean validChannel() {
        return !channel.getValue().isEmpty() && Integer.parseInt(channel.getValue()) <= 255;
    }

    private void validate() {
        error = ModuleScript.errorLine(editor.getValue());
        save.active = error == 0 && validChannel();
    }

    private void updateView() {
        connection.setMessage(label(unlink ? "restore" : "unlink"));
        help.setMessage(label(showHelp ? "program" : "help"));
        editor.visible = copy.visible = paste.visible = !showHelp;
        setFocused(showHelp ? help : editor);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key != 256 && (editor.isFocused() || channel.isFocused())) {
            getFocused().keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff947950);
        g.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xff312e29);
        g.fill(leftPos + 10, topPos + 72, leftPos + 298, topPos + 171, 0xff172520);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 11, 10, LABEL);
        g.drawString(font, label("channel"), 11, 29, TEXT);
        boolean preview = validChannel() && Integer.parseInt(channel.getValue()) == menu.channel() && !unlink;
        var computer = menu.computer();
        Component reception = preview ? menu.reception() : label("pending");
        if ((computer == null || unlink) && !editor.getValue().isBlank()) reception = label("local");
        g.drawString(font, reception, 140, 29, 0xffa9e3ab);
        Component binding = computer == null || unlink ? label("unpaired") : label("bound", computer.pos().toShortString());
        g.drawString(font, binding, 11, 53, TEXT);
        if (showHelp) g.drawWordWrap(font, label("guide"), 15, 77, 278, TEXT);
        Component hint = !validChannel() ? label("bad_channel") : error > 0 ? label("error", error)
            : editor.getValue().isBlank() ? label("commands") : label("valid");
        g.drawString(font, hint, 11, 177, save.active ? LABEL : 0xffff9999);
    }
}
