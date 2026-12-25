package org.kylebeep.legacyconnector.extras.tinkers;

import java.util.List;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.kylebeep.legacyconnector.api.LegacyImc;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/**
 * Tinkers' Construct 1.7.10 tool materials for other mods' metals and gems, sent through Tinkers' own IMC API ({@link TinkersMetals}). Off by
 * default: Tinkers keeps only its own materials and those its add-ons send.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (MIT): {@code TinkersMetals1710}. Needs Legacy Connector's addon API 0.4.
 */
public final class TinkersMetalsFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "tinkers_metals";
    }

    @Override
    public String description() {
        return "Tinkers' Construct 1.7.10 tool materials for other mods' metals and gems (sent through Tinkers' own IMC messages).";
    }

    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public List<String> requiredMods() {
        return List.of("TConstruct");
    }

    @Override
    public void onLegacyInterMod(LegacyImc imc) {
        TinkersMetals.send(imc);
    }

    @Override
    public void addPacks(AddPackFindersEvent event) {
        TinkersMetals.addPacks(event);
    }
}
