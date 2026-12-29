package org.kylebeep.legacyconnector.extras.chromaticraft;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.kylebeep.legacyconnector.extras.chromaticraft.patch.CaveCrystalPatcher;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class CaveCrystalPatcherTest {
    private static MethodNode draws(String name, int points) {
        MethodNode m = new MethodNode(Opcodes.ACC_PRIVATE, name, "()V", null, null);
        for (int i = 0; i < points; i++) m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "Tess", "addVertexWithUV", "(DDDDD)V", false);
        m.visitInsn(Opcodes.RETURN);
        return m;
    }

    private static ClassNode renderer(int base) {
        ClassNode node = new ClassNode();
        node.name = CaveCrystalPatcher.RENDERER;
        MethodNode world = new MethodNode(Opcodes.ACC_PUBLIC, "renderWorldBlock", "(Lw/IBlockAccess;IIILb/Block;ILr/RenderBlocks;)Z", null, null);
        world.visitInsn(Opcodes.ICONST_0);
        world.visitVarInsn(Opcodes.ISTORE, 37);
        world.visitInsn(Opcodes.ICONST_1);
        world.visitInsn(Opcodes.IRETURN);
        node.methods.add(world);
        for (String spike : List.of("renderSpike", "renderXAngledSpike", "renderZAngledSpike")) node.methods.add(draws(spike, 36));
        node.methods.add(draws("renderBase", base));
        return node;
    }

    private static List<String> calls(MethodNode m) {
        return StreamSupport.stream(m.instructions.spliterator(), false).filter(MethodInsnNode.class::isInstance).map(i -> ((MethodInsnNode) i).name).toList();
    }

    @Test
    void theRendererAsksForTheSurfaceAndTurnsEveryPoint() {
        ClassNode node = renderer(48);
        assertEquals(1, new CaveCrystalPatcher().patch(node, "1.7.10").size());
        assertEquals(List.of("hangs", "above", "done"), calls(node.methods.get(0)));
        assertEquals(List.of("point", "x", "y", "z", "u", "v", "addVertexWithUV"), calls(node.methods.get(4)).subList(0, 7));
        assertEquals(48 * 7, calls(node.methods.get(4)).size());
    }

    @Test
    void anotherShapeOfTheRendererIsLeftAlone() {
        ClassNode node = renderer(47);
        assertTrue(new CaveCrystalPatcher().patch(node, "1.7.10").isEmpty());
        assertTrue(calls(node.methods.get(0)).isEmpty());
        assertEquals(Set.of("addVertexWithUV"), Set.copyOf(calls(node.methods.get(1))));
    }

    @Test
    void theGeneratorAsksTheHook() {
        ClassNode node = new ClassNode();
        node.name = CaveCrystalPatcher.GENERATOR;
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, "generate", "()V", null, null);
        m.visitMethodInsn(Opcodes.INVOKESTATIC, CaveCrystalPatcher.GENERATOR, "canGenerateAt", "(Lw/World;III)Z", false);
        m.visitInsn(Opcodes.POP);
        m.visitInsn(Opcodes.RETURN);
        node.methods.add(m);
        assertEquals(1, new CaveCrystalPatcher().patch(node, "1.7.10").size());
        MethodInsnNode call = (MethodInsnNode) StreamSupport.stream(m.instructions.spliterator(), false).filter(MethodInsnNode.class::isInstance).findFirst().get();
        assertEquals("(Ljava/lang/Object;IIILjava/lang/Class;)Z", call.desc);
        assertTrue(call.owner.endsWith("/CaveCrystals"));
    }

    @Test
    void theFloorComesFirstThenTheCeilingThenAWall() {
        assertEquals(0, CrystalTurn.surface(d -> true));
        assertEquals(1, CrystalTurn.surface(d -> d != 0));
        assertEquals(4, CrystalTurn.surface(d -> d >= 4));
        assertEquals(0, CrystalTurn.surface(d -> false));
    }

    private static double[] turned(int surface, double x, double y, double z) {
        CrystalTurn.to(surface);
        CrystalTurn.point(x, y, z, 0, 0);
        double[] p = {CrystalTurn.x(), CrystalTurn.y(), CrystalTurn.z()};
        CrystalTurn.done();
        return p;
    }

    @Test
    void aWallCrystalStandsOnItsWallAndIsNotMirrored() {
        for (int wall = 2; wall < 6; wall++) {
            double sx = wall == 4 ? -0.5 : wall == 5 ? 0.5 : 0, sz = wall == 2 ? -0.5 : wall == 3 ? 0.5 : 0;
            // the middle of the floor and of the ceiling
            double[] foot = turned(wall, 0.5, 0, 0.5), tip = turned(wall, 0.5, 1, 0.5);
            assertArrayEquals(new double[] {0.5 + sx, 0.5, 0.5 + sz}, foot, 1e-9, wall + " foot");
            assertArrayEquals(new double[] {0.5 - sx, 0.5, 0.5 - sz}, tip, 1e-9, wall + " tip");
            double[] o = turned(wall, 0, 0, 0), a = turned(wall, 1, 0, 0), b = turned(wall, 0, 1, 0), c = turned(wall, 0, 0, 1);
            double[][] m = new double[3][3];
            for (int i = 0; i < 3; i++) {
                m[0][i] = a[i] - o[i];
                m[1][i] = b[i] - o[i];
                m[2][i] = c[i] - o[i];
            }
            double det = m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
                    + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
            assertEquals(1, det, 1e-9, wall + ": a mirrored crystal would show its inside");
        }
        assertArrayEquals(new double[] {0.1, 0.2, 0.3}, turned(0, 0.1, 0.2, 0.3), 0);
        assertArrayEquals(new double[] {0.1, 0.2, 0.3}, turned(1, 0.1, 0.2, 0.3), 0);
    }

    @Test
    void aCrystalOnAWallDoesNotJoinTheOneAbove() {
        CrystalTurn.to(2);
        assertFalse(CrystalTurn.above(true));
        CrystalTurn.done();
        assertTrue(CrystalTurn.above(true));
        assertFalse(CrystalTurn.above(false));
    }
}
