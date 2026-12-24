package org.kylebeep.legacyconnector.extras.chromaticraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.kylebeep.legacyconnector.extras.chromaticraft.patch.PylonTagPatcher;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class PylonTagPatcherTest {
    private static final String SHAPE = "Reika/DragonAPI/Instantiable/Data/BlockStruct/FilledBlockArray";

    private static ClassNode node(String name, String... comparing) {
        ClassNode node = new ClassNode();
        node.name = name;
        for (String method : comparing) {
            MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, method, "(L" + SHAPE + ";)V", null, null);
            m.visitVarInsn(Opcodes.ALOAD, 1);
            m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, SHAPE, "matchInWorld", "()Z", false);
            m.visitInsn(Opcodes.POP);
            m.visitInsn(Opcodes.RETURN);
            node.methods.add(m);
        }
        return node;
    }

    private static List<String> calls(ClassNode node) {
        return node.methods.stream().flatMap(m -> StreamSupport.stream(m.instructions.spliterator(), false))
                .filter(MethodInsnNode.class::isInstance).map(i -> ((MethodInsnNode) i).name).toList();
    }

    @Test
    void bothTriggersCompareWithTheTags() {
        ClassNode stone = node(PylonTagPatcher.STONE, "triggerAddCheck", "triggerBreakCheck");
        assertEquals(1, new PylonTagPatcher().patch(stone, "1.7.10").size());
        assertEquals(List.of("matches", "matches"), calls(stone));
    }

    @Test
    void thePylonLooksAtItself() {
        ClassNode pylon = node(PylonTagPatcher.PYLON, "validateMultiblock");
        MethodNode update = new MethodNode(Opcodes.ACC_PUBLIC, "updateEntity", "(Lw/World;IIII)V", null, null);
        update.visitInsn(Opcodes.RETURN);
        pylon.methods.add(update);
        assertEquals(1, new PylonTagPatcher().patch(pylon, "1.7.10").size());
        assertEquals(List.of("matches", "tick"), calls(pylon));
    }

    @Test
    void anotherShapeOfTheClassesIsLeftAlone() {
        for (ClassNode node : List.of(node(PylonTagPatcher.STONE, "triggerAddCheck"), node(PylonTagPatcher.PYLON, "validateMultiblock"))) {
            assertTrue(new PylonTagPatcher().patch(node, "1.7.10").isEmpty());
            assertEquals(List.of("matchInWorld"), calls(node));
        }
    }
}
