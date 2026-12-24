/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): the LegacyJarTransformer calls of the merge patches.
 */
package org.kylebeep.legacyconnector.extras.thaumcraft.patch;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.kylebeep.legacyconnector.extras.patching.ExtrasSwitch;
import org.kylebeep.legacyconnector.extras.patching.HookCalls;
import org.kylebeep.legacyconnector.api.loader.LegacyClassPatcher;
import org.objectweb.asm.tree.ClassNode;

/**
 * Thaumcraft 4 and Thaumcraft 6 installed together are one Thaumcraft: the patches that splice Thaumcraft 4's recipes, warp, flux and research
 * into Thaumcraft 6's (and back), as a Legacy Connector class patcher (loader API 1.0). Only the JDK, ASM and the loader API here (it runs in
 * the loader). Obeys the Extras config ({@code enabled}, {@code features.thaumcraft_merge}).
 */
public final class ThaumcraftMergePatcher implements LegacyClassPatcher {
    /** Packages a side-by-side copy of a clashing library is moved under (both Thaumcrafts' {@code thaumcraft/...} packages clash). */
    private static final String[] RELOCATED = {"", "legacyconnector_relocated/v1_7_10/", "legacyconnector_relocated/v1_12_2/",
            "legacyconnector_relocated/sbs_1_7_10/", "legacyconnector_relocated/sbs_1_12_2/"};
    private static final List<String> OLD = List.of("thaumcraft/common/tiles/TileFluxScrubber", "thaumcraft/common/lib/research/PlayerKnowledge",
            "thaumcraft/common/lib/research/ResearchManager");
    private static final List<String> NEW = List.of("thaumcraft/common/container/ContainerArcaneWorkbench",
            "thaumcraft/common/container/slot/SlotCraftingArcaneWorkbench", "thaumcraft/common/tiles/crafting/TileCrucible",
            "thaumcraft/common/tiles/crafting/TileInfusionMatrix", "thaumcraft/common/lib/research/ResearchManager");
    private volatile boolean on = true;

    @Override
    public String id() {
        return "thaumcraft_merge";
    }

    @Override
    public void configure(Path gameDirectory) {
        on = ExtrasSwitch.enabled(gameDirectory.resolve("config").resolve(ExtrasSwitch.CONFIG), id());
    }

    @Override
    public Set<String> targets(String minecraftVersion) {
        if (!on) return Set.of();
        List<String> names = "1.7.10".equals(minecraftVersion) ? OLD : "1.12.2".equals(minecraftVersion) ? NEW : List.of();
        Set<String> out = new LinkedHashSet<>();
        for (String n : names) for (String prefix : RELOCATED) out.add(prefix + n);
        return out;
    }

    @Override
    public List<String> patch(ClassNode node, String minecraftVersion) {
        List<String> notes = new ArrayList<>();
        if (ArcaneTableMerge.apply(node, minecraftVersion) > 0) notes.add(ArcaneTableMerge.NOTE);
        if (WarpPoolMerge.apply(node, minecraftVersion) > 0) notes.add(WarpPoolMerge.NOTE);
        if (FluxScrubberLink.apply(node, minecraftVersion) > 0) notes.add(FluxScrubberLink.NOTE);
        if (ResearchSyncHooks.apply(node, minecraftVersion) > 0) notes.add(ResearchSyncHooks.NOTE);
        if (CrucibleInfusionMerge.apply(node, minecraftVersion) > 0) notes.add(CrucibleInfusionMerge.NOTE);
        HookCalls.erase(node); // the runtime classes take and return legacy objects as Object
        return notes;
    }
}
