package org.kylebeep.legacyconnector.extras.groups;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.kylebeep.legacyconnector.api.LegacyItemGroups;
import org.kylebeep.legacyconnector.api.LegacyItemGroups.Grouped;
import org.kylebeep.legacyconnector.api.LegacyItemGroups.Listed;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Groups for EMI's list that no old mod and no pack named, found by {@link ItemGroups}; Reliable EMI folds them. */
public final class ItemGroupsFeature implements ExtrasFeature {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Groups");

    @Override
    public String key() {
        return "item_groups";
    }

    @Override
    public String description() {
        return "With EMI and Reliable EMI, long rows of old mods' items fold into one entry of EMI's list each: items with five or more stacks that differ only in what they hold "
                + "(cable facades), and, where the pack has no NEI file of groups, forms of many materials (gears, dense plates) and kinds of one item (coloured candles). "
                + "The search still finds every item. Each group can be turned off in Reliable EMI.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("emi");
    }

    @Override
    public void onLegacyLoadComplete() {
        try {
            LegacyItemGroups.findWith(ItemGroupsFeature::find);
        } catch (LinkageError e) {
            LOG.warn("item_groups needs a newer Legacy Connector; EMI's list stays as it is");
        }
    }

    static List<LegacyItemGroups.Group> find(List<Listed> items, boolean fileOfPack) {
        List<ItemGroups.Entry> entries = new ArrayList<>(items.size());
        Set<String> taken = new HashSet<>(), byTag = new HashSet<>();
        for (Listed item : items) {
            String id = item.id().toString();
            if (item.grouped() == Grouped.BY_PACK) taken.add(id);
            if (item.grouped() == Grouped.BY_TAG) byTag.add(id);
            List<String> names = item.kindOf() == null ? List.of() : item.stacks().stream().map(s -> s.getHoverName().getString()).toList();
            entries.add(new ItemGroups.Entry(id, item.kindOf(), names, item.oreNames()));
        }
        List<ItemGroups.Group> found = new ArrayList<>(ItemGroups.stacks(entries, taken));
        if (!fileOfPack) {
            taken.addAll(byTag); // what Reliable EMI groups itself (ingots, dusts) is left to it
            found.addAll(ItemGroups.forms(entries, taken));
            found.addAll(ItemGroups.kinds(entries, taken));
        }
        return found.stream().map(g -> new LegacyItemGroups.Group(g.key(), ItemGroups.title(g.name()), g.ids().stream().map(ResourceLocation::parse).toList())).toList();
    }
}
