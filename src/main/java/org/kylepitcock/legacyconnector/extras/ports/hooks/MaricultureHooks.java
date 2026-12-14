/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/MaricultureHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC: runtime side of the Mariculture fixes ({@code loader/.../compat/ports/MaricultureFixes}). Legacy objects are {@code Object}s,
 * reached through the public addon API ({@link Mc}).
 */
public final class MaricultureHooks {
    private MaricultureHooks() {}

    private static final Mc MC = Mc.V1_7_10;

    /** The 1.7.10 classes and blocks these hooks use (looked up once, when a hook first needs them). */
    private static final class Legacy {
        static final Class<?> STACK = MC.cls("net.minecraft.item.ItemStack");
        static final Class<?> ITEM = MC.cls("net.minecraft.item.Item");
        static final Class<?> BLOCK = MC.cls("net.minecraft.block.Block");
        static final Class<?> WORLD = MC.cls("net.minecraft.world.World");
        static final Class<?> TILE = MC.cls("net.minecraft.tileentity.TileEntity");
        static final Class<?> ANIMAL = MC.cls("net.minecraft.entity.passive.EntityAnimal");
    }

    /** {@code Blocks.<name>}. */
    private static Object block(String name) {
        return MC.stat("net.minecraft.init.Blocks", name);
    }

    private static Object getBlock(Object world, int x, int y, int z) {
        return Mc.call(world, "getBlock", x, y, z);
    }

    private static int getMeta(Object world, int x, int y, int z) {
        return Mc.callInt(world, "getBlockMetadata", x, y, z);
    }

    // ------------------------------------------------------------------ items and players

    /** One item of {@code stack} (the oyster took a copy of the whole held stack while the player lost one). */
    public static Object copyOne(Object stack) {
        if (stack == null) return null;
        Object one = Mc.call(stack, "copy");
        Mc.setCount(one, 1);
        return one;
    }

    /** Uses one item of the stack the player holds, unless in creative mode. */
    public static void useOne(Object player, Object stack) {
        if (stack == null || player != null && Mc.creative(player)) return;
        Mc.setCount(stack, Mc.count(stack) - 1);
    }

    /** ItemBottle.onEaten: the drink's own empty bottle (the heat-resistant bottle came back as a glass bottle). */
    public static Object emptyBottle(Object bottle, Object drunk) {
        Object back = Legacy.ITEM.isInstance(bottle) && drunk != null ? Mc.call(bottle, "getContainerItem", drunk) : null;
        return back != null ? back : MC.make("net.minecraft.item.ItemStack", MC.stat("net.minecraft.init.Items", "glass_bottle"));
    }

    /** Missing icons of the 1.7.10 jar: walleye, pike and stickleback use the cod's art, the aquascum upgrade the filter's. */
    public static String icon(String name) {
        if (name == null) return null;
        return switch (name) {
            case "mariculture:fish/walleye", "mariculture:fish/pike", "mariculture:fish/stickleback" -> "mariculture:fish/cod";
            case "mariculture:upgrades/aquascum" -> "mariculture:upgrades/filter";
            default -> name;
        };
    }

    /** The slots of a tile, 0 to {@code size - 1} (the fish tank's list missed slot 3). */
    public static int[] allSlots(int size) {
        int[] out = new int[Math.max(0, size)];
        for (int i = 0; i < out.length; i++) out[i] = i;
        return out;
    }

    // ------------------------------------------------------------------ fish effects

    /** FishElectricRay.affectWorld: a side with no RF receiver is skipped (it threw on the null handler). */
    public static boolean canConnect(Object handler, Object side) {
        if (handler == null || side == null) return false;
        return Boolean.TRUE.equals(Reflect.call(handler, "canConnectEnergy", side.getClass(), side));
    }

    /**
     * FishClown.affectWorld: spawns the animal it picked (1.7.10 made a cow, sheep or pig and threw it away, so only horses and
     * chickens came out) and does nothing when the feeder sees no water block (it threw).
     */
    public static void clownAffect(Object fish, Object world, int x, int y, int z, ArrayList<?> coords) {
        if (world == null || coords == null || coords.isEmpty()) return;
        Random rand = (Random) Mc.get(world, "rand");
        if (rand.nextInt(10) != 0) return;
        if (count(fish, world, coords) >= 10) return;
        Object pos = coords.get(rand.nextInt(coords.size()));
        String animal;
        if (rand.nextInt(5) == 0) animal = "EntityCow";
        else if (rand.nextInt(5) == 0) animal = "EntitySheep";
        else if (rand.nextInt(5) == 0) animal = "EntityPig";
        else if (rand.nextInt(6) == 0) animal = "EntityHorse";
        else animal = "EntityChicken";
        Object spawned = MC.make("net.minecraft.entity.passive." + animal, world);
        Mc.call(spawned, "setPosition", coord(pos, "x") + 0.5, coord(pos, "y") + 0.5, coord(pos, "z") + 0.5);
        Mc.call(world, "spawnEntityInWorld", spawned);
    }

    private static int count(Object fish, Object world, ArrayList<?> coords) {
        for (Class<?> c = fish.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Method m = c.getDeclaredMethod("getCount", Class.class, Legacy.WORLD, ArrayList.class);
                m.setAccessible(true);
                return (Integer) m.invoke(fish, Legacy.ANIMAL, world, coords);
            } catch (NoSuchMethodException e) {
                // superclass
            } catch (ReflectiveOperationException e) {
                return Integer.MAX_VALUE;
            }
        }
        return Integer.MAX_VALUE;
    }

    private static int coord(Object pos, String name) {
        return (Integer) Reflect.get(pos, name);
    }

    // ------------------------------------------------------------------ machines

    /** TileSifter: what did not fit in the storage upgrade's slots drops above the sifter instead of vanishing. */
    public static boolean sifterOverflow(boolean stored, Object sifter, Object rest) {
        if (stored || rest == null || Mc.count(rest) <= 0 || !Legacy.TILE.isInstance(sifter)) return stored;
        Object world = Mc.get(sifter, "worldObj"); // a real field of TileEntity
        if (world == null || Mc.isRemote(world)) return stored;
        Object item = MC.make("net.minecraft.entity.item.EntityItem", world, Mc.getInt(sifter, "xCoord") + 0.5, Mc.getInt(sifter, "yCoord") + 1.2,
                Mc.getInt(sifter, "zCoord") + 0.5, rest);
        Mc.call(world, "spawnEntityInWorld", item);
        return true;
    }

    /** TileSifter.canExtractItem: the master's storage upgrade counts for every part (the other half read its own, never set). */
    public static boolean sifterHasInventory(Object sifter) {
        Object master = noArg(sifter, "getMaster");
        Object owner = master != null ? master : sifter;
        return Boolean.TRUE.equals(Reflect.get(owner, "hasInventory"));
    }

    private static Object noArg(Object self, String name) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Method m = c.getDeclaredMethod(name);
                m.setAccessible(true);
                return m.invoke(self);
            } catch (NoSuchMethodException e) {
                // superclass
            } catch (ReflectiveOperationException e) {
                return null;
            }
        }
        return null;
    }

    /** Ritual of the Blood River: when each master stone last refreshed its incubator bonus, and in which world. */
    private static final Map<Object, Object[]> BLOOD_RIVER = Collections.synchronizedMap(new WeakHashMap<>());

    public static void bloodRiverTouch(Object modifier, Object world) {
        if (modifier != null && world != null) BLOOD_RIVER.put(modifier, new Object[] {new WeakReference<>(world), totalTime(world)});
    }

    /** The +3 lasts only while the ritual keeps refreshing it (every 20 ticks); 1.7.10 kept it after the ritual stopped. */
    public static boolean bloodRiverActive(Object modifier) {
        if (!Boolean.TRUE.equals(Reflect.get(modifier, "isActive"))) return false;
        Object[] seen = BLOOD_RIVER.get(modifier);
        Object world = seen == null ? null : ((WeakReference<?>) seen[0]).get();
        if (!Legacy.WORLD.isInstance(world)) return false;
        return totalTime(world) - (Long) seen[1] <= 60;
    }

    private static long totalTime(Object world) {
        return ((Number) Mc.call(world, "getTotalWorldTime")).longValue();
    }

    // ------------------------------------------------------------------ world

    /** WorldGenGas: a pocket that replaced nothing places no gas-sand marker (1.7.10 put it at x 0, z 0). */
    public static int gasTop(Object world, int x, int z) {
        if (x == 0 && z == 0) return 0; // no pocket: the marker is skipped by gasMarker, and the far column is never read
        return Mc.callInt(world, "getTopSolidOrLiquidBlock", x, z);
    }

    public static boolean gasMarker(Object world, int x, int y, int z, Object block, int meta, int flags) {
        if (x == 0 && z == 0) return false;
        return setBlock(world, x, y, z, block, meta, flags);
    }

    /** {@code World.setBlock(x, y, z, block, meta, flags)}. */
    private static boolean setBlock(Object world, int x, int y, int z, Object block, int meta, int flags) {
        return Mc.callBool(world, "setBlock", x, y, z, block, meta, flags);
    }

    /**
     * BlockCoral.updateKelp: the stalk grows with its top on top (1.7.10 put a middle piece above the old top, which then had no
     * support) and only into water.
     */
    public static void kelpGrow(Random rand, int chance, Object kelp, Object world, int x, int y, int z) {
        if (rand.nextInt(Math.max(1, chance)) != 0 || !Legacy.BLOCK.isInstance(kelp)) return;
        Object water = block("water");
        if (getBlock(world, x, y + 1, z) != water || getBlock(world, x, y + 2, z) != water) return;
        setBlock(world, x, y + 1, z, kelp, 1, 2);
        Mc.call(world, "setBlockMetadataWithNotify", x, y, z, 0, 2);
    }

    /**
     * BlockCoral.updateMoss: a kelp middle on mossy cobblestone or mossy stone bricks turns a nearby submerged cobblestone or stone
     * brick mossy (1.7.10 read blocks around the world origin and rewrote only its own block, so moss never spread).
     */
    public static void kelpMoss(Random rand, int chance, Object world, int x, int y, int z) {
        if (rand.nextInt(Math.max(1, chance)) != 0) return;
        Object below = getBlock(world, x, y - 1, z);
        Object mossy = block("mossy_cobblestone");
        Object stonebrick = block("stonebrick");
        if (below != mossy && !(below == stonebrick && getMeta(world, x, y - 1, z) == 1)) return;
        int tx = x + rand.nextInt(8) - 4;
        int tz = z + rand.nextInt(8) - 4;
        if (!Mc.callBool(world, "blockExists", tx, y - 1, tz)
                || Mc.call(getBlock(world, tx, y, tz), "getMaterial") != MC.stat("net.minecraft.block.material.Material", "water")) return;
        Object target = getBlock(world, tx, y - 1, tz);
        if (target == block("cobblestone")) Mc.call(world, "setBlock", tx, y - 1, tz, mossy);
        else if (target == stonebrick && getMeta(world, tx, y - 1, tz) == 0) Mc.call(world, "setBlockMetadataWithNotify", tx, y - 1, tz, 1, 2);
    }

    /**
     * BlockCoral.onNeighborBlockChange: a plant keeps to its own support rules, kelp (meta 0 and 1) to the kelp rules and coral to the coral
     * rules. 1.7.10 picked the rule by the meta of the block below, so coral on a meta-0 block (gravel, a kelp stalk) was held by the kelp
     * rules. Takes both rules' verdicts for the block below.
     */
    public static boolean coralSupport(boolean kelpRule, boolean coralRule, Object world, int x, int y, int z) {
        return getMeta(world, x, y, z) <= 1 ? kelpRule : coralRule;
    }

    private static final java.util.concurrent.ConcurrentHashMap<Class<?>, java.util.Optional<java.lang.reflect.Method>> CORAL_RULE =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * WorldGenReef.generate: a reef coral is placed only where coral can stand (1.7.10 put some on gravel or dirt, where it popped off on the
     * next block update once each plant keeps to its own rules). Returns what {@code World.setBlock} returns.
     */
    public static boolean reefCoral(Object world, int x, int y, int z, Object coral, int meta, int flags) {
        if (world == null || coral == null) return false;
        java.lang.reflect.Method rule = CORAL_RULE.computeIfAbsent(coral.getClass(), cls -> {
            try {
                return java.util.Optional.of(cls.getMethod("canSustainCoral", Legacy.BLOCK, int.class));
            } catch (NoSuchMethodException e) {
                return java.util.Optional.empty();
            }
        }).orElse(null);
        if (rule != null) {
            try {
                if (!Boolean.TRUE.equals(rule.invoke(null, getBlock(world, x, y - 1, z), getMeta(world, x, y - 1, z)))) return false;
            } catch (ReflectiveOperationException e) {
                // place as 1.7.10 did
            }
        }
        return setBlock(world, x, y, z, coral, meta, flags);
    }
}
