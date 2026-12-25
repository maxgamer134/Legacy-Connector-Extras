/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): loader/.../transform/compat/ports/RedstoneArsenalFixes.
 */
package org.kylepitcock.legacyconnector.extras.ports.patch;

import static org.kylepitcock.legacyconnector.extras.ports.patch.Asm.*;

import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** MOD-SPECIFIC FIXES: Redstone Arsenal 1.1.x (1.7.10). */
final class RedstoneArsenalFixes {
    private RedstoneArsenalFixes() {}

    static List<PortFix> all() {
        return List.of(PortFix.of("cofh/redstonearsenal/item/tool/ItemFishingRodRF", "The Flux Fishing Rod uses no energy in creative mode", (c, a) -> {
            MethodNode m = a.method("onItemRightClick");
            AbstractInsnNode[] r = one(m, load(Opcodes.ALOAD, 0), load(Opcodes.ALOAD, 1), call("useEnergy"));
            if (r == null) return false;
            String stack = a.mcDesc("net/minecraft/item/ItemStack");
            replace(m, r[2], aload(3), cst("useEnergy"),
                    hook("PortHooks", "unlessCreative", "(Ljava/lang/Object;" + stack + a.mcDesc("net/minecraft/entity/player/EntityPlayer") + "Ljava/lang/String;)V"));
            grow(m, 2, 0);
            return true;
        }));
    }
}
