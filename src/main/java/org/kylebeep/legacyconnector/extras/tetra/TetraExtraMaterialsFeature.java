package org.kylebeep.legacyconnector.extras.tetra;

import java.util.List;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;
import org.kylebeep.legacyconnector.extras.Features;

/**
 * Tetra materials for other mods' hides, scales, fibres, fabrics, bones, rods and woods, and for gems and stones not named {@code x_gem}: only the
 * hand-reviewed items of {@code tetra-extra-materials.tsv} ({@link TetraExtraMaterials}). Cloth goes where Tetra takes string
 * ({@link TetraFabricModules}); parts made of a listed material get Tetra-style names ({@code tetra-variant-names.tsv}).
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (MIT): {@code TetraExtraMaterials}, {@code TetraFabricModules}, {@code TetraVariantNames}.
 */
public final class TetraExtraMaterialsFeature implements ExtrasFeature {
    static final String KEY = "tetra_extra_materials";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String description() {
        return "Tetra materials for a hand-reviewed list of other mods' hides, scales, fibres, cloth, bones, rods, woods, gems and stones.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("tetra");
    }

    @Override
    public void addPacks(AddPackFindersEvent event) {
        // one pack holds both material features; the metals feature writes it when it is on
        if (!Features.active(TetraMaterialsFeature.KEY)) TetraPack.addPacks(event);
    }
}
