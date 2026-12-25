package org.kylepitcock.legacyconnector.extras.twins;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The pairing rules of version_twins (no game). */
class VersionTwinsTest {
    @Test
    void sharedAndRenamedNamesPairAndKeptApartRowsDoNot() {
        List<String[]> rows = VersionTwins.readRenamed();
        assertTrue(rows.size() >= 3, "the table is on the classpath");
        Set<String> older = Set.of("arcane worktable", "thaumonomicon", "crucible", "only old");
        Set<String> newer = Set.of("arcane workbench", "thaumonomicon", "crucible", "only new");
        Map<String, String> m = VersionTwins.matches(older, newer, rows, "thaumcraft", "thaumcraft");
        assertEquals(Map.of("arcane worktable", "arcane workbench", "thaumonomicon", "thaumonomicon", "crucible", "crucible"), m);
        VersionTwins.removeKeptApart(m, rows, "thaumcraft", "thaumcraft");
        assertFalse(m.containsKey("thaumonomicon"));
        assertEquals(2, m.size());
    }

    @Test
    void otherModsRowsDoNotApply() {
        Map<String, String> m = VersionTwins.matches(Set.of("arcane worktable"), Set.of("arcane workbench"), VersionTwins.readRenamed(), "othermod", "othermod");
        assertTrue(m.isEmpty());
    }

    @Test
    void langFilesAndIds() {
        Map<String, String> lang = new HashMap<>();
        VersionTwins.parseLang("# c\nitem.foo.name=Foo\ntile.bar.name=Bar=Baz\nitem.foo.name=Second\n\n", lang);
        assertEquals("Foo", lang.get("item.foo.name"));
        assertEquals("Bar=Baz", lang.get("tile.bar.name"));
        assertEquals("thaumcraft", VersionTwins.baseId("Thaumcraft_l1710"));
        assertEquals("a.b.Main", VersionTwins.baseClass("legacyconnector_relocated.v1_7_10.a.b.Main"));
    }
}
