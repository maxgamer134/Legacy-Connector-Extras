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
 * Witchery's {@code placeWalls} asks {@code GentleTownWall} for three values: where a column's search for the ground begins (the mod: the
 * post's height) and ends (1), and the column's top, right after it noted the foot ({@code int foot = y;}) and before it places a block. All else
 * stays the mod's code. A build of the mod whose method looks different is left alone. Only the JDK, ASM and the loader API (it runs in the loader).
 */
public final class TownWallPatcher implements LegacyClassPatcher {
    public static final String KEY = "witchery_gentle_town_wall";
    public static final String WALL = "com/emoniph/witchery/worldgen/WorldHandlerVillageDistrict$Wall";
    private static final String HOOK = "org/kylebeep/legacyconnector/extras/witchery/GentleTownWall";
    /** Local variables of {@code placeWalls} in 0.24.1: the grid and its place in the world, the column, its start, its foot and its top. */
    private static final int GRID = 11, MIN_X = 7, MIN_Z = 8, I = 21, J = 22, X = 31, Z = 32, POST_Y = 3, Y = 34, TOP = 36, FOOT = 38;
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
            AbstractInsnNode start = only(m, new int[][] {{Opcodes.ILOAD, POST_Y}, {Opcodes.ISTORE, Y}});
            AbstractInsnNode search = only(m, new int[][] {{Opcodes.ILOAD, Y}, {Opcodes.ICONST_1, -1}, {Opcodes.IF_ICMPLE, -1}});
            // another build of the mod: its locals may mean something else
            if (foot == null || start == null || search == null || only(m, new int[][] {{Opcodes.ILOAD, Y}, {Opcodes.BIPUSH, -1}, {Opcodes.IADD, -1}, {Opcodes.ISTORE, TOP}}) == null
                    || only(m, new int[][] {{Opcodes.ILOAD, MIN_X}, {Opcodes.ILOAD, I}, {Opcodes.IADD, -1}, {Opcodes.ISTORE, X}}) == null
                    || only(m, new int[][] {{Opcodes.ILOAD, MIN_Z}, {Opcodes.ILOAD, J}, {Opcodes.IADD, -1}, {Opcodes.ISTORE, Z}}) == null) return List.of();
            AbstractInsnNode post = before(start), one = before(search);
            InsnList from = new InsnList();
            from.add(new VarInsnNode(Opcodes.ALOAD, 0));
            from.add(new VarInsnNode(Opcodes.ALOAD, GRID));
            for (int local : new int[] {I, J, MIN_X, MIN_Z}) from.add(new VarInsnNode(Opcodes.ILOAD, local));
            m.instructions.insertBefore(post, from);
            m.instructions.insert(post, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "start", "(Ljava/lang/Object;[[BIIIII)I", false));
            InsnList floor = new InsnList();
            floor.add(new VarInsnNode(Opcodes.ALOAD, GRID));
            floor.add(new VarInsnNode(Opcodes.ILOAD, I));
            floor.add(new VarInsnNode(Opcodes.ILOAD, J));
            floor.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "floor", "([[BII)I", false));
            m.instructions.insertBefore(one, floor);
            m.instructions.remove(one);
            InsnList ask = new InsnList();
            ask.add(new VarInsnNode(Opcodes.ALOAD, 0));
            ask.add(new VarInsnNode(Opcodes.ALOAD, GRID));
            for (int local : new int[] {I, J, MIN_X, MIN_Z, FOOT, TOP}) ask.add(new VarInsnNode(Opcodes.ILOAD, local));
            ask.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "top", "(Ljava/lang/Object;[[BIIIIII)I", false));
            ask.add(new VarInsnNode(Opcodes.ISTORE, TOP));
            m.instructions.insert(foot, ask);
            m.maxStack = Math.max(m.maxStack, 8);
            return List.of("Village walls go over hills and caves, in longer level pieces");
        }
        return List.of();
    }

    private static AbstractInsnNode before(AbstractInsnNode at) {
        do at = at.getPrevious(); while (at.getOpcode() < 0);
        return at;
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
