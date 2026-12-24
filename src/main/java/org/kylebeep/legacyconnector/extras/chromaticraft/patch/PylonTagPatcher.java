package org.kylebeep.legacyconnector.extras.chromaticraft.patch;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.kylebeep.legacyconnector.api.loader.LegacyClassPatcher;
import org.kylebeep.legacyconnector.extras.patching.ExtrasSwitch;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * ChromatiCraft's three comparisons of a pylon with its shape ({@code BlockPylonStructure.triggerAddCheck} and {@code triggerBreakCheck}, the
 * broadcast check in {@code TileEntityCrystalPylon.validateMultiblock}) go through {@code PylonTag.matches}, and the pylon's
 * {@code updateEntity} calls {@code PylonTag.tick} first. Only the JDK, ASM and the loader API (it runs in the loader).
 */
public final class PylonTagPatcher implements LegacyClassPatcher {
    public static final String KEY = "chromaticraft_pylon_tag";
    public static final String STONE = "Reika/ChromatiCraft/Block/BlockPylonStructure";
    public static final String PYLON = "Reika/ChromatiCraft/TileEntity/Networking/TileEntityCrystalPylon";
    private static final String HOOK = "org/kylebeep/legacyconnector/extras/chromaticraft/PylonTag";
    private static final String SHAPE = "Reika/DragonAPI/Instantiable/Data/BlockStruct/FilledBlockArray";
    private volatile boolean on = true;

    @Override
    public String id() {
        return KEY;
    }

    @Override
    public void configure(Path gameDirectory) {
        on = ExtrasSwitch.enabled(gameDirectory.resolve("config").resolve(ExtrasSwitch.CONFIG), KEY);
    }

    @Override
    public Set<String> targets(String minecraftVersion) {
        return on && "1.7.10".equals(minecraftVersion) ? Set.of(STONE, PYLON) : Set.of();
    }

    /** Changes a class only when every place is there: another version of the mod is never half patched. */
    @Override
    public List<String> patch(ClassNode node, String minecraftVersion) {
        boolean pylon = node.name.equals(PYLON);
        if (!pylon && !node.name.equals(STONE)) return List.of();
        List<MethodNode> in = new ArrayList<>();
        List<MethodInsnNode> calls = new ArrayList<>();
        MethodNode update = null;
        for (MethodNode m : node.methods) {
            if (pylon && m.name.equals("updateEntity") && m.desc.endsWith(";IIII)V")) update = m;
            if (!(pylon ? m.name.equals("validateMultiblock") : m.name.equals("triggerAddCheck") || m.name.equals("triggerBreakCheck"))) continue;
            for (AbstractInsnNode i : m.instructions) {
                if (i instanceof MethodInsnNode c && c.owner.equals(SHAPE) && c.name.equals("matchInWorld") && c.desc.equals("()Z")) {
                    in.add(m);
                    calls.add(c);
                }
            }
        }
        if (calls.size() != (pylon ? 1 : 2) || (pylon ? update == null : in.get(0) == in.get(1))) return List.of();
        for (int i = 0; i < calls.size(); i++) {
            in.get(i).instructions.set(calls.get(i), new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "matches", "(Ljava/lang/Object;)Z", false));
        }
        if (!pylon) return List.of("Crystal pylons also accept the blocks of the pylon stone and rune tags");
        InsnList head = new InsnList();
        head.add(new VarInsnNode(Opcodes.ALOAD, 0));
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "tick", "(Ljava/lang/Object;)V", false));
        update.instructions.insert(head);
        update.maxStack = Math.max(update.maxStack, 1);
        return List.of("Crystal pylons with tagged blocks are looked at once a second");
    }
}
