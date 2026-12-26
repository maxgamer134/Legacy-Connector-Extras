package org.kylebeep.legacyconnector.extras.chromaticraft.patch;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.kylebeep.legacyconnector.api.loader.LegacyClassPatcher;
import org.kylebeep.legacyconnector.extras.patching.ExtrasSwitch;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * ChromatiCraft's {@code CrystalGenerator} asks {@code CaveCrystals} where a crystal can grow, and its {@code CrystalRenderer} asks it which surface
 * a crystal stands on and turns the points it draws ({@code CrystalTurn}). Only the JDK, ASM and the loader API (it runs in the loader).
 */
public final class CaveCrystalPatcher implements LegacyClassPatcher {
    public static final String KEY = "chromaticraft_cave_crystals_anywhere";
    public static final String GENERATOR = "Reika/ChromatiCraft/World/IWG/CrystalGenerator";
    public static final String RENDERER = "Reika/ChromatiCraft/Render/ISBRH/CrystalRenderer";
    private static final String HOOK = "org/kylebeep/legacyconnector/extras/chromaticraft/CaveCrystals";
    private static final String TURN = "org/kylebeep/legacyconnector/extras/chromaticraft/CrystalTurn";
    /** The renderer's methods that draw a crystal in the world, with the points each draws in V33a. */
    private static final Map<String, Integer> DRAWS = Map.of("renderSpike", 36, "renderXAngledSpike", 36, "renderZAngledSpike", 36, "renderBase", 48);
    /** Local variables of {@code renderWorldBlock}: whether a crystal is above, and whether it hangs from the ceiling. */
    private static final int ABOVE = 34, HANGS = 37;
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
        return on && "1.7.10".equals(minecraftVersion) ? Set.of(GENERATOR, RENDERER) : Set.of();
    }

    /** Changes a class only when every place is there: another version of the mod is never half patched. */
    @Override
    public List<String> patch(ClassNode node, String minecraftVersion) {
        return node.name.equals(GENERATOR) ? generator(node) : node.name.equals(RENDERER) ? renderer(node) : List.of();
    }

    private static List<String> generator(ClassNode node) {
        MethodNode in = null;
        MethodInsnNode call = null;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode i : m.instructions) {
                if (!(i instanceof MethodInsnNode c) || c.getOpcode() != Opcodes.INVOKESTATIC || !c.owner.equals(GENERATOR)
                        || !c.name.equals("canGenerateAt") || !c.desc.endsWith("/World;III)Z")) continue;
                if (call != null) return List.of();
                in = m;
                call = c;
            }
        }
        if (call == null) return List.of();
        in.instructions.insertBefore(call, new LdcInsnNode(Type.getObjectType(GENERATOR)));
        in.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "canGenerateAt", "(Ljava/lang/Object;IIILjava/lang/Class;)Z", false));
        in.maxStack++;
        return List.of("Cave crystals also grow from walls and ceilings");
    }

    private static List<String> renderer(ClassNode node) {
        MethodNode world = null;
        AbstractInsnNode decided = null;
        List<AbstractInsnNode> returns = new ArrayList<>();
        Map<MethodNode, List<MethodInsnNode>> points = new java.util.LinkedHashMap<>();
        for (MethodNode m : node.methods) {
            if (m.name.equals("renderWorldBlock") && m.desc.contains("/IBlockAccess;III")) {
                world = m;
                for (AbstractInsnNode i : m.instructions) {
                    if (i.getOpcode() == Opcodes.IRETURN) returns.add(i);
                    if (!(i instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ISTORE || v.var != HANGS) continue;
                    if (decided != null) return List.of();
                    decided = i;
                }
            }
            Integer expected = DRAWS.get(m.name);
            if (expected == null) continue;
            List<MethodInsnNode> draws = new ArrayList<>();
            for (AbstractInsnNode i : m.instructions) {
                if (i instanceof MethodInsnNode c && c.name.equals("addVertexWithUV") && c.desc.equals("(DDDDD)V")) draws.add(c);
            }
            if (draws.size() != expected || points.keySet().stream().anyMatch(k -> k.name.equals(m.name))) return List.of();
            points.put(m, draws);
        }
        if (decided == null || returns.isEmpty() || points.size() != DRAWS.size()) return List.of();
        points.forEach((m, draws) -> {
            for (MethodInsnNode draw : draws) {
                InsnList turn = new InsnList();
                turn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TURN, "point", "(DDDDD)V", false));
                for (String part : List.of("x", "y", "z", "u", "v")) turn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TURN, part, "()D", false));
                m.instructions.insertBefore(draw, turn);
            }
        });
        InsnList ask = new InsnList();
        ask.add(new VarInsnNode(Opcodes.ILOAD, HANGS));
        ask.add(new VarInsnNode(Opcodes.ALOAD, 1));
        for (int local = 2; local <= 4; local++) ask.add(new VarInsnNode(Opcodes.ILOAD, local));
        ask.add(new VarInsnNode(Opcodes.ALOAD, 5));
        ask.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "hangs", "(ZLjava/lang/Object;IIILjava/lang/Object;)Z", false));
        ask.add(new VarInsnNode(Opcodes.ISTORE, HANGS));
        ask.add(new VarInsnNode(Opcodes.ILOAD, ABOVE));
        ask.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TURN, "above", "(Z)Z", false));
        ask.add(new VarInsnNode(Opcodes.ISTORE, ABOVE));
        world.instructions.insert(decided, ask);
        for (AbstractInsnNode r : returns) world.instructions.insertBefore(r, new MethodInsnNode(Opcodes.INVOKESTATIC, TURN, "done", "()V", false));
        world.maxStack = Math.max(world.maxStack, 6);
        return List.of("Cave crystals are drawn on the surface they stand on");
    }
}
