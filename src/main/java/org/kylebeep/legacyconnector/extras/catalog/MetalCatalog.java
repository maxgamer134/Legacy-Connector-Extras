package org.kylebeep.legacyconnector.extras.catalog;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The metals and gems the mods of a pack bring: modern items named {@code x_ingot}, {@code ingot_x}, {@code x_gem}, {@code gem_x}, and (with Legacy
 * Connector's API 0.4, {@link LegacyMetals}) the legacy ore dictionary names {@code ingotX} / {@code gemX} and Tinkers' Construct 1.7.10 materials;
 * each metal holds every mod's item of that name (minecraft's own left out), with stats from a legacy tool material, the tier of a tool of that
 * metal or a Tinkers material, and a colour from its texture.
 *
 * <p>Based on {@code MetalCatalog} of maxgamer134's Legacy Connector fork (MIT), adapted to the public addon API: the original read the legacy ore
 * dictionary, tool materials and Tinkers' materials through the shim; here they come through {@code LegacyOreDictionary}, {@code LegacyToolMaterials}
 * and Tinkers' own registry by name. Not carried over: Tinkers' Construct 1.12.2 materials (the fork read them through its own loader relocation).
 */
public final class MetalCatalog {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/MetalCatalog");
    private static final Pattern SUFFIX = Pattern.compile("^([a-z][a-z0-9]*(?:_[a-z0-9]+)*?)_(ingot|gem)$");
    private static final Pattern PREFIX = Pattern.compile("^(ingot|gem)_([a-z][a-z0-9]*(?:_[a-z0-9]+)*)$");
    private static final Pattern VALID = Pattern.compile("^[a-z][a-z0-9_]{1,31}$");
    /** Lowest durability a material needs to be offered as a tool material (iron's 250 uses). */
    public static final int MIN_TOOL_USES = 250;
    /** Above this, a material's uses mean "never wears out", not a durability. */
    static final int UNBREAKABLE_USES = 100_000;

    private MetalCatalog() {}

    /** A tool tier: durability, mining speed, attack bonus, enchantability, harvest level name (wood, gold, stone, iron, diamond, netherite). */
    public record Stats(int uses, float speed, float damage, int enchantability, String level, String source) {
        /** 0 wood/gold, 1 stone, 2 iron, 3 diamond, 4 netherite. */
        public int harvestLevel() {
            return switch (level) {
                case "stone" -> 1;
                case "iron" -> 2;
                case "diamond" -> 3;
                case "netherite" -> 4;
                default -> 0;
            };
        }
    }

    public static final class Metal {
        public final String name;
        public boolean gem;
        /** What the items are: "ingot", "gem", or "other" (wood, slime, paper: Tinkers' non-metal materials). */
        public String kind = "other";
        public final Set<Item> items = new LinkedHashSet<>();
        /** Textures legacy items name for themselves (1.7.10 icons), read when the item has no model of its own. */
        final List<java.util.function.Supplier<byte[]>> legacyIcons = new java.util.ArrayList<>();
        public Stats stats;
        public Integer color;
        /** Traits the source mod gives the material (Tinkers: reinforced levels, stonebound (negative: jagged), ability name, source), by name. */
        public final Map<String, String> traits = new java.util.LinkedHashMap<>();

        Metal(String name, boolean gem) {
            this.name = name;
            this.gem = gem;
        }

        /** A material outside the catalog's own search (a hand-listed hide, rod, wood or gem): items and stats are set by the caller. */
        public static Metal of(String name, boolean gem) {
            return new Metal(name, gem);
        }
    }

    /** Every metal and gem found now, Tinkers' materials left out (name -> metal, sorted). */
    public static Map<String, Metal> collect() {
        return collect(false);
    }

    /**
     * Every metal and gem found now (a fresh map, name -> metal, sorted). {@code tinkers}: include Tinkers' Construct 1.7.10's materials (they
     * come first and keep their own stats). The legacy sources need Legacy Connector's API 0.4; with an older one only modern items are found.
     */
    public static Map<String, Metal> collect(boolean tinkers) {
        Map<String, Metal> found = new TreeMap<>();
        boolean legacy = legacy();
        try {
            if (legacy && tinkers) LegacyMetals.fromTinkers(found);
            if (legacy) LegacyMetals.fromOreDictionary(found);
            fromRegistry(found);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not collect the pack's metals", e);
        }
        Map<String, Metal> out = new TreeMap<>();
        for (Metal m : found.values()) {
            m.items.removeIf(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("minecraft"));
            if (m.items.isEmpty()) continue;
            if (m.stats == null) m.stats = stats(m, legacy);
            m.kind = legacy ? LegacyMetals.kind(m) : m.gem ? "gem" : "ingot";
            if (!m.kind.equals("other")) m.gem = m.kind.equals("gem");
            out.put(m.name, m);
        }
        return out;
    }

    /**
     * Whether the metal is worth a tool material of its own: an ingot or gem with real tool stats (a legacy tool material, a modern tier or a
     * Tinkers material, not the defaults guessed for a plain ingot) of at least iron's durability.
     */
    public static boolean toolWorthy(Metal m) {
        return m.stats != null && !m.kind.equals("other") && !m.stats.source().startsWith("default") && m.stats.uses() >= MIN_TOOL_USES;
    }

    /** The metal of that name in {@code found}, created when absent; null when the name is invalid or names a metal of the other kind (gem/ingot). */
    public static Metal metal(Map<String, Metal> found, String name, boolean gem) {
        if (!VALID.matcher(name).matches()) return null;
        Metal m = found.get(name);
        if (m == null) found.put(name, m = new Metal(name, gem));
        return m.gem == gem ? m : null;
    }

    private static void fromRegistry(Map<String, Metal> found) {
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals("minecraft")) continue;
            String path = id.getPath();
            String name;
            boolean gem;
            Matcher s = SUFFIX.matcher(path);
            Matcher p = PREFIX.matcher(path);
            if (s.matches()) {
                name = s.group(1);
                gem = s.group(2).equals("gem");
            } else if (p.matches()) {
                name = p.group(2);
                gem = p.group(1).equals("gem");
            } else continue;
            if (name.startsWith("raw_") || name.contains("nugget") || name.contains("block") || name.contains("dust")) continue;
            Metal m = metal(found, name, gem);
            if (m != null) m.items.add(item);
        }
    }

    // ------------------------------------------------------------------ stats

    static Stats stats(Metal m, boolean legacy) {
        Stats tool = legacy ? LegacyMetals.toolMaterial(m) : null;
        if (tool != null) return tool;
        Stats modern = modernTier(m);
        if (modern != null) return modern;
        return m.gem ? new Stats(800, 7.0F, 2.0F, 12, "iron", "default gem") : new Stats(180, 5.0F, 1.0F, 13, "iron", "default metal");
    }

    /** The uses a generated material gets: its own, or twice the vanilla durability of its tier when its tier says "never wears out". */
    static int uses(int uses, String level) {
        if (uses <= UNBREAKABLE_USES) return uses;
        int tier = switch (level) {
            case "wood", "gold" -> 59;
            case "stone" -> 131;
            case "iron" -> 250;
            case "diamond" -> 1561;
            default -> 2031;
        };
        return tier * 2;
    }

    /** The tier of a modern tool made of the metal: {@code <metal>_pickaxe} first, then the other tools. */
    static Stats modernTier(Metal m) {
        List<String> paths = List.of(m.name + "_pickaxe", "pickaxe_" + m.name, m.name + "_sword", "sword_" + m.name, m.name + "_axe", m.name + "_shovel");
        Set<String> namespaces = new LinkedHashSet<>();
        for (Item i : m.items) namespaces.add(BuiltInRegistries.ITEM.getKey(i).getNamespace());
        for (String path : paths) {
            for (String ns : namespaces) {
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ns, path));
                if (item instanceof TieredItem tiered) return modern(tiered.getTier(), "tier of " + ns + ":" + path);
            }
        }
        Set<String> wanted = new HashSet<>(paths);
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof TieredItem tiered && wanted.contains(BuiltInRegistries.ITEM.getKey(item).getPath())) {
                return modern(tiered.getTier(), "tier of " + BuiltInRegistries.ITEM.getKey(item));
            }
        }
        return null;
    }

    static Stats modern(Tier tier, String source) {
        String tag = tier.getIncorrectBlocksForDrops().location().getPath();
        String level;
        if (tag.contains("wooden")) level = "wood";
        else if (tag.contains("gold")) level = "gold";
        else if (tag.contains("stone")) level = "stone";
        else if (tag.contains("iron")) level = "iron";
        else if (tag.contains("diamond")) level = "diamond";
        else if (tag.contains("netherite")) level = "netherite";
        else level = tier.getUses() >= 2000 ? "netherite" : tier.getUses() >= 1000 ? "diamond" : tier.getUses() >= 200 ? "iron" : "stone";
        return new Stats(uses(tier.getUses(), level), tier.getSpeed(), tier.getAttackDamageBonus(), tier.getEnchantmentValue(), level, source + unbreakableNote(tier.getUses()));
    }

    /** Marks a source whose own uses were "unbreakable" (Tetra gives such a material the Unbreaking trait). */
    static String unbreakableNote(int uses) {
        return uses > UNBREAKABLE_USES ? ", unbreakable" : "";
    }

    /** 1.7.10's harvest level as a tier name (0 wood, 1 stone, 2 iron, 3 diamond, 4 and up netherite). */
    static String level(int harvest) {
        return harvest <= 0 ? "wood" : harvest == 1 ? "stone" : harvest == 2 ? "iron" : harvest == 3 ? "diamond" : "netherite";
    }

    // ------------------------------------------------------------------ colour

    /** The metal's colour: the average of its first item's texture (layer0 of the item model), else a grey derived from the name. Cached. */
    public static int color(Metal m) {
        if (m.color != null) return m.color;
        for (Item item : m.items) {
            try {
                String texture = layer0(BuiltInRegistries.ITEM.getKey(item));
                if (texture == null) continue;
                ResourceLocation tex = ResourceLocation.parse(texture);
                byte[] png = read("assets/" + tex.getNamespace() + "/textures/" + tex.getPath() + ".png");
                Integer avg = png == null ? null : average(png);
                if (avg != null) return m.color = avg;
            } catch (RuntimeException | LinkageError ignored) {
                // next item
            }
        }
        for (var icon : m.legacyIcons) {
            try {
                byte[] png = icon.get();
                Integer avg = png == null ? null : average(png);
                if (avg != null) return m.color = avg;
            } catch (RuntimeException | LinkageError ignored) {
                // next icon
            }
        }
        int h = m.name.hashCode();
        int base = 0x90 + (h & 0x3F);
        return m.color = (base << 16) | ((base - ((h >> 6) & 0x1F)) << 8) | (base - ((h >> 11) & 0x2F));
    }

    static String layer0(ResourceLocation id) {
        String model = id.getNamespace() + ":item/" + id.getPath();
        for (int depth = 0; depth < 4 && model != null; depth++) {
            ResourceLocation rl = ResourceLocation.parse(model);
            byte[] json = read("assets/" + rl.getNamespace() + "/models/" + rl.getPath() + ".json");
            if (json == null) return null;
            JsonObject o = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
            if (o.has("textures") && o.getAsJsonObject("textures").has("layer0")) return o.getAsJsonObject("textures").get("layer0").getAsString();
            model = o.has("parent") ? o.get("parent").getAsString() : null;
            if (model != null && !model.contains(":")) model = "minecraft:" + model;
        }
        return null;
    }

    /**
     * A file of any installed mod (assets are read from the mod files, so this works on a dedicated server too); for an asset of a hosted
     * legacy mod ({@code assets/<its id>/...}), its own jar through its class loader.
     */
    static byte[] read(String path) {
        for (var info : ModList.get().getModFiles()) {
            try {
                Path p = info.getFile().findResource(path);
                if (p != null && Files.isRegularFile(p)) return Files.readAllBytes(p);
            } catch (RuntimeException | java.io.IOException ignored) {
                // not in this file
            }
        }
        return legacy() ? LegacyMetals.readLegacy(path) : null;
    }

    /** Whether the legacy sources can be read (Legacy Connector's API 0.4); false, never an error, with an older one. */
    static boolean legacy() {
        try {
            return LegacyMetals.available();
        } catch (LinkageError e) {
            return false;
        }
    }

    static Integer average(byte[] png) {
        try (InputStream in = new ByteArrayInputStream(png)) {
            BufferedImage img = javax.imageio.ImageIO.read(in);
            if (img == null) return null;
            long r = 0, g = 0, b = 0, n = 0;
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    int argb = img.getRGB(x, y);
                    if ((argb >>> 24) < 128) continue;
                    r += (argb >> 16) & 0xFF;
                    g += (argb >> 8) & 0xFF;
                    b += argb & 0xFF;
                    n++;
                }
            }
            if (n == 0) return null;
            int ar = (int) (r / n), ag = (int) (g / n), ab = (int) (b / n);
            // Tetra's metal textures are light grey before the tint: lift dark averages so the part keeps its shading
            int max = Math.max(ar, Math.max(ag, ab));
            if (max > 0 && max < 0xB0) {
                float k = 0xB0 / (float) max;
                ar = Math.min(255, Math.round(ar * k));
                ag = Math.min(255, Math.round(ag * k));
                ab = Math.min(255, Math.round(ab * k));
            }
            return (ar << 16) | (ag << 8) | ab;
        } catch (java.io.IOException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static String title(String snake) {
        StringBuilder sb = new StringBuilder();
        for (String w : snake.split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }
}
