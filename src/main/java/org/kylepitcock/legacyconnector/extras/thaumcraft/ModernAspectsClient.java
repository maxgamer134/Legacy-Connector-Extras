package org.kylepitcock.legacyconnector.extras.thaumcraft;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.common.NeoForge;

/** On a server the client works from the recipes the server sent; in single player both sides are one game and share the server's. */
final class ModernAspectsClient {
    private ModernAspectsClient() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((RecipesUpdatedEvent event) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.hasSingleplayerServer() || mc.getConnection() == null) return;
            var registries = mc.getConnection().registryAccess();
            Tc4ModernAspects.recipesChanged(() -> new ModernRecipes(event.getRecipeManager(), registries));
        });
    }
}
