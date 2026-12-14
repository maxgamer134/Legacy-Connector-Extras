package org.kylepitcock.legacyconnector.extras.legacy;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.kylepitcock.legacyconnector.api.LegacyAccess;
import org.kylepitcock.legacyconnector.api.LegacyApi;
import org.kylepitcock.legacyconnector.api.LegacyEntities;
import org.kylepitcock.legacyconnector.api.LegacyItems;
import org.kylepitcock.legacyconnector.api.LegacyVersion;
import org.kylepitcock.legacyconnector.api.LegacyWorlds;

/**
 * The legacy Minecraft and Forge classes of one legacy version, reached through the public addon API only: {@link LegacyApi#minecraftClass}
 * for the classes (by the names legacy code uses, {@code net.minecraft.world.World}), {@link LegacyAccess} for their members, and the typed
 * conversions ({@link LegacyItems}, {@link LegacyEntities}, {@link LegacyWorlds}) for state. Legacy objects are plain {@code Object}s here.
 *
 * <p><b>Fields.</b> Many legacy fields are not real fields in the layer (an entity's {@code posX}, {@code motionY} and {@code worldObj}, a
 * stack's {@code stackSize}, {@code itemDamage} and {@code stackTagCompound}, a player's {@code capabilities.isCreativeMode}): legacy code
 * reaches them through the layer, and reflection would read a placeholder. Read those through the modern object
 * ({@link #entity}, {@link #modern}) or a legacy getter method ({@code getItemDamage}, {@code getTagCompound}); {@link #get} is for the others.
 *
 * <p>Look-ups are cached: classes here per name (a class the layer has not loaded yet is looked up again next time), members by
 * {@link LegacyAccess} per class, name and argument classes.
 */
public final class Mc {
    /** The 1.7.10 family (1.2.5 to 1.7.10 mods run on its classes). */
    public static final Mc V1_7_10 = new Mc(LegacyVersion.V1_7_10);
    /** 1.12.2 (and 1.11.2). */
    public static final Mc V1_12_2 = new Mc(LegacyVersion.V1_12_2);

    public final LegacyVersion version;
    private final Map<String, Class<?>> classes = new ConcurrentHashMap<>();

    private Mc(LegacyVersion version) {
        this.version = version;
    }

    // ------------------------------------------------------------------ classes

    /** The legacy class {@code name} ({@code net.minecraft.item.ItemStack}), or null when the layer has none. */
    public Class<?> find(String name) {
        Class<?> known = classes.get(name);
        if (known != null) return known;
        Class<?> found = LegacyApi.minecraftClass(version, name).orElse(null);
        if (found != null) classes.put(name, found);
        return found;
    }

    /** The legacy class {@code name}; throws when the layer has none. */
    public Class<?> cls(String name) {
        Class<?> c = find(name);
        if (c == null) throw new IllegalStateException("Legacy Connector has no " + version.id() + " class " + name);
        return c;
    }

    /** True if {@code o} is an instance of the legacy class (or interface) {@code name}. */
    public boolean is(Object o, String name) {
        if (o == null) return false;
        Class<?> c = find(name);
        return c != null && c.isInstance(o);
    }

    /** A static field of a legacy class: {@code stat("net.minecraft.init.Blocks", "air")}. */
    public Object stat(String cls, String field) {
        return LegacyAccess.getStatic(cls(cls), field);
    }

    /** Calls a static method of a legacy class. */
    public Object callStatic(String cls, String method, Object... args) {
        return LegacyAccess.invokeStatic(cls(cls), method, args);
    }

    /** Constructs a legacy class. */
    public Object make(String cls, Object... args) {
        return LegacyAccess.newInstance(cls(cls), args);
    }

    // ------------------------------------------------------------------ members of legacy objects

    /** Calls an instance method of a legacy object (any class: Minecraft's, Forge's or a mod's). */
    public static Object call(Object target, String method, Object... args) {
        return LegacyAccess.invoke(target, method, args);
    }

    public static int callInt(Object target, String method, Object... args) {
        return ((Number) call(target, method, args)).intValue();
    }

    public static float callFloat(Object target, String method, Object... args) {
        return ((Number) call(target, method, args)).floatValue();
    }

    public static double callDouble(Object target, String method, Object... args) {
        return ((Number) call(target, method, args)).doubleValue();
    }

    public static boolean callBool(Object target, String method, Object... args) {
        return Boolean.TRUE.equals(call(target, method, args));
    }

    /** A real (not layer-redirected, see the class comment) instance field of a legacy object. */
    public static Object get(Object target, String field) {
        return LegacyAccess.getField(target, field);
    }

    public static void set(Object target, String field, Object value) {
        LegacyAccess.setField(target, field, value);
    }

    public static int getInt(Object target, String field) {
        return ((Number) get(target, field)).intValue();
    }

    public static boolean getBool(Object target, String field) {
        return Boolean.TRUE.equals(get(target, field));
    }

    // ------------------------------------------------------------------ stacks

    /** The legacy stack for a modern one (1.7.10: a live view, null for an empty stack). */
    public Object stack(ItemStack modern) {
        return LegacyItems.toLegacy(modern, version);
    }

    /** The modern stack behind a legacy one ({@link ItemStack#EMPTY} for null); for 1.7.10 the backing stack itself. */
    public static ItemStack modern(Object legacyStack) {
        return LegacyItems.fromLegacy(legacyStack);
    }

    /** A legacy stack's {@code stackSize} (0 for null). */
    public static int count(Object legacyStack) {
        return legacyStack == null ? 0 : modern(legacyStack).getCount();
    }

    /** Sets a 1.7.10 stack's {@code stackSize} (its backing modern stack's count). */
    public static void setCount(Object legacyStack, int count) {
        if (legacyStack != null) modern(legacyStack).setCount(count);
    }

    /** A legacy stack's item, or null (for a null stack too). */
    public static Object item(Object legacyStack) {
        return legacyStack == null ? null : call(legacyStack, "getItem");
    }

    /** A legacy stack's damage (metadata). */
    public static int damage(Object legacyStack) {
        return callInt(legacyStack, "getItemDamage");
    }

    // ------------------------------------------------------------------ entities and worlds

    /** The modern entity behind a legacy one, or null. */
    public static Entity entity(Object legacyEntity) {
        return legacyEntity == null ? null : LegacyEntities.fromLegacy(legacyEntity);
    }

    /** The modern player behind a legacy one, or null. */
    public static Player player(Object legacyPlayer) {
        return entity(legacyPlayer) instanceof Player p ? p : null;
    }

    /** The legacy view of a modern entity (made if there is none yet), or null. */
    public Object legacy(Entity modern) {
        return modern == null ? null : LegacyEntities.toLegacy(modern, version);
    }

    /** The legacy world of a modern level (the same object for the same level), or null. */
    public Object world(Level level) {
        return level == null ? null : LegacyWorlds.toLegacy(level, version);
    }

    /** A legacy entity's {@code worldObj}: the legacy world of the level its modern entity is in, or null. */
    public Object worldOf(Object legacyEntity) {
        Entity e = entity(legacyEntity);
        return e == null ? null : world(e.level());
    }

    /** A legacy world's {@code isRemote}. */
    public static boolean isRemote(Object legacyWorld) {
        return getBool(legacyWorld, "isRemote");
    }

    /**
     * The modern level behind a legacy world ({@link LegacyWorlds#fromLegacy}), or null: server and client levels, and while the world is a
     * world-generation region's view the dimension's full level (as a level object only: the blocks of chunks still generating are read
     * through the legacy world).
     */
    public static Level level(Object legacyWorld) {
        return legacyWorld == null ? null : LegacyWorlds.fromLegacy(legacyWorld);
    }

    /**
     * The level a legacy world is the live view of, or null: not for a world-generation region's view, whose level must not be asked for
     * block updates, sounds, particles or entities from a generation thread. A level's own view is the one {@link LegacyWorlds#toLegacy} gives.
     */
    public Level liveLevel(Object legacyWorld) {
        Level level = level(legacyWorld);
        return level != null && world(level) == legacyWorld ? level : null;
    }

    /** {@link #liveLevel} when it is a server level, else null (the client, a world-generation region). */
    public ServerLevel serverLevel(Object legacyWorld) {
        return liveLevel(legacyWorld) instanceof ServerLevel s ? s : null;
    }

    /** True if the legacy player is in creative mode ({@code capabilities.isCreativeMode}). */
    public static boolean creative(Object legacyPlayer) {
        Player p = player(legacyPlayer);
        return p != null && p.getAbilities().instabuild;
    }
}
