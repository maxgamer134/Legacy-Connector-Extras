package org.kylebeep.legacyconnector.extras.chromaticraft;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.kylebeep.legacyconnector.api.LegacyWorlds;
import org.kylebeep.legacyconnector.extras.ports.hooks.Reflect;

/**
 * MOD-SPECIFIC (ChromatiCraft, 1.7.10): a crystal pylon may hold blocks of a tag where its shape asks for crystalline stone or a crystal rune.
 *
 * <p>ChromatiCraft compares each position with one block and metadata, and looks only when its own stone is placed or broken, finding the
 * pylon by following that stone. So its comparison goes through {@link #matches}, and a pylon with tagged blocks is looked at once a second
 * ({@link #tick}). With both tags empty nothing differs from the mod. A pylon of only the mod's own blocks is never switched off here: the
 * world generator switches pylons on without comparing them, so terrain may stand where the shape wants air.
 */
public final class PylonTag {
    public static final TagKey<Block> STONE = tag("chromaticraft_pylon_stone");
    public static final TagKey<Block> RUNE = tag("chromaticraft_pylon_rune");
    private static final String STONE_CLASS = "Reika.ChromatiCraft.Block.BlockPylonStructure";
    private static final String RUNE_CLASS = "Reika.ChromatiCraft.Block.BlockCrystalRune";
    private static final String STRUCTURES = "Reika.ChromatiCraft.Registry.ChromaStructures";
    /** Pylons that held a tagged block when last looked at: one of them losing such a block is looked at again. Server thread only. */
    private static final Collection<Object> TAGGED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private PylonTag() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("legacyconnector_extras", path));
    }

    private static boolean empty(TagKey<Block> tag) {
        return BuiltInRegistries.BLOCK.getTag(tag).map(t -> t.size() == 0).orElse(true);
    }

    /** What a look at a pylon's shape found. */
    private record Look(boolean loaded, boolean whole, boolean own, int tagged) {}

    /** {@code FilledBlockArray.matchInWorld()} for a pylon's shape, with the tags. */
    public static boolean matches(Object shape) {
        if ((Boolean) Reflect.invoke(shape, "matchInWorld", new Class<?>[0])) return true;
        if (empty(STONE) && empty(RUNE)) return false;
        return look(shape).whole;
    }

    /** Head of the pylon's {@code updateEntity}. */
    public static void tick(Object pylon) {
        if (!(level(Reflect.get(pylon, "worldObj")) instanceof ServerLevel level)) return;
        int x = (Integer) Reflect.get(pylon, "xCoord"), z = (Integer) Reflect.get(pylon, "zCoord");
        if (Math.floorMod(level.getGameTime() + x * 7L + z * 13L, 20L) != 0) return;
        boolean had = TAGGED.contains(pylon);
        if (!had && empty(STONE) && empty(RUNE)) return;
        Look look = look(shape(pylon));
        if (!look.loaded) return;
        boolean on = (Boolean) Reflect.invoke(pylon, "hasStructure", new Class<?>[0]);
        if (on && (had || look.tagged > 0) && !look.own) {
            Reflect.invoke(pylon, "invalidateMultiblock", new Class<?>[0]);
        } else if (!on && look.whole && look.tagged > 0) {
            Object shape = shape(pylon);
            Reflect.invoke(pylon, "validateMultiblock", new Class<?>[] {shape.getClass()}, shape);
        }
        if (look.tagged > 0) TAGGED.add(pylon);
        else TAGGED.remove(pylon);
    }

    /** The shape ChromatiCraft wants around this pylon, as its own check asks for it. */
    public static Object shape(Object pylon) {
        Object world = Reflect.get(pylon, "worldObj");
        Object color = Reflect.invoke(pylon, "getColor", new Class<?>[0]);
        Class<?> structures = Reflect.modClass(pylon, STRUCTURES);
        if (structures == null) throw new IllegalStateException("no class " + STRUCTURES);
        Object kind;
        try {
            kind = Reflect.field(structures, "PYLON").get(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        for (Method m : structures.getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (!m.getName().equals("getArray") || p.length != 5 || !p[4].isInstance(color)) continue;
            return Reflect.invoke(kind, "getArray", p, world, Reflect.get(pylon, "xCoord"), Reflect.get(pylon, "yCoord"),
                    Reflect.get(pylon, "zCoord"), color);
        }
        throw new IllegalStateException("no ChromaStructures.getArray for a colour");
    }

    /**
     * Every position of the shape: {@code whole} when each holds what the mod wants or a tagged block, {@code own} the same for the stone and
     * rune positions alone, {@code tagged} how many hold a tagged block instead of the mod's.
     */
    private static Look look(Object shape) {
        Object world = Reflect.get(shape, "world");
        Level level = level(world);
        if (level == null) return new Look(false, false, false, 0);
        boolean whole = true, own = true;
        int tagged = 0;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) Reflect.get(shape, "data")).entrySet()) {
            Object at = e.getKey();
            BlockPos pos = new BlockPos((Integer) Reflect.get(at, "xCoord"), (Integer) Reflect.get(at, "yCoord"), (Integer) Reflect.get(at, "zCoord"));
            if (!level.isLoaded(pos)) return new Look(false, false, false, 0);
            TagKey<Block> tag = tagFor(e.getValue());
            if (asTheMod(e.getValue(), world, pos)) continue;
            if (tag != null && level.getBlockState(pos).is(tag)) {
                tagged++;
                continue;
            }
            whole = false;
            if (tag != null) own = false;
        }
        return new Look(true, whole, own, tagged);
    }

    /** The tag that may stand in for what the shape wants, or null (air, the pylon itself). */
    private static TagKey<Block> tagFor(Object check) {
        if (!check.getClass().getSimpleName().equals("BlockKey")) return null;
        Object block = Reflect.get(check, "blockID");
        if (block == null) return null;
        return switch (block.getClass().getName()) {
            case STONE_CLASS -> STONE;
            case RUNE_CLASS -> RUNE;
            default -> null;
        };
    }

    private static boolean asTheMod(Object check, Object world, BlockPos pos) {
        for (Method m : check.getClass().getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (!m.getName().equals("matchInWorld") || p.length != 4 || !p[0].isInstance(world)) continue;
            return (Boolean) Reflect.invoke(check, "matchInWorld", p, world, pos.getX(), pos.getY(), pos.getZ());
        }
        throw new IllegalStateException("no matchInWorld in " + check.getClass().getName());
    }

    private static Level level(Object world) {
        return world == null ? null : LegacyWorlds.fromLegacy(world);
    }
}
