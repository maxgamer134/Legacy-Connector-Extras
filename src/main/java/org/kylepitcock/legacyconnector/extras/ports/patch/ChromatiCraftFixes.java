/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): loader/.../transform/compat/ports/ChromatiCraftFixes.
 */
package org.kylepitcock.legacyconnector.extras.ports.patch;

import static org.kylepitcock.legacyconnector.extras.ports.patch.Asm.*;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** MOD-SPECIFIC FIXES: ChromatiCraft (Reika, 1.7.10). */
final class ChromatiCraftFixes {
    private static final String P = "Reika/ChromatiCraft/";

    private ChromatiCraftFixes() {}

    static List<PortFix> all() {
        List<PortFix> all = new ArrayList<>();
        all.add(PortFix.of(P + "ChromaClientEventController", "The reach boost readout measures to where a looked-at block shows in the world (a block of a ship read about 29 million metres)", (c, a) -> {
            MethodNode m = a.method("reachBoostHighlight");
            AbstractInsnNode[] r = m == null ? null : one(m, call("py3d", "(DDD)D"));
            if (r == null) return false;
            replace(m, r[0], hook("ChromatiCraftHooks", "reachDistance", "(DDD)D"));
            return true;
        }));
        return all;
    }
}
