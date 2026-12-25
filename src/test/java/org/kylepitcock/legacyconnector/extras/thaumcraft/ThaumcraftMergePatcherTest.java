package org.kylepitcock.legacyconnector.extras.thaumcraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylepitcock.legacyconnector.extras.thaumcraft.patch.ThaumcraftMergePatcher;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;

class ThaumcraftMergePatcherTest {
    @TempDir
    Path game;

    @Test
    void targetsBothVersionsAndTheirRelocatedCopies() {
        ThaumcraftMergePatcher p = new ThaumcraftMergePatcher();
        p.configure(game);
        assertTrue(p.targets("1.7.10").contains("thaumcraft/common/lib/research/PlayerKnowledge"));
        assertTrue(p.targets("1.7.10").contains("legacyconnector_relocated/sbs_1_7_10/thaumcraft/common/tiles/TileFluxScrubber"));
        assertTrue(p.targets("1.12.2").contains("thaumcraft/common/tiles/crafting/TileCrucible"));
        assertEquals(0, p.targets("1.6.4").size());
    }

    /** A target class without the methods the patches look for is left as it is (no notes, no exception). */
    @Test
    void classesWithoutTheHookedCodeAreUntouched() {
        ThaumcraftMergePatcher p = new ThaumcraftMergePatcher();
        p.configure(game);
        for (String version : List.of("1.7.10", "1.12.2")) {
            for (String name : p.targets(version)) {
                ClassNode node = new ClassNode();
                node.version = Opcodes.V1_8;
                node.access = Opcodes.ACC_PUBLIC;
                node.name = name;
                node.superName = "java/lang/Object";
                MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, "unrelated", "()V", null, null);
                m.instructions.add(new InsnNode(Opcodes.RETURN));
                node.methods.add(m);
                assertEquals(List.of(), p.patch(node, version), name);
                assertEquals(1, node.methods.size(), name);
            }
        }
    }

    @Test
    void configSwitchTurnsItOff() throws IOException {
        Files.createDirectories(game.resolve("config"));
        Files.writeString(game.resolve("config/legacyconnector_extras-common.toml"), "enabled = true\n[features]\n  thaumcraft_merge = false # off\n",
                StandardCharsets.UTF_8);
        ThaumcraftMergePatcher p = new ThaumcraftMergePatcher();
        p.configure(game);
        assertEquals(0, p.targets("1.7.10").size());
        assertEquals(0, p.targets("1.12.2").size());
    }
}
