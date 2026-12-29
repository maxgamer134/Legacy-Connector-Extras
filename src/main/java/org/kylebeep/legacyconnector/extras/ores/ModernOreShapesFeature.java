package org.kylebeep.legacyconnector.extras.ores;

import java.nio.charset.StandardCharsets;
import net.minecraft.server.packs.PackType;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;
import org.kylebeep.legacyconnector.extras.pack.MemoryPack;

/** The ores of old mods look as varied as the game's own do since 1.17: see {@link OreShapes}. */
public final class ModernOreShapesFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "modern_ore_shapes";
    }

    @Override
    public String description() {
        return "Ores of old mods that are recolours of one of the game's old ores look like today's: each gets the pattern of one of the game's "
                + "ores now, in its own colours and rock. One pattern per kind of ore: tin looks the same in every mod, in deepslate and at every start"
                + ". Ores a mod drew itself (amber, gems, crystals) stay.";
    }

    @Override
    public void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        MemoryPack pack = new MemoryPack("legacyconnector_extras/ore_shapes", "Legacy Connector Extras: ore patterns", PackType.CLIENT_RESOURCES);
        pack.put("assets/minecraft/atlases/blocks.json", "{\"sources\":[{\"type\":\"legacyconnector_extras:ore_shapes\"}]}".getBytes(StandardCharsets.UTF_8));
        event.addRepositorySource(packs -> packs.accept(pack.toPack()));
    }
}
