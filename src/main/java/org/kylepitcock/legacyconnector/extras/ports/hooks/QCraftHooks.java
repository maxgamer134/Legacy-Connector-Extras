/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/QCraftHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.security.KeyPair;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC: runtime side of the qCraft fixes ({@code loader/.../compat/ports/QCraftFixes}). Legacy objects are {@code Object}s, reached
 * through the public addon API ({@link Mc}).
 */
public final class QCraftHooks {
    private QCraftHooks() {}

    private static final Mc MC = Mc.V1_7_10;
    private static final String FORGE_HOOKS = "net.minecraftforge.common.ForgeHooks";

    /** The 1.7.10 classes and tables these hooks use (looked up once, when a hook first needs them). */
    private static final class Legacy {
        static final Class<?> WORLD = MC.cls("net.minecraft.world.World");
        static final Class<?> TILE = MC.cls("net.minecraft.tileentity.TileEntity");
        static final int[] OPPOSITE_SIDE = (int[]) MC.stat("net.minecraft.util.Facing", "oppositeSide");
        static final int[] DIRECTION_TO_FACING = (int[]) MC.stat("net.minecraft.util.Direction", "directionToFacing");
    }

    /**
     * How fast a player mines a quantum block: like the block it shows ({@code ForgeHooks.blockStrength} with that block's tool and
     * harvest rules); a blank block (nothing shown) keeps its own strength, so it still breaks at once.
     */
    public static float qblockStrength(Object impostor, int meta, Object self, Object player, Object world, int x, int y, int z) {
        if (impostor == null || impostor == self) return ((Number) MC.callStatic(FORGE_HOOKS, "blockStrength", self, player, world, x, y, z)).floatValue();
        float hardness = Mc.callFloat(self, "getBlockHardness", world, x, y, z); // the shown block's hardness
        if (hardness < 0.0F) return 0.0F;
        boolean harvest = Boolean.TRUE.equals(MC.callStatic(FORGE_HOOKS, "canHarvestBlock", impostor, player, meta));
        return Mc.callFloat(player, "getBreakSpeed", impostor, !harvest, meta, x, y, z) / hardness / (harvest ? 30.0F : 100.0F);
    }

    /** An Automatic Observer that is removed while powered stops observing the block in front of it (1.7.10 left it observed). */
    public static void observerRemoved(Object observer, Object world, int x, int y, int z, int meta) {
        if (world == null || Mc.isRemote(world) || ((meta >> 2) & 3) != 1) return;
        int facing = Legacy.OPPOSITE_SIDE[Legacy.DIRECTION_TO_FACING[meta & 3]];
        try {
            Method observe = observer.getClass().getDeclaredMethod("observe", Legacy.WORLD, int.class, int.class, int.class, int.class, boolean.class);
            observe.setAccessible(true);
            observe.invoke(observer, world, x, y, z, facing, false);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // the observer is gone either way; only the observed block keeps its state, as in 1.7.10
        }
    }

    // ------------------------------------------------------------------ quantum computer packets

    /**
     * A trip question the server sent a player (QCraft.requestQueryGoToServer): only that computer may be confirmed, for a minute. The level
     * is the computer's modern level.
     */
    private record Query(Object level, int x, int y, int z, long time) {}

    private static final long QUERY_TIMEOUT_MS = 60_000L;
    private static final Map<UUID, Query> QUERIES = new ConcurrentHashMap<>();

    /** QCraft.requestQueryGoToServer: remembers that the server asked this player about this computer. */
    public static void queryAsked(Object player, Object computer) {
        if (player == null || !Legacy.TILE.isInstance(computer)) return;
        Object level = Mc.level(Mc.call(computer, "getWorldObj"));
        if (level == null) return;
        QUERIES.put(uuid(player), new Query(level, Mc.getInt(computer, "xCoord"), Mc.getInt(computer, "yCoord"), Mc.getInt(computer, "zCoord"),
                System.currentTimeMillis()));
    }

    private static UUID uuid(Object player) {
        return (UUID) Mc.call(player, "getUniqueID");
    }

    /**
     * QCraft.handleServerPacket, in front of the mod's own handler. 1.7.10 took whatever a client sent: a computer action needs a
     * well-formed packet for a loaded position within 8 blocks of the player (the computer screen's own reach), a confirmed remote trip
     * the question the server asked (same computer, within a minute, once). Everything else goes to the handler unchanged.
     */
    public static void serverPacket(Class<?> qcraft, Object packet, Object sender) {
        if (packet == null || sender == null || !wellFormed(packet, sender)) return;
        Original.callStatic(qcraft, "handleServerPacket", packet, sender);
    }

    private static boolean wellFormed(Object packet, Object sender) {
        int type = ((Number) Reflect.get(packet, "packetType")).intValue();
        int[] ints = (int[]) Reflect.get(packet, "dataInt");
        String[] strings = (String[]) Reflect.get(packet, "dataString");
        int nInts = ints == null ? 0 : ints.length;
        int nStrings = strings == null ? 0 : strings.length;
        switch (type) {
            case 1, 2, 3, 7, 8, 9 -> {
                int needStrings = type == 1 ? 0 : type == 8 ? 2 : 1;
                if (nInts < 3 || nStrings < needStrings) return false;
                Object world = Mc.call(sender, "getEntityWorld");
                int x = ints[0], y = ints[1], z = ints[2];
                return world != null && Mc.callBool(world, "blockExists", x, y, z) && Mc.callDouble(sender, "getDistanceSq", x + 0.5D, y + 0.5D, z + 0.5D) <= 64.0D;
            }
            case 6 -> {
                byte[][] bytes = (byte[][]) Reflect.get(packet, "dataByte");
                return nInts >= 1 && bytes != null && bytes.length >= 1 && bytes[0] != null;
            }
            case 11 -> {
                if (nInts < 4 || nStrings < 1) return false;
                Query q = QUERIES.remove(uuid(sender));
                Entity modern = Mc.entity(sender);
                return q != null && modern != null && q.level == modern.level() && q.x == ints[0] && q.y == ints[1] && q.z == ints[2]
                        && System.currentTimeMillis() - q.time <= QUERY_TIMEOUT_MS;
            }
            default -> {
                return true;
            }
        }
    }

    /**
     * QCraft.handleServerPacket, the energize request: a computer that is a teleporter is energized only by a player who may create
     * portals (1.7.10 greyed the button out but energized for anybody); any other computer energizes as before.
     */
    public static Object energize(Object computer, Object sender) {
        if (Boolean.TRUE.equals(invoke(computer, "isTeleporter")) && !Boolean.TRUE.equals(invokeStatic(qcraft(computer), "canPlayerCreatePortals", sender))) {
            return null;
        }
        return invoke(computer, "tryEnergize");
    }

    /**
     * QCraft.verifyIncomingLuggage, in front of the mod's own check. With /qcraft verify (force) and a key this server neither owns nor
     * trusts, the luggage's signature is checked before the key is trusted: a bad one fails as a signature violation, as 1.7.10 failed it
     * only after it had added the key to the verified servers. Everything else is the mod's own check.
     */
    public static Object verifyLuggage(Class<?> qcraft, Object instigator, Object player, byte[] data, boolean forceVerify) {
        if (forceVerify && data != null && player != null && badSignatureOfUntrustedKey(qcraft, data)) {
            invokeStatic(qcraft, "log", "Player " + Mc.call(player, "getDisplayName") + "'s luggage failed signature check. Ignoring.");
            Mc.call(player, "addChatMessage", MC.make("net.minecraft.util.ChatComponentText", "Portal Link failed:"));
            Mc.call(player, "addChatMessage", MC.make("net.minecraft.util.ChatComponentText", "Signature violation."));
            try {
                invokeStatic(qcraft, "requestDiscardLuggage", player, data);
            } catch (RuntimeException e) {
                // the client keeps its copy; it is untrusted either way
            }
            return untrusted(qcraft);
        }
        return Original.callStatic(qcraft, "verifyIncomingLuggage", instigator, player, data, forceVerify);
    }

    private static boolean badSignatureOfUntrustedKey(Class<?> qcraft, byte[] data) {
        try {
            Object signed = MC.callStatic("net.minecraft.nbt.CompressedStreamTools", "decompress", data,
                    MC.stat("net.minecraft.nbt.NBTSizeTracker", "INFINITE"));
            if (signed == null || !Mc.callBool(signed, "hasKey", "key")) return false; // the mod's own "signature missing"
            Class<?> registryClass = Class.forName("dan200.qcraft.shared.EncryptionRegistry", false, qcraft.getClassLoader());
            Object registry = registryClass.getField("Instance").get(null);
            Object key = invoke(registry, "decodePublicKey", Mc.call(signed, "getByteArray", "key"));
            if (!(key instanceof PublicKey publicKey)) return false;
            Object local = invoke(registry, "getLocalKeyPair");
            if (local instanceof KeyPair pair && publicKey.equals(pair.getPublic())) return false;
            Object verified = invoke(registry, "getVerifiedPublicKeys");
            if (verified instanceof Set<?> set && set.contains(publicKey)) return false;
            Object ok = invoke(registry, "verifyData", publicKey, Mc.call(signed, "getByteArray", "signature"), Mc.call(signed, "getByteArray", "luggage"));
            return !Boolean.TRUE.equals(ok);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false; // unreadable luggage: the mod's own check reports it as before
        }
    }

    private static Object untrusted(Class<?> qcraft) {
        for (Class<?> inner : qcraft.getDeclaredClasses()) {
            if (inner.isEnum() && inner.getSimpleName().equals("LuggageVerificationResult")) {
                for (Object constant : inner.getEnumConstants()) if (((Enum<?>) constant).name().equals("UNTRUSTED")) return constant;
            }
        }
        throw new IllegalStateException("no LuggageVerificationResult.UNTRUSTED in " + qcraft.getName());
    }

    /** dan200.QCraft, from the class loader of one of the mod's objects (the computer). */
    private static Class<?> qcraft(Object modObject) {
        try {
            return Class.forName("dan200.QCraft", false, modObject.getClass().getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object invoke(Object self, String name, Object... args) {
        return call(self.getClass(), self, name, args);
    }

    private static Object invokeStatic(Class<?> owner, String name, Object... args) {
        return call(owner, null, name, args);
    }

    /** Calls a method of the mod by name and argument count (public or not, in the class or a superclass). */
    private static Object call(Class<?> start, Object self, String name, Object[] args) {
        for (Class<?> c = start; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(self, args);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                } catch (InvocationTargetException e) {
                    if (e.getCause() instanceof RuntimeException r) throw r;
                    if (e.getCause() instanceof Error r) throw r;
                    throw new IllegalStateException(e.getCause());
                }
            }
        }
        throw new IllegalStateException("no method " + name + " in " + start.getName());
    }

    /** {@code Set.contains} for a set of byte arrays, by content (the luggage set compared arrays by identity). */
    public static boolean containsBytes(Set<?> set, Object value) {
        if (!(value instanceof byte[] bytes)) return set.contains(value);
        for (Object o : set) if (o instanceof byte[] b && Arrays.equals(b, bytes)) return true;
        return false;
    }
}
