package org.kylepitcock.legacyconnector.extras.tetra.traits;

import java.util.List;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.kylepitcock.legacyconnector.extras.ExtrasFeature;
import org.kylepitcock.legacyconnector.extras.tetra.TetraPack;

/**
 * Extras' own Tetra effects on the generated materials ({@link TetraTraits}: Frostbite, Irradiated, Smiting, Vampiric, Jagged, Stonebound,
 * Regenerating, Prosperous; {@link EnergizedTools}: Energized). With the feature on, the materials of {@code tetra_materials} and
 * {@code tetra_extra_materials} carry these effects where the tuning or the hand-tuned table gives them; with it off they keep only Tetra's own.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (MIT): {@code TetraTraits}, {@code EnergizedTools}, {@code EnergyDurability} and the
 * mixin {@code ItemStackEnergyDurabilityMixin}; with Legacy Connector's API 0.4 also the traits read from Tinkers' Construct 1.7.10 materials
 * (stonebound, jagged, holy) and {@code SourceSpecials}.
 */
public final class TetraTraitsFeature implements ExtrasFeature {
    @Override
    public String key() {
        return TetraPack.TRAITS_KEY;
    }

    @Override
    public String description() {
        return "Extras' own Tetra effects for the generated materials (frostbite, smiting, vampiric, regenerating, energized tools that use Forge Energy, ...). Tools that never wear out still settle and gain.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("tetra");
    }

    @Override
    public void commonSetup() {
        TetraTraits.install();
        WearlessTools.install();
    }

    @Override
    public void registerCapabilities(RegisterCapabilitiesEvent event) {
        EnergizedTools.register(event);
    }
}
