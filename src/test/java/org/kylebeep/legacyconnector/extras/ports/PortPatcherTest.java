package org.kylebeep.legacyconnector.extras.ports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylebeep.legacyconnector.extras.ports.patch.PortFix;
import org.kylebeep.legacyconnector.extras.ports.patch.PortPatcher;
import org.kylebeep.legacyconnector.extras.ports.patch.Registry;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

class PortPatcherTest {
    private static final String PATCH = "org/kylebeep/legacyconnector/extras/ports/patch/";
    /** Every package that runs in the loader's class loader (the class patchers and what they share). */
    private static final List<String> LOADER_SIDE = List.of(PATCH, "org/kylebeep/legacyconnector/extras/thaumcraft/patch/",
            "org/kylebeep/legacyconnector/extras/chromaticraft/patch/",
            "org/kylebeep/legacyconnector/extras/patching/");

    /** The patch packages run in Legacy Connector's loader class loader: only the JDK, ASM, the loader API and each other. */
    @Test
    void patchPackagesUseOnlyJdkAsmAndLoaderApi() throws IOException, URISyntaxException {
        Path base = Path.of(PortPatcher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Set<String> bad = new TreeSet<>();
        int classes = 0;
        for (String pkg : LOADER_SIDE) try (Stream<Path> files = Files.list(base.resolve(pkg))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                classes++;
                try (InputStream in = Files.newInputStream(f)) {
                    new ClassReader(in).accept(new ClassRemapper(new ClassWriter(0), new Remapper() {
                        @Override
                        public String map(String name) {
                            if (!(name.startsWith("java/") || name.startsWith("org/objectweb/asm/") || LOADER_SIDE.stream().anyMatch(name::startsWith)
                                    || name.startsWith("org/kylebeep/legacyconnector/api/loader/"))) {
                                bad.add(f.getFileName() + " -> " + name);
                            }
                            return name;
                        }
                    }), 0);
                }
            }
        }
        assertTrue(classes > 30, "found the patch classes: " + classes);
        assertEquals(Set.of(), bad);
    }

    /**
     * A class without the instructions a fix looks for: no fix throws, and none edits code it did not recognise (another version of a mod is
     * never half patched). Fixes that only add a missing override to their exact class may still add it.
     */
    @Test
    void everyFixLeavesAnUnmatchedClassAlone() {
        List<PortFix> all = Registry.all();
        assertTrue(all.size() > 300, "all fixes registered: " + all.size());
        List<String> changed = new ArrayList<>();
        for (PortFix fix : all) {
            ClassNode node = new ClassNode();
            node.version = Opcodes.V1_6;
            node.access = Opcodes.ACC_PUBLIC;
            node.name = fix.owner();
            node.superName = "java/lang/Object";
            MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, "unrelated", "()V", null, null);
            m.instructions.add(new org.objectweb.asm.tree.InsnNode(Opcodes.RETURN));
            node.methods.add(m);
            try {
                fix.apply(node);
            } catch (RuntimeException e) {
                changed.add(fix.owner() + " threw " + e);
            }
            if (m.instructions.size() != 1 || m.instructions.getFirst().getOpcode() != Opcodes.RETURN) changed.add(fix.owner() + " edited unrelated code");
        }
        assertEquals(List.of(), changed);
    }

    @Test
    void obeysTheExtrasConfig(@TempDir Path game) throws IOException {
        PortPatcher p = new PortPatcher();
        p.configure(game);
        assertFalse(p.targets("1.7.10").isEmpty(), "no config file: on");
        assertTrue(p.targets("1.12.2").isEmpty(), "1.7.10 mods only");

        Path config = Files.createDirectories(game.resolve("config")).resolve("legacyconnector_extras-common.toml");
        Files.writeString(config, "enabled = true\n[features]\n\tport_fixes = false # off\n\tversion_twins = true\n");
        p.configure(game);
        assertTrue(p.targets("1.7.10").isEmpty(), "feature off");

        Files.writeString(config, "#enabled = false\nenabled = false\n[features]\n\tport_fixes = true\n");
        p.configure(game);
        assertTrue(p.targets("1.7.10").isEmpty(), "master switch off");

        Files.writeString(config, "enabled = true\n[options.port_fixes]\n\tport_fixes = false\n");
        p.configure(game);
        assertFalse(p.targets("1.7.10").isEmpty(), "only the features section counts");
    }
}
