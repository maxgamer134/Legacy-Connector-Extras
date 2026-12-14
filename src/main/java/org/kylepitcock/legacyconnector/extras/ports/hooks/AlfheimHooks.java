/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/AlfheimHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import org.kylepitcock.legacyconnector.api.LegacyWorlds;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/** MOD-SPECIFIC: runtime side of the Alfheim fixes ({@code loader/.../compat/ports/AlfheimFixes}). */
public final class AlfheimHooks {
    private AlfheimHooks() {}

    /** ItemElvenResource.onItemUse: the kudzu seed is used up only by a real player's planting (a deployer's fake player planted nothing). */
    public static int kudzuSeedUse(boolean truePlayer) {
        return truePlayer ? -1 : 0;
    }

    /** BlockRainbowGrass.fertilize: the Bifrost double plant needs a free (replaceable) block above, like every vanilla double plant. */
    public static boolean doublePlantFits(Object plant, Object world, int x, int y, int z) {
        if (plant == null || world == null || !Mc.callBool(plant, "canPlaceBlockAt", world, x, y, z)) return false;
        if (y + 1 > (LegacyWorlds.topY(world) - 1)) return false;
        return Mc.callBool(Mc.call(world, "getBlock", x, y + 1, z), "isReplaceable", world, x, y + 1, z);
    }

    /** AModNatural.generateMana: {@code ticks % (delay * slowdown)}; 1.7.10 wrote {@code ticks % delay * slowdown}, so the 10x slower rate never applied. */
    public static int everyNth(int ticks, int delay, int slowdown) {
        int period = Math.max(1, delay * slowdown);
        return ticks % period;
    }

    /** GodAttributesHooks.breakOtherBlock: the Sif ring (its stack, or null) counts only while Ragnarok does not block Sif. */
    public static Object unlessBlocked(Object sifRing, boolean blocked) {
        return blocked ? null : sifRing;
    }

    private static final StackWalker STACK = StackWalker.getInstance();

    /**
     * canExportManaToItem of the aura rings (Botania's, made a mana item by ItemAuraRingExtender, and Alfheim's): they hold endless mana
     * (getMana 1 or 10, addMana does nothing), so 1.7.10's {@code ManaItemHandler.requestMana*}, which asks only this (isNoExport is just for
     * the HUD), paid tools from them for free. A request now gets nothing; dispatching the ring's mana into mana items stays as it was.
     */
    public static boolean auraRingExports(Object ring, Object ringStack, Object other) {
        return STACK.walk(frames -> frames.limit(8).noneMatch(f -> f.getMethodName().startsWith("requestMana")));
    }
}
