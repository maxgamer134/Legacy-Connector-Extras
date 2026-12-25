package org.kylebeep.legacyconnector.extras.witchery.patch;

import java.nio.file.Path;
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
 * Witchery's {@code placeWalls} asks {@code GentleTownWall} for the top of each column, right after it noted the column's foot
 * ({@code int foot = y;}) and before it notes the top or places a block. Legacy Connector's own change of the same method (the wall follows the
 * land) runs after the patchers and works on instructions this leaves as they are. Only the JDK, ASM and the loader API (it runs in the loader).
 */
public final class TownWallPatcher implements LegacyClassPatcher {
    public static final String KEY = "witchery_gentle_town_wall";
    public static final String WALL = "com/emoniph/witchery/worldgen/WorldHandlerVillageDistrict$Wall";
    private static final String HOOK = "org/kylebeep/legacyconnector/extras/witchery/GentleTownWall";
    /** Local variables of {@code placeWalls} in 0.24.1: the grid and its place in the world, the column, its foot and its top. */
    private static final int GRID = 11, MIN_X = 7, MIN_Z = 8, I = 21, J = 22, X = 31, Z = 32, Y = 34, TOP = 36, FOOT = 38;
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
        return on && "1.7.10".equals(minecraftVersion) ? Set.of(WALL) : Set.of();
    }

    @Override
    public List<String> patch(ClassNode node, String minecraftVersion) {
        if (!node.name.equals(WALL)) return List.of();
        for (MethodNode m : node.methods) {
            if (!m.name.equals("placeWalls") || !m.desc.contains("/World;Ljava/util/List;III")) continue;
            AbstractInsnNode foot = only(m, new int[][] {{Opcodes.ILOAD, Y}, {Opcodes.ISTORE, FOOT}});
            // another build of the mod: its locals may mean something else
            if (foot == null || only(m, new int[][] {{Opcodes.ILOAD, Y}, {Opcodes.BIPUSH, -1}, {Opcodes.IADD, -1}, {Opcodes.ISTORE, TOP}}) == null
                    || only(m, new int[][] {{Opcodes.ILOAD, MIN_X}, {Opcodes.ILOAD, I}, {Opcodes.IADD, -1}, {Opcodes.ISTORE, X}}) == null
                    || only(m, new int[][] {{Opcodes.ILOAD, MIN_Z}, {Opcodes.ILOAD, J}, {Opcodes.IADD, -1}, {Opcodes.ISTORE, Z}}) == null) return List.of();
            InsnList ask = new InsnList();
            ask.add(new VarInsnNode(Opcodes.ALOAD, 0));
            ask.add(new VarInsnNode(Opcodes.ALOAD, GRID));
            for (int local : new int[] {I, J, MIN_X, MIN_Z, FOOT, TOP}) ask.add(new VarInsnNode(Opcodes.ILOAD, local));
            ask.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "top", "(Ljava/lang/Object;[[BIIIIII)I", false));
            ask.add(new VarInsnNode(Opcodes.ISTORE, TOP));
            m.instructions.insert(foot, ask);
            m.maxStack = Math.max(m.maxStack, 8);
            return List.of("Village walls climb hills in longer level pieces");
        }
        return List.of();
    }

    /** The last instruction of the one place with these opcodes and locals (-1: an instruction without one), or null. */
    private static AbstractInsnNode only(MethodNode m, int[][] shape) {
        AbstractInsnNode found = null;
        for (AbstractInsnNode first : m.instructions) {
            AbstractInsnNode at = first;
            boolean same = first.getOpcode() >= 0;
            for (int k = 0; same && k < shape.length; k++) {
                if (k > 0) {
                    do at = at.getNext(); while (at != null && at.getOpcode() < 0);
                }
                same = at != null && at.getOpcode() == shape[k][0]
                        && (shape[k][1] < 0 ? !(at instanceof VarInsnNode) : at instanceof VarInsnNode v && v.var == shape[k][1]);
            }
            if (!same) continue;
            if (found != null) return null;
            found = at;
        }
        return found;
    }
}
