package org.kylebeep.legacyconnector.extras;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.kylebeep.legacyconnector.extras.patching.HookCalls;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * Extras uses only the public Legacy Connector addon API ({@code org.kylebeep.legacyconnector.api}, with its {@code api.loader} part for the
 * class patchers): no class of the version twins, the port fixes, the Thaumcraft merge or what they share names a class of the main mod outside
 * it, and none names one of the legacy Minecraft classes the main mod hosts ({@code legacyconnector.v1_7_10...}). Read from the compiled
 * classes, so every reference counts: types, descriptors, signatures, class constants and annotations. Strings (the legacy names a class patch
 * matches in a mod's code) are not references.
 */
class PublicApiOnlyTest {
    private static final String EXTRAS = "org/kylebeep/legacyconnector/extras/";
    /** The packages of these features (and what they share), each with everything below it. */
    private static final List<String> PACKAGES = List.of("twins/", "ports/", "thaumcraft/", "chromaticraft/", "patching/", "legacy/", "enderio/", "smeltery/",
            "witchery/", "groups/");

    /** The service file is found by the API class's full name: under another one Legacy Connector loads the jar and applies no patch at all. */
    @Test
    void theClassPatchersAreFound() {
        Set<String> found = new TreeSet<>();
        java.util.ServiceLoader.load(org.kylebeep.legacyconnector.api.loader.LegacyClassPatcher.class).stream()
                .forEach(p -> found.add(p.type().getSimpleName()));
        assertTrue(found.containsAll(Set.of("PortPatcher", "ThaumcraftMergePatcher", "ModernAspectsPatcher", "PylonTagPatcher",
                "CaveCrystalPatcher",                 "TownWallPatcher")), "found: " + found);
    }

    @Test
    void usesOnlyThePublicApi() throws IOException, URISyntaxException {
        Path base = Path.of(HookCalls.class.getProtectionDomain().getCodeSource().getLocation().toURI()); // the main classes
        Set<String> bad = new TreeSet<>();
        int classes = 0;
        for (String pkg : PACKAGES) {
            Path dir = base.resolve(EXTRAS + pkg);
            assertTrue(Files.isDirectory(dir), "compiled package " + dir);
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path f : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                    classes++;
                    String name = base.relativize(f).toString().replace('\\', '/');
                    try (InputStream in = Files.newInputStream(f)) {
                        new ClassReader(in).accept(new ClassRemapper(new ClassWriter(0), new Remapper() {
                            @Override
                            public String map(String internalName) {
                                if (!allowed(internalName)) bad.add(name + " -> " + internalName);
                                return internalName;
                            }
                        }), 0);
                    }
                }
            }
        }
        assertTrue(classes > 90, "found the classes: " + classes);
        assertEquals(Set.of(), bad);
    }

    /** Legacy Connector's public API and Extras' own classes; never the main mod's other classes nor its hosted legacy classes. */
    static boolean allowed(String internalName) {
        if (internalName.startsWith("legacyconnector/")) return false;
        if (!internalName.startsWith("org/kylebeep/legacyconnector/")) return true;
        if (internalName.startsWith(EXTRAS)) return true;
        return internalName.startsWith("org/kylebeep/legacyconnector/api/") && !internalName.startsWith("org/kylebeep/legacyconnector/api/internal/");
    }

    @Test
    void theRuleItself() {
        assertTrue(allowed("org/kylebeep/legacyconnector/api/LegacyAccess"));
        assertTrue(allowed("org/kylebeep/legacyconnector/api/loader/LegacyClassPatcher"));
        assertTrue(allowed("net/minecraft/world/item/ItemStack"));
        assertTrue(!allowed("org/kylebeep/legacyconnector/api/internal/Convert"));
        assertTrue(!allowed("org/kylebeep/legacyconnector/loader/api/LegacyClassPatcher"));
        assertTrue(!allowed("org/kylebeep/legacyconnector/core/perf/Perf"));
        assertTrue(!allowed("legacyconnector/v1_7_10/net/minecraft/item/ItemStack"));
        assertTrue(!allowed("legacyconnector/v1_12_2/net/minecraft/entity/Entity"));
    }
}
