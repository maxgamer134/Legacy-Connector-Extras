package org.kylebeep.legacyconnector.extras.thaumcraft.patch;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.kylebeep.legacyconnector.api.loader.LegacyClassPatcher;
import org.kylebeep.legacyconnector.extras.patching.ExtrasSwitch;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Thaumcraft 4's {@code ThaumcraftCraftingManager.getObjectTags}, which everything that asks for an item's aspects goes through (scanning,
 * the crucible, the furnaces, the deconstruction table, tooltips), hands its result to {@code Tc4ModernAspects.answer}, which fills in only
 * an empty one. The original body moves unchanged to {@link #ORIGINAL}; Thaumcraft's own recipe walk keeps calling that, so what it works out
 * for an item is not touched by an answer given here. Only the JDK, ASM and the loader API (it runs in the loader).
 */
public final class ModernAspectsPatcher implements LegacyClassPatcher {
    public static final String KEY = "thaumcraft_modern_aspects";
    public static final String ORIGINAL = "extras$getObjectTags";
    private static final String NAME = "thaumcraft/common/lib/crafting/ThaumcraftCraftingManager";
    private static final String HOOK = "org/kylebeep/legacyconnector/extras/thaumcraft/Tc4ModernAspects";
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
        return on && "1.7.10".equals(minecraftVersion) ? Set.of(NAME, "legacyconnector_relocated/v1_7_10/" + NAME, "legacyconnector_relocated/sbs_1_7_10/" + NAME) : Set.of();
    }

    @Override
    public List<String> patch(ClassNode node, String minecraftVersion) {
        MethodNode original = null;
        for (MethodNode m : node.methods) {
            if (m.name.equals(ORIGINAL)) return List.of();
            Type[] args = Type.getArgumentTypes(m.desc);
            if (m.name.equals("getObjectTags") && (m.access & Opcodes.ACC_STATIC) != 0 && args.length == 1 && args[0].getSort() == Type.OBJECT
                    && Type.getReturnType(m.desc).getSort() == Type.OBJECT) original = m;
        }
        if (original == null) return List.of();
        String list = Type.getReturnType(original.desc).getInternalName();
        MethodNode entry = new MethodNode(original.access, original.name, original.desc, original.signature,
                original.exceptions == null ? null : original.exceptions.toArray(new String[0]));
        original.name = ORIGINAL;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(node.name) && call.name.equals("getObjectTags") && call.desc.equals(original.desc)) {
                    call.name = ORIGINAL;
                }
            }
        }
        entry.instructions.add(new LdcInsnNode(Type.getObjectType(node.name)));
        entry.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        entry.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        entry.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, node.name, ORIGINAL, original.desc, false));
        entry.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "answer",
                "(Ljava/lang/Class;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false));
        entry.instructions.add(new TypeInsnNode(Opcodes.CHECKCAST, list));
        entry.instructions.add(new InsnNode(Opcodes.ARETURN));
        entry.maxStack = 3;
        entry.maxLocals = 1;
        node.methods.add(entry);
        return List.of("Items Minecraft 1.7.10 did not have get Thaumcraft aspects");
    }
}
