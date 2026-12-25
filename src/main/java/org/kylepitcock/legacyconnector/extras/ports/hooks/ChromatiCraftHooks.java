/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/ChromatiCraftHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import net.minecraft.world.phys.Vec3;

/** MOD-SPECIFIC: runtime side of the ChromatiCraft fixes ({@code loader/.../compat/ports/ChromatiCraftFixes}). */
public final class ChromatiCraftHooks {
    private ChromatiCraftHooks() {}

    /**
     * The reach boost overlay's distance: the offset from the player's eye to a looked-at block centre, in the block's stored coordinates.
     * A block of a ship is stored in its plot far away; it is measured where it shows (LegacyWorlds.shownPosition), as everything else is.
     */
    public static double reachDistance(double dx, double dy, double dz) {
        Vec3 eye = ClientSide.eye();
        if (eye == null) return Math.sqrt(dx * dx + dy * dy + dz * dz);
        return org.kylepitcock.legacyconnector.api.LegacyWorlds.shownPosition(ClientSide.level(), eye.add(dx, dy, dz)).distanceTo(eye);
    }

    /** Keeps client-only types out of the hook class's own signatures (a dedicated server must verify it). */
    private static final class ClientSide {
        static Vec3 eye() {
            var p = net.minecraft.client.Minecraft.getInstance().player;
            return p == null ? null : p.getEyePosition();
        }

        static net.minecraft.world.level.Level level() {
            return net.minecraft.client.Minecraft.getInstance().level;
        }
    }
}
