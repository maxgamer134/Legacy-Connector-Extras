package org.kylepitcock.legacyconnector.extras.thaumcraft;

import net.minecraft.server.ReloadableServerResources;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/** Hands {@link Tc4ModernAspects} the server's recipes each time data packs have loaded and their tags are bound. */
final class ModernAspectsEvents {
    private static volatile ReloadableServerResources resources;

    private ModernAspectsEvents() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> resources = event.getServerResources());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (TagsUpdatedEvent event) -> {
            ReloadableServerResources loaded = resources;
            if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD || loaded == null) return;
            var registries = event.getRegistryAccess();
            Tc4ModernAspects.recipesChanged(() -> new ModernRecipes(loaded.getRecipeManager(), registries));
        });
    }
}
