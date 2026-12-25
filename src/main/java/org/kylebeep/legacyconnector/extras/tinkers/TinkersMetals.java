/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tinkers/TinkersMetals1710, sending its messages through
 * Legacy Connector's addon API 0.4 (LegacyImc) instead of the shim's FMLInterModComms.
 */
package org.kylebeep.legacyconnector.extras.tinkers;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.CRC32;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.api.LegacyContentHooks;
import org.kylebeep.legacyconnector.api.LegacyFluids;
import org.kylebeep.legacyconnector.api.LegacyImc;
import org.kylebeep.legacyconnector.api.LegacyItems;
import org.kylebeep.legacyconnector.api.LegacyOreDictionary;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.kylebeep.legacyconnector.extras.catalog.LegacyMetals;
import org.kylebeep.legacyconnector.extras.catalog.MetalCatalog;
import org.kylebeep.legacyconnector.extras.catalog.MetalCatalog.Metal;
import org.kylebeep.legacyconnector.extras.pack.MemoryPack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The work of {@link TinkersMetalsFeature}: Tinkers' Construct 1.7.10 tool materials for other mods' metals and gems. Every tool-worthy metal or gem of the pack that Tinkers has no material
 * for ({@link MetalCatalog}: legacy ore dictionary ingots and gems, modern {@code x_ingot}/{@code x_gem} items) becomes a Tinkers material through
 * Tinkers' own IMC API, as a 1.7.10 add-on adds one: {@code addMaterial} (stats from the metal's tool tier on Tinkers' scale, its colour, which Tinkers
 * uses to tint its part textures), {@code addPartBuilderMaterial} for each of its items (one ingot or gem is one material unit), and where a molten
 * fluid of that metal exists, {@code addPartCastingMaterial} and the ingot's {@code addSmelteryMelting}. Material ids are stable per name (a hash in
 * 1000-9999, probing past taken ids), so tools keep their material when other mods are added. Off by default: Tinkers keeps its own materials.
 */
final class TinkersMetals {
    private TinkersMetals() {}

    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/TinkersMetals");
    static final String TINKERS = "TConstruct";
    private static final LegacyVersion V = LegacyVersion.V1_7_10;

    /** The materials sent: lang key -> shown name (for the resource pack's names). */
    private static final Map<String, String> SENT = new ConcurrentHashMap<>();

    static void send(LegacyImc imc) {
        Class<?> registry = LegacyMetals.tinkers("tconstruct.library.TConstructRegistry");
        Class<?> smeltery = LegacyMetals.tinkers("tconstruct.library.crafting.Smeltery");
        if (registry == null) return;
        Set<Integer> usedIds = new HashSet<>();
        Set<String> usedNames = new HashSet<>();
        Set<Item> usedItems = new HashSet<>();
        try {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) LegacyAccess.getStatic(registry, "toolMaterials")).entrySet()) {
                usedIds.add(((Number) e.getKey()).intValue());
                usedNames.add(key(String.valueOf(LegacyAccess.getField(e.getValue(), "materialName"))));
            }
            for (Set<Item> items : LegacyMetals.tinkersItems().values()) usedItems.addAll(items);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not read Tinkers' Construct's materials", e);
            return;
        }
        List<String> added = new ArrayList<>();
        for (Metal m : MetalCatalog.collect(false).values()) {
            if (usedNames.contains(key(m.name)) || !MetalCatalog.toolWorthy(m)) continue;
            m.items.removeIf(usedItems::contains);
            if (m.items.isEmpty()) continue;
            int id = id(m.name, usedIds);
            MetalCatalog.Stats s = m.stats;
            String name = MetalCatalog.title(m.name);
            String langKey = "material." + m.name;
            CompoundTag material = new CompoundTag();
            material.putInt("Id", id);
            material.putString("Name", name);
            material.putInt("HarvestLevel", s.harvestLevel());
            material.putInt("Durability", Math.max(1, s.uses()));
            // Tinkers' own scale: mining speed in hundredths (iron 600), the head's attack bonus (iron 2)
            material.putInt("MiningSpeed", Math.max(100, Math.round(s.speed() * 100.0F)));
            material.putInt("Attack", Math.max(0, Math.round(s.damage())));
            material.putFloat("HandleModifier", m.gem ? 1.0F : 1.2F);
            material.putInt("Reinforced", Math.max(0, s.harvestLevel() - 2));
            material.putString("Style", "");
            material.putInt("Color", MetalCatalog.color(m) & 0xFFFFFF);
            // part names read "material.<key>": a 1.7.10 add-on ships them in its lang file, Extras in its resource pack
            material.putString("localizationString", langKey);
            if (!imc.send(TINKERS, "addMaterial", material)) return; // Tinkers takes no messages (failed, or the phase is over)
            usedIds.add(id);
            SENT.put(langKey, name);

            String molten = molten(m.name);
            boolean first = true;
            for (Item item : m.items) {
                CompoundTag stack = legacyStackTag(new ItemStack(item));
                if (stack == null) continue;
                CompoundTag part = new CompoundTag();
                part.putInt("MaterialId", id);
                part.put("Item", stack);
                part.putInt("Value", 2);
                imc.send(TINKERS, "addPartBuilderMaterial", part);
                if (molten != null && first) melting(imc, smeltery, m, new ItemStack(item), stack, molten, s);
                first = false;
            }
            if (molten != null) {
                CompoundTag casting = new CompoundTag();
                casting.putInt("MaterialId", id);
                casting.putString("FluidName", molten);
                casting.putInt("Amount", 144);
                imc.send(TINKERS, "addPartCastingMaterial", casting);
            }
            added.add(name + " #" + id + " (" + s.source() + (molten != null ? ", cast from " + molten : "") + ")");
        }
        if (!added.isEmpty()) LOG.info("Adding {} Tinkers' Construct materials for other mods' metals and gems: {}", added.size(), added);
    }

    /** The names of the sent materials, in a client resource pack (offered again on every pack reload, so they follow the materials sent). */
    static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        event.addRepositorySource(consumer -> {
            if (SENT.isEmpty()) return;
            JsonObject lang = new JsonObject();
            for (var e : SENT.entrySet()) {
                lang.addProperty(e.getKey(), e.getValue());
                lang.addProperty(e.getKey() + ".display", e.getValue());
            }
            MemoryPack pack = new MemoryPack("legacyconnector_extras_tinkers_lang", "Legacy Connector Extras: Tinkers' Construct material names", PackType.CLIENT_RESOURCES);
            pack.put("assets/legacyconnector_extras/lang/en_us.json", new Gson().toJson(lang).getBytes(StandardCharsets.UTF_8));
            consumer.accept(pack.toPack());
        });
    }

    /** The 1.7.10 NBT of a stack ({@code ItemStack.writeToNBT}: numeric id, count, damage); null when the item has no legacy id. */
    static CompoundTag legacyStackTag(ItemStack modern) {
        try {
            Object legacy = LegacyItems.toLegacy(modern.copyWithCount(1), V);
            if (legacy == null) return null;
            var id = LegacyContentHooks.numericItemId(legacy, V);
            if (id.isEmpty()) return null;
            int damage = LegacyContentHooks.itemKey(modern, V).map(LegacyContentHooks.LegacyItemKey::damage).orElse(0);
            CompoundTag tag = new CompoundTag();
            tag.putShort("id", (short) id.getAsInt());
            tag.putByte("Count", (byte) 1);
            tag.putShort("Damage", (short) damage);
            return tag;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The ingot melts into the metal's fluid when nothing melts it yet (shown in the smeltery as the metal's storage block). */
    private static void melting(LegacyImc imc, Class<?> smeltery, Metal m, ItemStack ingot, CompoundTag ingotTag, String molten, MetalCatalog.Stats s) {
        if (smeltery == null) return;
        try {
            if (LegacyAccess.invokeStatic(smeltery, "getSmelteryResult", LegacyItems.toLegacy(ingot, V)) != null) return;
        } catch (RuntimeException | LinkageError e) {
            return;
        }
        CompoundTag block = storageBlock(m.name);
        if (block == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putString("FluidName", molten);
        tag.putInt("Amount", 144);
        tag.putInt("Temperature", 400 + 100 * s.harvestLevel());
        tag.put("Item", ingotTag);
        tag.put("Block", block);
        imc.send(TINKERS, "addSmelteryMelting", tag);
    }

    /** The metal's storage block ({@code blockTin}, a modern {@code tin_block}) as 1.7.10 NBT. */
    private static CompoundTag storageBlock(String name) {
        try {
            for (ItemStack s : LegacyOreDictionary.stacks("block" + Character.toUpperCase(name.charAt(0)) + camel(name.substring(1)), V)) {
                if (s.getItem() instanceof BlockItem) {
                    CompoundTag tag = legacyStackTag(s);
                    if (tag != null) return tag;
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // look among modern blocks
        }
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            if (!id.getPath().equals(name + "_block") && !id.getPath().equals("block_of_" + name)) continue;
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item instanceof BlockItem) {
                CompoundTag tag = legacyStackTag(new ItemStack(item));
                if (tag != null) return tag;
            }
        }
        return null;
    }

    /**
     * The legacy name of a molten fluid of the metal ({@code tin.molten}, {@code molten_tin}...): the modern fluids are searched by those names
     * (any namespace, punctuation ignored) and the match's 1.7.10 fluid gives the name Tinkers looks up.
     */
    static String molten(String name) {
        String plain = name.replace("_", "");
        Set<String> wanted = Set.of(plain + "molten", "molten" + plain);
        for (ResourceLocation id : BuiltInRegistries.FLUID.keySet()) {
            if (!wanted.contains(id.getPath().replaceAll("[^a-z0-9]", ""))) continue;
            Fluid fluid = BuiltInRegistries.FLUID.get(id);
            if (fluid == Fluids.EMPTY) continue;
            try {
                Optional<Object> legacy = LegacyFluids.legacyFluid(fluid, V);
                if (legacy.isPresent()) return String.valueOf(LegacyAccess.invoke(legacy.get(), "getName"));
            } catch (RuntimeException | LinkageError ignored) {
                // next fluid
            }
        }
        return null;
    }

    /** A stable id for a material name: hashed into 1000-9999, probing past taken ids. */
    static int id(String name, Set<Integer> used) {
        CRC32 crc = new CRC32();
        crc.update(name.getBytes(StandardCharsets.UTF_8));
        int id = 1000 + (int) (crc.getValue() % 9000);
        while (used.contains(id)) id = id >= 9999 ? 1000 : id + 1;
        return id;
    }

    static String key(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    static String camel(String snake) {
        StringBuilder sb = new StringBuilder();
        boolean up = false;
        for (char c : snake.toCharArray()) {
            if (c == '_') {
                up = true;
                continue;
            }
            sb.append(up ? Character.toUpperCase(c) : c);
            up = false;
        }
        return sb.toString();
    }
}
