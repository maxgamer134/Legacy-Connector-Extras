package org.kylepitcock.legacyconnector.extras.thaumcraft;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;

/** The game's recipes by result, with the kinds Thaumcraft 4 does not know: smelting, stonecutting, smithing, other mods' machines. */
final class ModernRecipes {
    /** @param common one of the game's own kinds; others (machines) count only when an item has none of these */
    record Way(List<Ingredient> ingredients, int count, boolean common) {}

    private final Map<Item, List<Way>> ways = new HashMap<>();

    ModernRecipes(RecipeManager recipes, HolderLookup.Provider registries) {
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            try {
                Recipe<?> recipe = holder.value();
                ItemStack result = recipe.getResultItem(registries);
                if (result == null || result.isEmpty()) continue;
                List<Ingredient> ingredients = ingredients(recipe);
                if (ingredients.isEmpty()) continue;
                boolean common = recipe instanceof CraftingRecipe || recipe instanceof AbstractCookingRecipe || recipe instanceof StonecutterRecipe
                        || recipe instanceof SmithingTransformRecipe;
                ways.computeIfAbsent(result.getItem(), i -> new ArrayList<>()).add(new Way(ingredients, result.getCount(), common));
            } catch (RuntimeException | LinkageError e) {
                // another mod's recipe that cannot be asked outside its machine: not a source of aspects
            }
        }
    }

    List<Way> of(Item item) {
        return ways.getOrDefault(item, List.of());
    }

    private static List<Ingredient> ingredients(Recipe<?> recipe) {
        List<Ingredient> out = new ArrayList<>();
        if (recipe instanceof SmithingTransformRecipe) { // its getIngredients() is empty; the template is a tool, not material
            add(out, field(recipe, "base"));
            add(out, field(recipe, "addition"));
        } else {
            for (Ingredient i : recipe.getIngredients()) add(out, i);
        }
        return out;
    }

    private static void add(List<Ingredient> out, Ingredient i) {
        if (i != null && !i.isEmpty()) out.add(i);
    }

    private static Ingredient field(Recipe<?> recipe, String name) {
        try {
            Field f = SmithingTransformRecipe.class.getDeclaredField(name);
            f.setAccessible(true);
            return (Ingredient) f.get(recipe);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
