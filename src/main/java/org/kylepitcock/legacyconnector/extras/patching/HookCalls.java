package org.kylepitcock.legacyconnector.extras.patching;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * The calls a class patch puts into a legacy mod's code that lead to Extras' own game-time classes (the hooks). A patch writes them with the
 * types of the code it changes: the layer's legacy Minecraft classes and the mod's own. Extras' hooks name neither (they use only the public
 * addon API), so they take and return those objects as {@code Object}. {@link #erase} turns every such call into that form after a patch:
 * each object type of the descriptor other than the JDK's and Extras' own (legacy Minecraft classes, the mod's, libraries' such as netty's)
 * becomes {@code Object} (an array of them an array of {@code Object}), and a call whose return
 * type was erased is followed by a {@code CHECKCAST} to the type the patched code expects. So each patch keeps describing the mod's code in
 * its own types and only the hook side is untyped. Primitive, JDK and Extras' own types stay as they are.
 *
 * <p>Runs in the loader with the patchers: the JDK and ASM only.
 */
public final class HookCalls {
    /** Internal-name prefix of Extras' classes: calls to these are hook calls. */
    public static final String EXTRAS = "org/kylepitcock/legacyconnector/extras/";
    private static final Type OBJECT = Type.getObjectType("java/lang/Object");

    private HookCalls() {}

    /** Erases the descriptors of the calls into Extras in every method of {@code node}; the number of calls changed. */
    public static int erase(ClassNode node) {
        int changed = 0;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESTATIC || !call.owner.startsWith(EXTRAS)) continue;
                String erased = erase(call.desc);
                if (erased.equals(call.desc)) continue;
                Type expected = Type.getReturnType(call.desc);
                call.desc = erased;
                // CHECKCAST leaves the stack depth and the verifier's type after the call as they were: no frame or maximum changes
                if (!Type.getReturnType(erased).equals(expected)) m.instructions.insert(call, new TypeInsnNode(Opcodes.CHECKCAST, expected.getInternalName()));
                changed++;
            }
        }
        return changed;
    }

    /** A method descriptor with every object type but the JDK's and Extras' erased to {@code Object}. */
    public static String erase(String methodDesc) {
        Type[] args = Type.getArgumentTypes(methodDesc);
        for (int i = 0; i < args.length; i++) args[i] = erase(args[i]);
        return Type.getMethodDescriptor(erase(Type.getReturnType(methodDesc)), args);
    }

    private static Type erase(Type t) {
        if (t.getSort() == Type.OBJECT) return kept(t.getInternalName()) ? t : OBJECT;
        if (t.getSort() == Type.ARRAY && t.getElementType().getSort() == Type.OBJECT && !kept(t.getElementType().getInternalName())) {
            return Type.getType("[".repeat(t.getDimensions()) + OBJECT.getDescriptor());
        }
        return t;
    }

    /** JDK classes and Extras' own: the hooks name these. */
    private static boolean kept(String internalName) {
        return internalName.startsWith("java/") || internalName.startsWith(EXTRAS);
    }
}
