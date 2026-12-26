package org.kylebeep.legacyconnector.extras;

import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client only: the in-game config screen (Mods > Legacy Connector Extras > Config). */
final class ExtrasClient {
    private ExtrasClient() {}

    static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        // always known, so that the atlas file of the feature's pack can name it
        container.getEventBus().addListener(org.kylebeep.legacyconnector.extras.ores.OreShapeSprites::register);
    }
}
