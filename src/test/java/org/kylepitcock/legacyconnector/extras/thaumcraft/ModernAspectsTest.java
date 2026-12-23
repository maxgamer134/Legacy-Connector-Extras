package org.kylepitcock.legacyconnector.extras.thaumcraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylepitcock.legacyconnector.extras.thaumcraft.patch.ModernAspectsPatcher;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

class ModernAspectsTest {
    /** The aspects of Thaumcraft 4.2.3.5 ({@code thaumcraft.api.aspects.Aspect}). */
    private static final Set<String> ASPECTS = Set.of("AIR", "EARTH", "FIRE", "WATER", "ORDER", "ENTROPY", "VOID", "LIGHT", "WEATHER", "MOTION", "COLD",
            "CRYSTAL", "LIFE", "POISON", "ENERGY", "EXCHANGE", "METAL", "DEATH", "FLIGHT", "DARKNESS", "SOUL", "HEAL", "TRAVEL", "ELDRITCH", "MAGIC", "AURA",
            "TAINT", "SLIME", "PLANT", "TREE", "BEAST", "FLESH", "UNDEAD", "MIND", "SENSES", "MAN", "CROP", "MINE", "TOOL", "HARVEST", "WEAPON", "ARMOR",
            "HUNGER", "GREED", "CRAFT", "CLOTH", "MECHANISM", "TRAP");
    private static final String MANAGER = "thaumcraft/common/lib/crafting/ThaumcraftCraftingManager";
    private static final String DESC = "(Lnet/minecraft/item/ItemStack;)Lthaumcraft/api/aspects/AspectList;";

    @TempDir
    Path game;

    @Test
    void theTableNamesOnlyRealAspectsAndNewItems() {
        Map<String, Map<String, Integer>> table = AspectTable.values();
        Set<String> old = AspectTable.oldNames();
        assertTrue(old.contains("stone_slab") && old.contains("sugar") && !old.contains("granite"));
        assertEquals(Map.of("EARTH", 2), table.get("granite"));
        assertTrue(table.containsKey("light_blue_concrete") && table.containsKey("dead_horn_coral_fan") && table.containsKey("arms_up_pottery_sherd"));
        table.forEach((item, aspects) -> {
            assertTrue(ASPECTS.containsAll(aspects.keySet()), item + " " + aspects);
            assertTrue(aspects.values().stream().allMatch(n -> n > 0 && n <= AspectTable.CAP), item);
            assertFalse(old.contains(item), item + " is an item of 1.7.10: Thaumcraft decides");
        });
    }

    @Test
    void recipesCountAsInThaumcraft() {
        assertEquals(Map.of("terra", 3), AspectTable.perResult(Map.of("terra", 8), 2)); // 8 * 0.75 / 2
        assertEquals(Map.of("terra", 2), AspectTable.perResult(Map.of("terra", 12, "ignis", 1), 4)); // 2.25 and 0.19
        assertEquals(Map.of("terra", 1), AspectTable.perResult(Map.of("terra", 6, "ignis", 3), 6), "slabs: rounded away, one point stays");
        assertEquals(Map.of("terra", 64), AspectTable.perResult(Map.of("terra", 900), 1));
        assertEquals(Map.of(), AspectTable.perResult(Map.of(), 1));
        assertTrue(AspectTable.better(Map.of("terra", 1), null) && AspectTable.better(Map.of("terra", 1), Map.of("terra", 2)));
        assertFalse(AspectTable.better(Map.of(), null));
    }

    @Test
    void thaumcraftsOwnRecipeWalkKeepsTheOriginalMethod() {
        ModernAspectsPatcher p = new ModernAspectsPatcher();
        p.configure(game);
        assertTrue(p.targets("1.7.10").contains(MANAGER) && p.targets("1.12.2").isEmpty());
        ClassNode node = new ClassNode();
        node.version = Opcodes.V1_6;
        node.name = MANAGER;
        node.superName = "java/lang/Object";
        MethodNode ask = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "getObjectTags", DESC, null, null);
        ask.instructions.add(new InsnNode(Opcodes.ACONST_NULL));
        ask.instructions.add(new InsnNode(Opcodes.ARETURN));
        MethodNode walk = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "generateTags", DESC, null, null);
        walk.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        walk.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MANAGER, "getObjectTags", DESC, false));
        walk.instructions.add(new InsnNode(Opcodes.ARETURN));
        node.methods.addAll(List.of(ask, walk));

        assertEquals(1, p.patch(node, "1.7.10").size());
        assertEquals(List.of(ModernAspectsPatcher.ORIGINAL), calls(walk));
        assertEquals(ModernAspectsPatcher.ORIGINAL, ask.name);
        MethodNode entry = node.methods.stream().filter(m -> m.name.equals("getObjectTags")).findFirst().orElseThrow();
        assertEquals(List.of(ModernAspectsPatcher.ORIGINAL, "answer"), calls(entry));
        assertEquals(List.of(), p.patch(node, "1.7.10"), "a second pass changes nothing");
    }

    @Test
    void aListWithOnlyTheNullAspectIsEmpty() {
        assertFalse(AspectTable.any(new Object[0]));
        assertFalse(AspectTable.any(new Object[] {null}), "what Thaumcraft stores for an item it found nothing for");
        assertTrue(AspectTable.any(new Object[] {null, "terra"}));
    }

    @Test
    void theSwitchTurnsThePatchOff() throws Exception {
        Files.createDirectories(game.resolve("config"));
        Files.writeString(game.resolve("config/legacyconnector_extras-common.toml"), "[features]\nthaumcraft_modern_aspects = false\n");
        ModernAspectsPatcher p = new ModernAspectsPatcher();
        p.configure(game);
        assertEquals(Set.of(), p.targets("1.7.10"));
    }

    private static List<String> calls(MethodNode m) {
        List<String> out = new java.util.ArrayList<>();
        for (AbstractInsnNode i : m.instructions) if (i instanceof MethodInsnNode c) out.add(c.name);
        return out;
    }
}
