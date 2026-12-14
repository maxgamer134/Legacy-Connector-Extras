/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/AsjCoreHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import io.netty.buffer.ByteBuf;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** MOD-SPECIFIC: runtime side of the ASJCore fixes ({@code loader/.../compat/ports/AsjCoreFixes}). */
public final class AsjCoreHooks {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ASJCore");
    private static final String UTILS = "alexsocol.asjlib.ASJUtilities";
    private static final ConcurrentHashMap<String, Method> METHODS = new ConcurrentHashMap<>();

    private static final Mc MC = Mc.V1_7_10;

    private AsjCoreHooks() {}

    // ------------------------------------------------------------------ /rtp

    /**
     * CommandRtp.processCommand: 1.7.10 handed the column search to a single worker thread, which read (and generated) the world off the
     * server thread. This runs the same search (1000 tries of a random column around the centre, {@code searchSuitableYLevel}, then
     * {@code tp} or the fail message) on the server thread: a column whose chunk is not loaded yet is loaded through a chunk future first,
     * and its scan runs as a server task once the chunk is there. The worker and the lambda captures other than the inputs go unused.
     */
    public static void rtp(ExecutorService unusedWorker, Object xRef, int radius, Object world, int centreX, int limit, Object zRef, int centreZ, Object yRef,
            Object sender, Object command) {
        if (!MC.is(world, "net.minecraft.world.World") || !MC.is(sender, "net.minecraft.entity.Entity") || command == null) return;
        new RtpSearch(command, world, sender, radius, centreX, centreZ, limit).run(1000);
    }

    /** {@code world} is a legacy World, {@code sender} a legacy Entity (an ICommandSender). */
    private record RtpSearch(Object command, Object world, Object sender, int radius, int centreX, int centreZ, int limit) {
        /** Picks columns until one is found, the tries run out or a column's chunk must be loaded first (then it continues once it is). */
        void run(int tries) {
            while (tries > 0) {
                int x = pick(centreX), z = pick(centreZ);
                ServerLevel level = Mc.level(world) instanceof ServerLevel s ? s : null; // the full level, also behind a generation region
                if (level != null && level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                    int left = tries;
                    MinecraftServer server = level.getServer();
                    level.getChunkSource().getChunkFuture(x >> 4, z >> 4, ChunkStatus.FULL, true)
                            .whenComplete((chunk, error) -> server.tell(new TickTask(server.getTickCount(), () -> scanThenGo(x, z, left))));
                    return;
                }
                if (scan(x, z, --tries)) return;
            }
            fail();
        }

        /** A server task: the column's chunk is loaded now. */
        void scanThenGo(int x, int z, int tries) {
            try {
                if (gone()) return;
                if (!scan(x, z, --tries)) {
                    if (tries > 0) run(tries);
                    else fail();
                }
            } catch (RuntimeException e) {
                LOG.warn("/rtp stopped", e);
            }
        }

        /** True when the search is over (teleported, or stopped by an error). */
        boolean scan(int x, int z, int triesLeft) {
            if (gone()) return true;
            int y;
            try {
                y = ((Number) invoke(method(command.getClass(), "searchSuitableYLevel", 3), command, world, x, z)).intValue();
            } catch (RuntimeException e) {
                LOG.warn("/rtp column search failed", e);
                return true;
            }
            if (y <= 0) return false;
            invoke(method(command.getClass(), "tp", 4), command, sender, x, y + 1, z);
            return true;
        }

        int pick(int centre) {
            Class<?> utils = utils(command);
            int offset = ((Number) invoke(staticMethod(utils, "randInBounds", 3), null, -radius, radius, Mc.get(world, "rand"))).intValue();
            return Math.max(-limit, Math.min(limit, offset + centre));
        }

        void fail() {
            if (gone()) return;
            invoke(staticMethod(utils(command), "say", 3), null, sender, "asjcore.commands.rtp.fail", new Object[] {MC.stat("net.minecraft.util.EnumChatFormatting", "RED")});
        }

        boolean gone() {
            var modern = Mc.entity(sender);
            return modern == null || modern.isRemoved();
        }
    }

    // ------------------------------------------------------------------ /chunkmap teleport

    /** Whether the player behind a /chunkmap teleport request may go to (x, z): permission level 2 and inside the world border. */
    private static boolean mayTeleport(Object player, double x, double z) {
        if (!(Mc.entity(player) instanceof ServerPlayer sp)) return false;
        return sp.hasPermissions(2) && sp.level().getWorldBorder().isWithinBounds(x, z);
    }

    /** MessageTpRequest.onMessage, y = -1: the top block of the requested column, looked up only for a player who may go there. */
    public static int tpTopY(Object world, int x, int z, Object player) {
        if (world == null || !mayTeleport(player, x + 0.5, z + 0.5)) return 0;
        return Mc.callInt(world, "getTopSolidOrLiquidBlock", x, z);
    }

    /** MessageTpRequest.onMessage: {@code ASJUtilities.sendToDimensionWithoutPortal} for a player who may go there; others are ignored. */
    public static void tpRequest(Object entity, int dimension, double x, double y, double z, Class<?> utils) {
        if (!mayTeleport(entity, x, z)) return;
        invoke(staticMethod(utils, "sendToDimensionWithoutPortal", 5), null, entity, dimension, x, y, z);
    }

    // ------------------------------------------------------------------ /chunkmap slime chunks

    private static volatile long chunkMapSeed;
    private static volatile boolean chunkMapSeedKnown;

    /** MessageChunkMap.toCustomBytes, at the end: the server's world seed (1.7.10 slime chunks: one seed for every dimension). */
    public static void writeChunkMapSeed(Object out) {
        ByteBuf buf = (ByteBuf) out; // netty's own class (the hook call's descriptor names it as Object)
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ServerLevel overworld = server == null ? null : server.overworld();
        buf.writeBoolean(overworld != null);
        if (overworld != null) buf.writeLong(overworld.getSeed());
    }

    /** MessageChunkMap.fromCustomBytes, at the end: keeps the seed for the map screen (a sender without the fix wrote nothing more). */
    public static void readChunkMapSeed(Object in) {
        ByteBuf buf = (ByteBuf) in;
        if (buf.readableBytes() < 1 || !buf.readBoolean() || buf.readableBytes() < 8) return;
        chunkMapSeed = buf.readLong();
        chunkMapSeedKnown = true;
    }

    /** GuiChunkMap: 1.7.10's {@code Chunk.getRandomWithSeed(salt)} with the server's seed instead of the client world's. */
    public static Random slimeChunkRandom(Object chunk, long salt) {
        long seed;
        if (chunkMapSeedKnown) {
            seed = chunkMapSeed;
        } else {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null || server.overworld() == null) return (Random) Mc.call(chunk, "getRandomWithSeed", salt);
            seed = server.overworld().getSeed();
        }
        int x = Mc.getInt(chunk, "xPosition"), z = Mc.getInt(chunk, "zPosition");
        return new Random(seed + (long) (x * x * 4987142) + (long) (x * 5947611) + (long) (z * z) * 4392871L + (long) (z * 389711) ^ salt);
    }

    // ------------------------------------------------------------------ reflection

    private static Class<?> utils(Object command) {
        try {
            return Class.forName(UTILS, false, command.getClass().getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The only method {@code name} with {@code params} parameters declared by {@code cls} or a superclass. */
    private static Method method(Class<?> cls, String name, int params) {
        return METHODS.computeIfAbsent(cls.getName() + '#' + name + '/' + params, k -> {
            for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
                Method found = null;
                for (Method m : c.getDeclaredMethods()) {
                    if (!m.getName().equals(name) || m.getParameterCount() != params || m.isSynthetic()) continue;
                    if (found != null) throw new IllegalStateException("two methods " + name + " in " + c.getName());
                    found = m;
                }
                if (found != null) {
                    found.setAccessible(true);
                    return found;
                }
            }
            throw new IllegalStateException("no method " + name + " in " + cls.getName());
        });
    }

    private static Method staticMethod(Class<?> cls, String name, int params) {
        Method m = method(cls, name, params);
        if (!Modifier.isStatic(m.getModifiers())) throw new IllegalStateException(name + " of " + cls.getName() + " is not static");
        return m;
    }

    private static Object invoke(Method m, Object self, Object... args) {
        try {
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
