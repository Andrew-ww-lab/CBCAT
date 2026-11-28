package com.cbcatfix.audit;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import org.apache.commons.lang3.tuple.Pair;

final class RecipeSnapshot {
    static void write(ServerLevel level) throws Exception {
        var rows = new ArrayList<String>();
        var grid = RecipeGridHandler.GroupedItems.class.getDeclaredField("grid");
        grid.setAccessible(true);
        for (var holder : level.getRecipeManager().getRecipes()) {
            String id = holder.id().toString();
            var recipe = holder.value();
            String manual = "NOT TESTED";
            String automated = "NOT TESTED";
            if (recipe instanceof CraftingRecipe crafting && !crafting.isSpecial()) {
                try {
                    var stacks = new ArrayList<ItemStack>();
                    for (var ingredient : crafting.getIngredients()) {
                        stacks.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copyWithCount(1));
                    }
                    int width = crafting instanceof ShapedRecipe shaped ? shaped.getWidth() : Math.min(3, stacks.size());
                    if (width > 0) {
                        while (stacks.size() % width != 0) stacks.add(ItemStack.EMPTY);
                        int height = stacks.size() / width;
                        var input = CraftingInput.of(width, height, stacks);
                        var actual = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,level);
                        if (actual.isPresent() && actual.get().id().equals(holder.id())) {
                            var result = crafting.assemble(input,level.registryAccess());
                            if (!result.isEmpty()) {
                                manual = "VERIFIED";
                                var grouped = new RecipeGridHandler.GroupedItems();
                                @SuppressWarnings("unchecked")
                                var cells = (java.util.Map<Pair<Integer,Integer>,ItemStack>) grid.get(grouped);
                                for(int i=0;i<stacks.size();i++) cells.put(Pair.of(i%width,height-1-i/width),stacks.get(i));
                                var machine = RecipeGridHandler.tryToApplyRecipe(level,grouped);
                                if(machine!=null && ItemStack.matches(result,machine)) automated="AUTOMATABLE ALREADY";
                            }
                        }
                    }
                } catch (RuntimeException ex) { automated="NOT TESTED"; }
            }
            rows.add(String.join("\t",id,manual,automated));
        }
        java.nio.file.Files.write(java.nio.file.Path.of("recipe-snapshot.tsv"),rows);
    }
}
