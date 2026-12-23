package org.kylebeep.legacyconnector.extras.create;

import java.util.List;
import net.minecraft.server.packs.PackType;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;
import org.kylebeep.legacyconnector.extras.machines.MachineHub;
import org.kylebeep.legacyconnector.extras.pack.MemoryPack;

/**
 * Create's crushing wheels and heated mixer learn the legacy machines' recipes ({@code machine_recipes}' hub: Thermal Expansion's Pulverizer and
 * Induction Smelter, RotaryCraft's Grinder, and the ore dictionary's ore/ingot -> dust rules), as recipes in an Extras data pack. Recipes Create or
 * another mod already ships for the same input (crushing, milling) or output (mixing) are left alone.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (MIT): {@code compat/create/CreateCrushing}, {@code CreateAlloying}. Needs Legacy
 * Connector's addon API 0.4. Not carried over: the fork's {@code CreateCompat} movement checks (they patch the core's block hosting).
 */
public final class CreateMachineRecipesFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "create_machine_recipes";
    }

    @Override
    public String description() {
        return "Create's crushing wheels and heated mixer learn the legacy machines' crushing and alloy recipes.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("create");
    }

    @Override
    public void onLegacyLoadComplete() {
        MachineHub.run();
    }

    /** The pack is filled when the server's data packs are read (after every legacy mod loaded), so it follows the hub. */
    @Override
    public void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        event.addRepositorySource(consumer -> {
            MemoryPack pack = new MemoryPack("legacyconnector_extras_create", "Legacy Connector Extras: legacy machine recipes for Create", PackType.SERVER_DATA);
            CreateRecipes.write(pack);
            consumer.accept(pack.toPack());
        });
    }
}
