package com.cbcatfix.recipecapture;

import com.google.gson.Gson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Optional development client capture. Registered only when capture.init.gradle is supplied. */
@EventBusSubscriber(modid = "cbcatfix", value = Dist.CLIENT)
public final class RecipeCatalogCapture {
    private static final Set<String> NAMESPACES = Set.of("minecraft", "create", "createbigcannons", "cbc_at", "cbcatfix");
    private static boolean started;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (started || game.level == null || game.player == null) return;
        started = true;
        var stacks = BuiltInRegistries.ITEM.stream().filter(item -> NAMESPACES.contains(BuiltInRegistries.ITEM.getKey(item).getNamespace()))
            .map(item -> item.getDefaultInstance()).filter(stack -> !stack.isEmpty())
            .sorted(Comparator.comparing(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()))).toList();
        game.setScreen(new AtlasScreen(stacks, game.gameDirectory.toPath().resolve("recipe-editor-capture")));
    }

    private record ItemInfo(String id, String name, String category, List<String> tags, int maxStack) {}
    private record Snapshot(int tile, int columns, int rows, int width, int height,
                            int maxWidth, int maxHeight, List<ItemInfo> items, List<String> activeRecipes) {}

    private static final class AtlasScreen extends Screen {
        private static final int TILE = 22;
        private final List<ItemStack> stacks;
        private final Path output;
        private int page;

        AtlasScreen(List<ItemStack> stacks, Path output) {
            super(Component.literal("Recipe ingredient capture"));
            this.stacks = stacks;
            this.output = output;
        }

        @Override public boolean isPauseScreen() { return false; }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float time) {
            graphics.fill(0, 0, width, height, 0xff242622);
            int columns = width / TILE;
            int rows = height / TILE;
            int pageSize = columns * rows;
            for (int i = 0; i < pageSize && page * pageSize + i < stacks.size(); i++) {
                graphics.renderItem(stacks.get(page * pageSize + i), i % columns * TILE + 3, i / columns * TILE + 3);
            }
            graphics.flush();
            try (var image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
                Files.createDirectories(output);
                image.writeToFile(output.resolve("icons-" + page + ".png"));
                if (++page * pageSize < stacks.size()) return;
                var items = stacks.stream().map(stack -> {
                    var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    var tags = stack.getTags().map(tag -> tag.location().toString()).sorted().toList();
                    String category = stack.getItem() instanceof BlockItem ? "block"
                        : stack.getItem().getClass().getPackageName().contains("munition") ? "ammunition"
                        : stack.isDamageableItem() ? "equipment" : "item";
                    return new ItemInfo(id.toString(), stack.getHoverName().getString(), category, tags, stack.getMaxStackSize());
                }).toList();
                var recipes = minecraft.level.getRecipeManager().getRecipes().stream()
                    .map(holder -> holder.id().toString()).sorted().toList();
                var snapshot = new Snapshot(TILE, columns, rows, width, height,
                    ShapedRecipePattern.getMaxWidth(), ShapedRecipePattern.getMaxHeight(), items, recipes);
                Files.writeString(output.resolve("snapshot.json"), new Gson().toJson(snapshot));
                System.out.println("RECIPE EDITOR CAPTURE: " + items.size() + " registered items, " + page
                    + " atlas pages, Create max " + snapshot.maxWidth + "x" + snapshot.maxHeight);
                minecraft.stop();
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }
}
