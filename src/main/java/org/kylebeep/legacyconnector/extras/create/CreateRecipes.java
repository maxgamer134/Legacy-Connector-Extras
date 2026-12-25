/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/create/CreateCrushing and CreateAlloying, on modern
 * stacks, the addon API's ore dictionary view (API 0.4) and an Extras data pack instead of the core's generated pack.
 */
package org.kylebeep.legacyconnector.extras.create;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import org.kylebeep.legacyconnector.api.LegacyItems;
import org.kylebeep.legacyconnector.api.LegacyOreDictionary;
import org.kylebeep.legacyconnector.extras.machines.Alloying;
import org.kylebeep.legacyconnector.extras.machines.Crushing;
import org.kylebeep.legacyconnector.extras.machines.OwnItems;
import org.kylebeep.legacyconnector.extras.pack.MemoryPack;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** The recipes of {@link CreateMachineRecipesFeature}: {@code create:crushing} and heated {@code create:mixing} JSON from the machine hub. */
final class CreateRecipes {
    private static final Pattern ITEM = Pattern.compile("\"item\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern ID = Pattern.compile("\"(?:id|item)\"\\s*:\\s*\"([^\"]+)\"");

    private CreateRecipes() {}

    /** Writes every crushing and alloy recipe Create has none of into the pack; returns how many. */
    static int write(MemoryPack pack) {
        int n = 0;
        Set<String> taken = existing(false);
        for (Crushing.Recipe r : Crushing.all()) {
            String json = crushing(r, taken);
            if (json == null) continue;
            put(pack, "crushing", id(r.input()), json);
            n++;
        }
        Set<String> made = existing(true);
        for (Alloying.Alloy a : Alloying.all()) {
            String result = id(a.output());
            if (result == null || made.contains(result)) continue;
            String json = mixing(a, result);
            if (json == null) continue;
            made.add(result);
            put(pack, "mixing", result, json);
            n++;
        }
        if (n > 0) LoggerFactory.getLogger("LegacyConnectorExtras/Create").info("{} recipe(s) of legacy machines added to Create", n);
        return n;
    }

    /**
     * A crushing: an ore Create has a crushed ore of crushes like Create's own ores (crushed ore, 75 % another, 75 % an experience nugget); other
     * ores are not Create's to process ({@link OwnItems#isOre}); anything else gives the input's own mod's items where it has them.
     */
    static String crushing(Crushing.Recipe r, Set<String> taken) {
        String in = id(r.input());
        if (in == null || taken.contains(in)) return null;
        StringBuilder json;
        String crushed = crushedOre(r.input());
        if (crushed != null) {
            json = new StringBuilder("{\"type\":\"create:crushing\",\"ingredients\":[{\"item\":\"").append(in)
                    .append("\"}],\"processing_time\":250,\"results\":[").append(result(crushed, 1, 1f)).append(',')
                    .append(result(crushed, 1, 0.75f)).append(',').append(result("create:experience_nugget", 1, 0.75f));
        } else {
            if (OwnItems.isOre(r.input())) return null;
            String home = OwnItems.owner(r.input());
            ItemStack output = OwnItems.fit(r.output(), home);
            String main = id(output);
            if (main == null) return null;
            json = new StringBuilder("{\"type\":\"create:crushing\",\"ingredients\":[{\"item\":\"").append(in)
                    .append("\"}],\"processing_time\":").append(output.getCount() > 1 ? 250 : 150).append(",\"results\":[")
                    .append(result(main, output.getCount(), 1f));
            ItemStack secondary = OwnItems.fit(r.secondary(), home);
            String second = id(secondary);
            if (second != null && r.chance() > 0) json.append(',').append(result(second, secondary.getCount(), r.chance() / 100f));
        }
        taken.add(in);
        return json.append("]}").toString();
    }

    /** A heated mixing (as Create's own brass); inputs with an ingot or dust ore dictionary name use its common tag. */
    static String mixing(Alloying.Alloy a, String result) {
        StringBuilder ingredients = new StringBuilder();
        for (ItemStack in : a.inputs()) {
            String ingredient = ingredient(in);
            if (ingredient == null) return null;
            for (int i = 0; i < Math.max(1, in.getCount()); i++) {
                if (ingredients.length() > 0) ingredients.append(',');
                ingredients.append(ingredient);
            }
        }
        int count = Math.max(1, a.output().getCount());
        return "{\"type\":\"create:mixing\",\"heat_requirement\":\"heated\",\"ingredients\":[" + ingredients + "],\"results\":[{\"id\":\""
                + result + "\"" + (count > 1 ? ",\"count\":" + count : "") + "}]}";
    }

    /**
     * {@code c:ingots/<metal>} or {@code c:dusts/<metal>} for an {@code ingot<Metal>} / {@code dust<Metal>} entry, when Legacy Connector maps
     * that tag back to the same ore name (its ore dictionary and tag bridge agree), else the item.
     */
    private static String ingredient(ItemStack in) {
        try {
            for (String name : LegacyOreDictionary.namesOf(in)) {
                String folder = name.startsWith("ingot") ? "ingots" : name.startsWith("dust") ? "dusts" : null;
                if (folder == null) continue;
                String rest = name.substring(folder.equals("ingots") ? 5 : 4);
                if (rest.isEmpty() || !Character.isUpperCase(rest.charAt(0))) continue;
                String metal = rest.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
                ResourceLocation tag = ResourceLocation.tryBuild("c", folder + "/" + metal);
                if (tag != null && name.equals(LegacyItems.oreName(TagKey.create(Registries.ITEM, tag)).orElse(null))) {
                    return "{\"tag\":\"" + tag + "\"}";
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // fall back to the item
        }
        String item = id(in);
        return item == null ? null : "{\"item\":\"" + item + "\"}";
    }

    /** {@code create:crushed_raw_<metal>} when the stack is an {@code ore<Metal>} and Create (or an add-on) has that crushed ore. */
    private static String crushedOre(ItemStack s) {
        try {
            for (String name : LegacyOreDictionary.namesOf(s)) {
                if (!name.startsWith("ore") || name.length() <= 3 || !Character.isUpperCase(name.charAt(3))) continue;
                String metal = name.substring(3).replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
                ResourceLocation crushed = ResourceLocation.tryBuild("create", "crushed_raw_" + metal);
                if (crushed != null && BuiltInRegistries.ITEM.containsKey(crushed)) return crushed.toString();
            }
        } catch (RuntimeException | LinkageError e) {
            // no ore dictionary entry
        }
        return null;
    }

    static String result(String id, int count, float chance) {
        return "{\"id\":\"" + id + "\"" + (count > 1 ? ",\"count\":" + count : "") + (chance < 1f ? ",\"chance\":" + chance : "") + "}";
    }

    /** The item id of a stack, or null when it has no item of its own (empty, or a component-only subtype). */
    private static String id(ItemStack s) {
        if (s == null || s.isEmpty() || !s.getComponentsPatch().isEmpty()) return null;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(s.getItem());
        return key.equals(BuiltInRegistries.ITEM.getDefaultKey()) ? null : key.toString();
    }

    private static void put(MemoryPack pack, String kind, String id, String json) {
        String path = id.replace(':', '/').toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        pack.put("data/legacyconnector_extras/recipe/" + kind + "/" + path + ".json", json.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * What the mod files' own recipes already cover: the item inputs of every crushing and milling recipe, or (mixing) the items named after
     * {@code "results"} (ingredients too sometimes: a near miss only skips one alloy).
     */
    private static Set<String> existing(boolean mixing) {
        Set<String> out = new HashSet<>();
        for (var info : ModList.get().getModFiles()) {
            try {
                Path data = info.getFile().findResource("data");
                if (data == null || !Files.isDirectory(data)) continue;
                try (var walk = Files.walk(data, 8)) {
                    walk.filter(f -> {
                        String p = f.toString().replace('\\', '/');
                        if (!p.endsWith(".json")) return false;
                        return mixing ? p.contains("/recipe/mixing/") || p.contains("/recipes/mixing/")
                                : p.contains("/recipe/crushing/") || p.contains("/recipe/milling/") || p.contains("/recipes/crushing/")
                                        || p.contains("/recipes/milling/");
                    }).forEach(f -> {
                        try {
                            String text = Files.readString(f);
                            if (mixing) {
                                int results = text.indexOf("\"results\"");
                                if (results < 0) return;
                                text = text.substring(results);
                            }
                            Matcher m = (mixing ? ID : ITEM).matcher(text);
                            while (m.find()) out.add(m.group(1));
                        } catch (java.io.IOException | RuntimeException ignored) {
                            // unreadable file
                        }
                    });
                }
            } catch (java.io.IOException | RuntimeException ignored) {
                // a mod file that cannot be listed
            }
        }
        return out;
    }
}
