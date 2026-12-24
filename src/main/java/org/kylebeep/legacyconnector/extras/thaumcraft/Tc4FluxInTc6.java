/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/thaumcraft/Tc4FluxInTc6.
 */
package org.kylebeep.legacyconnector.extras.thaumcraft;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.kylebeep.legacyconnector.extras.legacy.Mc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MOD-SPECIFIC (Thaumcraft 4 flux as Thaumcraft 6 flux, when both run side by side). Flux changed between the versions: TC4 leaves it in
 * the world as flux gas and flux goo blocks, TC6 keeps it as a number in each chunk's aura (and spawns its own flux goo from it). The
 * newer version holds it, and the two values are one:
 *
 * <ul>
 *   <li>Flux gas TC4 places is added to TC6's aura flux of that chunk (one point per gas level) instead of standing in the world.</li>
 *   <li>Flux goo TC4 places is TC6's flux goo (core/VersionTwins placement), which TC6 handles as its own.</li>
 *   <li>TC4's Flux Scrubber cleans TC6's aura flux too: one point per cleaning, for the same power and the same charge it got for a block
 *       (loader {@code transform/compat/FluxScrubberLink}).</li>
 * </ul>
 */
public final class Tc4FluxInTc6 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ThaumcraftFlux");
    private static final String[] OLD = org.kylebeep.legacyconnector.extras.legacy.SideBySide.olderPrefixes();
    private static final String[] NEW = org.kylebeep.legacyconnector.extras.legacy.SideBySide.newerPrefixes();
    private static volatile Method pollute;
    private static volatile Method drain;

    private static final String POS = "net.minecraft.util.math.BlockPos";

    private Tc4FluxInTc6() {}

    public static void register() {
        link(); // Extras calls register() once the legacy mods have loaded
    }

    private static void link() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        Class<?> aura = find(loader, NEW, "thaumcraft.api.aura.AuraHelper");
        Class<?> blocks6 = find(loader, NEW, "thaumcraft.api.blocks.BlocksTC");
        Class<?> blocks4 = find(loader, OLD, "thaumcraft.common.config.ConfigBlocks");
        if (aura == null || blocks6 == null || blocks4 == null || blocks4.getName().equals(blocks6.getName())) return;
        if (java.util.Arrays.stream(blocks4.getFields()).noneMatch(f -> f.getName().equals("blockFluxGas"))) return; // Thaumcraft 6's own ConfigBlocks: TC4 is absent
        try {
            Class<?> world12 = Mc.V1_12_2.cls("net.minecraft.world.World");
            Class<?> pos12 = Mc.V1_12_2.cls(POS);
            pollute = aura.getMethod("polluteAura", world12, pos12, float.class, boolean.class);
            drain = aura.getMethod("drainFlux", world12, pos12, float.class, boolean.class);
            Object gas = blocks4.getField("blockFluxGas").get(null);
            Object goo = blocks4.getField("blockFluxGoo").get(null);
            Object goo6 = blocks6.getField("fluxGoo").get(null);
            if (gas != null) {
                org.kylebeep.legacyconnector.api.LegacyBlocks.onLegacyPlace(org.kylebeep.legacyconnector.api.LegacyBlocks.fromLegacy(gas, 0).orElseThrow().getBlock(), LegacyVersion.V1_7_10, Tc4FluxInTc6::gasPlaced);
            }
            if (goo != null && goo6 != null) {
                BlockState newer = org.kylebeep.legacyconnector.api.LegacyBlocks.fromLegacy(goo6, 0).orElseThrow();
                org.kylebeep.legacyconnector.api.LegacyBlocks.onLegacyPlace(org.kylebeep.legacyconnector.api.LegacyBlocks.fromLegacy(goo, 0).orElseThrow().getBlock(), LegacyVersion.V1_7_10, (level, pos, state) -> newer);
            }
            LOG.info("Thaumcraft 4's flux is Thaumcraft 6's aura flux (gas into the aura, goo as TC6 goo, the scrubber cleans the aura)");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            pollute = null;
            drain = null;
            LOG.warn("Linking Thaumcraft 4's flux to Thaumcraft 6's failed: {}", e.toString());
        }
    }

    private static Class<?> find(ClassLoader loader, String[] prefixes, String name) {
        for (String p : prefixes) {
            try {
                return Class.forName(p + name, true, loader);
            } catch (ClassNotFoundException | LinkageError e) {
                // next prefix
            }
        }
        return null;
    }

    /** TC4 flux gas: its level as aura flux of the chunk; nothing is placed. */
    private static BlockState gasPlaced(LevelAccessor level, BlockPos pos, BlockState state) {
        Method m = pollute;
        if (m == null) return state;
        if (!(level instanceof ServerLevel server)) return null; // generation: no gas in a world whose flux is aura flux
        int amount = org.kylebeep.legacyconnector.api.LegacyBlocks.legacyMeta(state, LegacyVersion.V1_7_10).orElse(0) + 1;
        try {
            m.invoke(null, org.kylebeep.legacyconnector.api.LegacyWorlds.toLegacy(server, LegacyVersion.V1_12_2),
                    Mc.V1_12_2.make(POS, pos.getX(), pos.getY(), pos.getZ()), (float) amount, true);
            return null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return state;
        }
    }

    /** TC4's scrubber, before it looks for flux blocks: one point of the chunk's aura flux cleaned like one block. */
    public static void scrub(Object scrubber) {
        Method m = drain;
        if (m == null || !Mc.V1_7_10.is(scrubber, "net.minecraft.tileentity.TileEntity")) return;
        Object tile = scrubber;
        try {
            // the level of a ticking tile entity on the server (not found on the client: nothing to do there)
            ServerLevel level = Mc.level(Mc.call(tile, "getWorldObj")) instanceof ServerLevel s ? s : null;
            if (level == null) return;
            var power = scrubber.getClass().getField("power");
            var charges = scrubber.getClass().getField("charges");
            if (power.getInt(scrubber) < 5) return;
            float drained = (Float) m.invoke(null, org.kylebeep.legacyconnector.api.LegacyWorlds.toLegacy(level, LegacyVersion.V1_12_2),
                    Mc.V1_12_2.make(POS, Mc.getInt(tile, "xCoord"), Mc.getInt(tile, "yCoord"), Mc.getInt(tile, "zCoord")), 1.0F, false);
            if (drained <= 0) return;
            power.setInt(scrubber, power.getInt(scrubber) - 5);
            charges.setInt(scrubber, charges.getInt(scrubber) + 1);
            Mc.call(tile, "markDirty");
        } catch (ReflectiveOperationException | RuntimeException e) {
            // the scrubber keeps cleaning blocks only
        }
    }
}
