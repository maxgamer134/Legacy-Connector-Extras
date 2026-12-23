package org.kylepitcock.legacyconnector.extras.thaumcraft;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import org.kylepitcock.legacyconnector.api.LegacyAccess;
import org.kylepitcock.legacyconnector.api.LegacyApi;
import org.kylepitcock.legacyconnector.api.LegacyContentHooks;
import org.kylepitcock.legacyconnector.api.LegacyItems;
import org.kylepitcock.legacyconnector.api.LegacyVersion;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Thaumcraft 4 aspects for everything Minecraft 1.7.10 did not have. Two parts:
 *
 * <ul>
 *   <li>{@link #register}: the base values of {@code modern_aspects.txt} go through Thaumcraft's own {@code registerObjectTag}, as any add-on's
 *       would, so Thaumcraft works out what is made of them itself. An item that already has aspects keeps them.</li>
 *   <li>{@link #answer}: when Thaumcraft still finds nothing for a modern item, its value comes from what it weathered from, from the recipes
 *       Thaumcraft does not see (smelting, stonecutting, smithing, or crafting that rounds down to nothing), or last from its material.</li>
 * </ul>
 *
 * <p>Items of 1.7.10 and of hosted mods from that time are never answered for: if Thaumcraft gives them nothing, that is how it was. Values
 * filled in here are kept apart from Thaumcraft's table and dropped when the recipes change.
 */
public final class Tc4ModernAspects {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/ModernAspects");
    private static final int ANY_DAMAGE = 32767;
    private static final Set<LegacyVersion> THAUMCRAFT_ERA = Set.of(LegacyVersion.VB1_7_3, LegacyVersion.V1_0, LegacyVersion.V1_1,
            LegacyVersion.V1_2_5, LegacyVersion.V1_3_2, LegacyVersion.V1_4_7, LegacyVersion.V1_5_2, LegacyVersion.V1_6_4, LegacyVersion.V1_7_2, LegacyVersion.V1_7_10);
    private static final Map<Item, Boolean> MODERN = new ConcurrentHashMap<>();
    /** The recipes in use and the values worked out from them; replaced as one when the recipes change. */
    private static volatile State state;
    private static volatile Set<String> oldNames;

    private static final class State {
        final Supplier<ModernRecipes> source;
        final Map<Item, Map<String, Integer>> known = new ConcurrentHashMap<>();
        private ModernRecipes recipes;

        State(Supplier<ModernRecipes> source) {
            this.source = source;
        }

        synchronized ModernRecipes recipes() {
            if (recipes == null) recipes = source.get();
            return recipes;
        }
    }

    private Tc4ModernAspects() {}

    /** New recipes and tags are there; they are read when the first item needs them. */
    static void recipesChanged(Supplier<ModernRecipes> source) {
        state = new State(source);
    }

    // ------------------------------------------------------------------ base values

    static void register() {
        for (String prefix : new String[] {"legacyconnector_relocated.sbs_1_7_10.", ""}) {
            Class<?> api = find(prefix + "thaumcraft.api.ThaumcraftApi");
            if (api == null || Arrays.stream(api.getFields()).noneMatch(f -> f.getName().equals("objectTags"))) continue; // Thaumcraft 6 keeps them elsewhere
            register(api, find(prefix + "thaumcraft.api.aspects.Aspect"), find(prefix + "thaumcraft.api.aspects.AspectList"));
            return;
        }
    }

    private static void register(Class<?> api, Class<?> aspects, Class<?> list) {
        Map<?, ?> table = (Map<?, ?>) LegacyAccess.getStatic(api, "objectTags");
        int done = 0;
        for (Map.Entry<String, Map<String, Integer>> e : AspectTable.values().entrySet()) {
            Object stack = LegacyContentHooks.legacyStack(ResourceLocation.withDefaultNamespace(e.getKey()), 1, LegacyVersion.V1_7_10).orElse(null);
            if (stack == null) continue; // not in this version of the game
            Object item = Mc.item(stack);
            if (has(table.get(Arrays.asList(item, Mc.damage(stack)))) || has(table.get(Arrays.asList(item, ANY_DAMAGE)))) continue;
            Object value = LegacyAccess.newInstance(list);
            e.getValue().forEach((name, amount) -> LegacyAccess.invoke(value, "add", LegacyAccess.getStatic(aspects, name), amount));
            LegacyAccess.invokeStatic(api, "registerObjectTag", Mc.V1_7_10.make("net.minecraft.item.ItemStack", item, 1, ANY_DAMAGE), value);
            done++;
        }
        LOG.info("Thaumcraft aspects registered for {} items 1.7.10 did not have", done);
    }

    private static Class<?> find(String name) {
        try {
            return Class.forName(name, false, Thread.currentThread().getContextClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ the question Thaumcraft could not answer

    /**
     * Called by Thaumcraft's {@code getObjectTags} with its own result (put there by {@code patch.ModernAspectsPatcher}).
     *
     * @param manager Thaumcraft's {@code ThaumcraftCraftingManager}
     * @return {@code result}, or a new aspect list when that is empty and the item is a modern one
     */
    public static Object answer(Class<?> manager, Object legacyStack, Object result) {
        State now = state;
        if (now == null || legacyStack == null || has(result)) return result;
        try {
            ItemStack stack = LegacyItems.fromLegacy(legacyStack);
            if (stack.isEmpty() || !modern(stack.getItem())) return result;
            Map<String, Integer> aspects = new Search(now, manager).of(stack.getItem());
            return aspects.isEmpty() ? result : toList(manager, aspects);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("No aspects for {}: {}", legacyStack, e.toString());
            return result;
        }
    }

    private static boolean has(Object aspectList) {
        return aspectList != null && AspectTable.any((Object[]) LegacyAccess.invoke(aspectList, "getAspects"));
    }

    /** An item neither 1.7.10 nor a hosted mod of that time brought. */
    private static boolean modern(Item item) {
        return MODERN.computeIfAbsent(item, i -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(i);
            if (!id.getNamespace().equals("minecraft")) return LegacyApi.versionOfNamespace(id.getNamespace()).filter(THAUMCRAFT_ERA::contains).isEmpty();
            Set<String> old = oldNames;
            if (old == null) oldNames = old = AspectTable.oldNames();
            String legacy = LegacyContentHooks.itemKey(id, LegacyVersion.V1_7_10).map(LegacyContentHooks.LegacyItemKey::legacyName).orElse(id.toString());
            String name = legacy.substring(legacy.indexOf(':') + 1);
            // the smooth blocks carry the double slab's id, but are blocks with a recipe of their own today
            return name.equals("double_stone_slab") || !old.contains(name);
        });
    }

    private static Object toList(Class<?> manager, Map<String, Integer> aspects) {
        Class<?> aspect = beside(manager, "thaumcraft.api.aspects.Aspect");
        Object list = LegacyAccess.newInstance(beside(manager, "thaumcraft.api.aspects.AspectList"));
        aspects.forEach((tag, amount) -> LegacyAccess.invoke(list, "add", LegacyAccess.invokeStatic(aspect, "getAspect", tag), amount));
        return list;
    }

    /** A class of the same Thaumcraft (its packages are moved when Thaumcraft 6 is installed too). */
    private static Class<?> beside(Class<?> manager, String name) {
        String own = manager.getName();
        try {
            return Class.forName(own.substring(0, own.indexOf("thaumcraft.")) + name, true, manager.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One look-up: walks recipes down to items with aspects. Not shared between threads. */
    private static final class Search {
        private final State now;
        private final Class<?> manager;
        private final Set<Item> open = new HashSet<>();
        /** A recipe led back to an item being looked up: what depends on that is not final. */
        private boolean cut;

        Search(State now, Class<?> manager) {
            this.now = now;
            this.manager = manager;
        }

        Map<String, Integer> of(Item item) {
            Map<String, Integer> known = now.known.get(item);
            if (known != null) return known;
            if (open.size() > 100 || !open.add(item)) { // 100: Thaumcraft's own limit
                cut = true;
                return Map.of();
            }
            boolean outer = cut;
            cut = false;
            Map<String, Integer> found = byKind(item);
            if (found.isEmpty()) found = weathered(item);
            if (found.isEmpty()) found = byRecipe(item);
            open.remove(item);
            boolean whole = open.isEmpty() || !cut;
            if (found.isEmpty() && whole) found = byMaterial(item);
            if (whole) now.known.put(item, found);
            cut |= outer;
            return found;
        }

        /** What Thaumcraft says, else what is found here. */
        private Map<String, Integer> valueOf(ItemStack stack) {
            Object list = LegacyAccess.invokeStatic(manager, "extras$getObjectTags", LegacyItems.toLegacy(stack.copyWithCount(1), LegacyVersion.V1_7_10));
            if (!has(list)) return modern(stack.getItem()) ? of(stack.getItem()) : Map.of();
            Map<String, Integer> out = new LinkedHashMap<>();
            for (Object aspect : (Object[]) LegacyAccess.invoke(list, "getAspects")) {
                if (aspect != null) out.put((String) LegacyAccess.invoke(aspect, "getTag"), Mc.callInt(list, "getAmount", aspect));
            }
            return out;
        }

        /** Copper one step further: what it was before, and decay. */
        private Map<String, Integer> weathered(Item item) {
            if (!(item instanceof BlockItem b)) return Map.of();
            Item before = WeatheringCopper.getPrevious(b.getBlock()).map(Block::asItem).orElse(null);
            if (before == null) return Map.of();
            Map<String, Integer> from = valueOf(new ItemStack(before));
            if (from.isEmpty()) return from;
            Map<String, Integer> out = new LinkedHashMap<>(from);
            out.merge("perditio", 1, Integer::sum);
            return out;
        }

        private Map<String, Integer> byRecipe(Item item) {
            List<ModernRecipes.Way> ways = now.recipes().of(item);
            boolean common = ways.stream().anyMatch(ModernRecipes.Way::common);
            Map<String, Integer> best = null;
            for (ModernRecipes.Way way : ways) {
                if (common && !way.common()) continue;
                Map<String, Integer> sum = new LinkedHashMap<>();
                for (Ingredient i : way.ingredients()) first(i).forEach((aspect, n) -> sum.merge(aspect, n, Integer::sum));
                Map<String, Integer> each = AspectTable.perResult(sum, way.count());
                if (AspectTable.better(each, best)) best = each;
            }
            return best == null ? Map.of() : best;
        }

        /** The aspects of the first item an ingredient takes that has any, less what stays behind (an empty bucket). */
        private Map<String, Integer> first(Ingredient ingredient) {
            for (ItemStack option : ingredient.getItems()) {
                Map<String, Integer> value = valueOf(option);
                if (value.isEmpty()) continue;
                if (!option.hasCraftingRemainingItem()) return value;
                Map<String, Integer> left = new LinkedHashMap<>(value);
                valueOf(option.getCraftingRemainingItem()).forEach((aspect, n) -> left.merge(aspect, -n, Integer::sum));
                left.values().removeIf(n -> n <= 0);
                return left;
            }
            return Map.of();
        }
    }

    // ------------------------------------------------------------------ by kind and material

    /** Materials by their common tag, as Thaumcraft lists copper and tin: metal 3 for an ingot, 2 and earth for an ore. */
    private static Map<String, Integer> byKind(Item item) {
        ItemStack stack = new ItemStack(item);
        if (tagged(stack, "ingots")) return Map.of("metallum", 3);
        if (tagged(stack, "nuggets")) return Map.of("metallum", 1);
        if (tagged(stack, "raw_materials")) return Map.of("metallum", 2, "terra", 1);
        if (tagged(stack, "gems")) return Map.of("vitreus", 2);
        if (!tagged(stack, "ores")) return Map.of();
        boolean gem = stack.getTags().map(t -> t.location()).filter(t -> t.getNamespace().equals("c") && t.getPath().startsWith("ores/"))
                .anyMatch(t -> BuiltInRegistries.ITEM.getTag(tag("gems/" + t.getPath().substring(5))).isPresent());
        return Map.of("terra", 1, gem ? "vitreus" : "metallum", 2);
    }

    private static boolean tagged(ItemStack stack, String path) {
        return stack.is(tag(path));
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    /** The last resort: food, or what a block sounds like and is dug with. Unbreakable blocks (commands, barriers) stay without. */
    private static Map<String, Integer> byMaterial(Item item) {
        if (!(item instanceof BlockItem b)) return item.components().has(DataComponents.FOOD) ? Map.of("fames", 1) : Map.of();
        BlockState block = b.getBlock().defaultBlockState();
        if (block.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) < 0) return Map.of();
        SoundType sound = block.getSoundType();
        if (sound == SoundType.GLASS) return Map.of("vitreus", 1);
        if (sound == SoundType.WOOL) return Map.of("pannus", 1);
        if (sound == SoundType.METAL) return Map.of("metallum", 1);
        if (block.is(BlockTags.MINEABLE_WITH_PICKAXE) || block.is(BlockTags.MINEABLE_WITH_SHOVEL)) return Map.of("terra", 1);
        if (block.is(BlockTags.MINEABLE_WITH_AXE)) return Map.of("arbor", 1);
        return block.is(BlockTags.MINEABLE_WITH_HOE) || block.is(BlockTags.SWORD_EFFICIENT) ? Map.of("herba", 1) : Map.of();
    }
}
