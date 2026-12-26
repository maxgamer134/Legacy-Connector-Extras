package org.kylebeep.legacyconnector.extras.ores;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import org.kylebeep.legacyconnector.extras.ExtrasMod;

/** Client only: makes the atlas source of {@link ModernOreShapesFeature} known to the game. */
public final class OreShapeSprites {
    private OreShapeSprites() {}

    public static void register(RegisterSpriteSourceTypesEvent event) {
        OreShapeSource.type = event.register(ResourceLocation.fromNamespaceAndPath(ExtrasMod.ID, "ore_shapes"), OreShapeSource.CODEC);
    }
}
