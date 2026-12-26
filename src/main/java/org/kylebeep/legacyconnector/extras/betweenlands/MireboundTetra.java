package org.kylebeep.legacyconnector.extras.betweenlands;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.extras.tetra.OwnEffects;
import org.kylebeep.legacyconnector.extras.tetra.TetraPack;
import org.kylebeep.legacyconnector.extras.tetra.traits.TetraTraits;

/** Whether a Tetra tool is at home in The Betweenlands: a part with the Mirebound effect, or main parts of nothing but the dimension's materials. */
final class MireboundTetra {
    private static volatile Set<String> swampMaterials;

    private MireboundTetra() {}

    static boolean has(ItemStack stack) {
        if (!TetraTraits.modular(stack)) return false;
        return TetraTraits.level(stack, OwnEffects.MIREBOUND) > 0 || allFrom(variants(stack), materials());
    }

    /** The variant keys ({@code basic_blade/octine}) of the tool's main parts. */
    private static List<String> variants(ItemStack stack) {
        List<String> out = new ArrayList<>();
        for (Object module : (Object[]) LegacyAccess.invoke(stack.getItem(), "getMajorModules", stack)) {
            if (module == null) continue;
            out.add(String.valueOf(LegacyAccess.getField(LegacyAccess.invoke(module, "getVariantData", stack), "key")));
        }
        return out;
    }

    /** True when there is a part and every part's material (the variant key after its last slash) is in the set. */
    static boolean allFrom(Collection<String> variants, Set<String> materials) {
        return !variants.isEmpty() && variants.stream().allMatch(v -> materials.contains(v.substring(v.lastIndexOf('/') + 1)));
    }

    private static Set<String> materials() {
        Set<String> known = swampMaterials;
        if (known == null) {
            swampMaterials = known = TetraPack.materialItems().entrySet().stream()
                    .filter(e -> BuiltInRegistries.ITEM.getKey(e.getValue()).getNamespace().equals(SwampWeakness.MOD))
                    .map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        }
        return known;
    }
}
