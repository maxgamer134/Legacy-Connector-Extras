package org.kylepitcock.legacyconnector.extras.patching;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

class HookCallsTest {
    private static final String STACK = "Llegacyconnector/v1_7_10/net/minecraft/item/ItemStack;";
    private static final String HOOK = "org/kylepitcock/legacyconnector/extras/ports/hooks/SomeHooks";

    @Test
    void erasesLegacyAndModTypesKeepsJdkPrimitivesAndExtras() {
        assertEquals("(Ljava/lang/Object;ILjava/lang/String;[Ljava/lang/Object;[[Ljava/lang/Object;Ljava/lang/Object;[I)Ljava/lang/Object;",
                HookCalls.erase("(" + STACK + "ILjava/lang/String;[" + STACK + "[[Lsome/mod/Thing;Lsome/mod/Thing;[I)" + STACK));
        assertEquals("(Lorg/kylepitcock/legacyconnector/extras/ports/hooks/PortFxPayload;J)V",
                HookCalls.erase("(Lorg/kylepitcock/legacyconnector/extras/ports/hooks/PortFxPayload;J)V"));
    }

    @Test
    void castsAnErasedReturnBackAndLeavesOtherCallsAlone() {
        ClassNode node = new ClassNode();
        node.name = "some/mod/Thing";
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        MethodInsnNode hook = new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "copy", "(" + STACK + ")" + STACK, false);
        MethodInsnNode untyped = new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "touch", "(Ljava/lang/Object;)V", false);
        MethodInsnNode modCall = new MethodInsnNode(Opcodes.INVOKESTATIC, "some/mod/Util", "copy", "(" + STACK + ")" + STACK, false);
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(hook);
        m.instructions.add(modCall);
        m.instructions.add(untyped);
        m.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(m);

        assertEquals(1, HookCalls.erase(node));
        assertEquals("(Ljava/lang/Object;)Ljava/lang/Object;", hook.desc);
        AbstractInsnNode cast = hook.getNext();
        assertEquals(Opcodes.CHECKCAST, cast.getOpcode());
        assertEquals("legacyconnector/v1_7_10/net/minecraft/item/ItemStack", ((TypeInsnNode) cast).desc);
        assertEquals(modCall, cast.getNext());
        assertEquals("(" + STACK + ")" + STACK, modCall.desc);
        assertEquals("(Ljava/lang/Object;)V", untyped.desc);
        assertEquals(0, HookCalls.erase(node), "erasing twice changes nothing");
    }
}
