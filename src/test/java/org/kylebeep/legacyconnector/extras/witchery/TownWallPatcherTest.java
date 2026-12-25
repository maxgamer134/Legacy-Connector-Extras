package org.kylebeep.legacyconnector.extras.witchery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.kylebeep.legacyconnector.extras.witchery.patch.TownWallPatcher;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

class TownWallPatcherTest {
    private static void sum(MethodNode m, int a, int b, int to) {
        m.visitVarInsn(Opcodes.ILOAD, a);
        m.visitVarInsn(Opcodes.ILOAD, b);
        m.visitInsn(Opcodes.IADD);
        m.visitVarInsn(Opcodes.ISTORE, to);
    }

    /** The places of {@code placeWalls} the patch looks at, in the mod's order. */
    private static ClassNode wall(int foot) {
        ClassNode node = new ClassNode();
        node.name = TownWallPatcher.WALL;
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "placeWalls", "(Lw/World;Ljava/util/List;IIILjava/util/Random;)V", null, null);
        sum(m, 7, 21, 31);
        sum(m, 8, 22, 32);
        m.visitVarInsn(Opcodes.ILOAD, 34);
        m.visitIntInsn(Opcodes.BIPUSH, 9);
        m.visitInsn(Opcodes.IADD);
        m.visitVarInsn(Opcodes.ISTORE, 36);
        m.visitVarInsn(Opcodes.ILOAD, 34);
        m.visitVarInsn(Opcodes.ISTORE, foot);
        m.visitVarInsn(Opcodes.ILOAD, 36);
        m.visitVarInsn(Opcodes.ISTORE, 34);
        m.visitInsn(Opcodes.RETURN);
        node.methods.add(m);
        return node;
    }

    @Test
    void theTopIsAskedAfterTheFootIsKnown() {
        ClassNode node = wall(38);
        assertEquals(1, new TownWallPatcher().patch(node, "1.7.10").size());
        MethodInsnNode call = null;
        for (AbstractInsnNode i : node.methods.get(0).instructions) if (i instanceof MethodInsnNode c) call = c;
        assertEquals("top", call.name);
        assertEquals(36, ((VarInsnNode) call.getNext()).var);
        AbstractInsnNode before = call;
        for (int i = 0; i < 9; i++) before = before.getPrevious();
        assertEquals(38, ((VarInsnNode) before).var, "right after int foot = y, which stays as Legacy Connector looks for it");
        assertEquals(34, ((VarInsnNode) before.getPrevious()).var);
    }

    /** Read from the class file: loading the hook needs the game. */
    @Test
    void theHookHasTheCallsShape() throws IOException {
        ClassNode hook = new ClassNode();
        try (InputStream in = GentleTownWall.class.getResourceAsStream("GentleTownWall.class")) {
            new ClassReader(in).accept(hook, ClassReader.SKIP_CODE);
        }
        assertTrue(hook.methods.stream().anyMatch(m -> m.name.equals("top") && m.desc.equals("(Ljava/lang/Object;[[BIIIIII)I")
                && (m.access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC)) == (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC)));
    }

    @Test
    void anotherBuildOfTheModIsLeftAlone() {
        ClassNode node = wall(40);
        int size = node.methods.get(0).instructions.size();
        assertTrue(new TownWallPatcher().patch(node, "1.7.10").isEmpty());
        assertEquals(size, node.methods.get(0).instructions.size());
        assertEquals(List.of(), List.copyOf(new TownWallPatcher().targets("1.12.2")));
    }
}
