package org.kylepitcock.legacyconnector.extras.tetra.traits;

import net.minecraft.world.item.ItemStack;

/**
 * Modular tools that never wear out still progress (feature {@code tetra_traits}): a material whose own mod made it unbreakable, or a stack
 * whose durability is switched off (the {@code minecraft:unbreakable} component).
 * <ul>
 * <li>Settling: Tetra asks for 270 uses plus half the part's durability, three times that for each later level. A part of 100,000 uses would
 * need 50,270. Durability counts up to {@value #SETTLE_DURABILITY} here, above any part of Tetra's own materials, so those are unchanged.</li>
 * <li>Block interactions with a tool (prying, hammering) count as uses also when the tool takes no damage.</li>
 * <li>Stonebound and Jagged grow with wear; a tool that cannot wear has them as if half worn.</li>
 * </ul>
 * Honing and the uses counted while mining and fighting never depended on wear in Tetra.
 */
public final class WearlessTools {
    /** The most durability of a part that counts towards settling; Tetra's most durable netherite part has about 2,240. */
    static final int SETTLE_DURABILITY = 2_500;

    private static volatile boolean active;

    private WearlessTools() {}

    static void install() {
        active = true;
    }

    /** The part durability Tetra's settling limit is computed from. */
    public static int settleDurability(int durability) {
        return active ? Math.min(durability, SETTLE_DURABILITY) : durability;
    }

    /** Whether using the stack on a block goes through Tetra's damage and progress step (Tetra: only a damageable stack). */
    public static boolean countsUse(ItemStack stack, boolean damageable) {
        return damageable || active && TetraTraits.modular(stack);
    }

    /** The damage Stonebound and Jagged are computed from. */
    static int wear(boolean damageable, int damage, int maxDamage) {
        return Math.max(0, damageable ? damage : maxDamage / 2);
    }
}
