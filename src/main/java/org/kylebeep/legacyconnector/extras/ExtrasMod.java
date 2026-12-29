package org.kylebeep.legacyconnector.extras;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Legacy Connector Extras: optional features for Legacy Connector. The work happens in {@link ExtrasAddon} and the features' hooks. */
@Mod(ExtrasMod.ID)
public final class ExtrasMod {
    public static final String ID = "legacyconnector_extras";
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras");

    public ExtrasMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, ExtrasConfig.SPEC);
        modBus.addListener((AddPackFindersEvent event) -> {
            for (ExtrasFeature f : Features.ALL) {
                if (Features.active(f)) f.addPacks(event);
            }
        });
        modBus.addListener((FMLCommonSetupEvent event) -> each(ExtrasFeature::commonSetup));
        modBus.addListener((RegisterCapabilitiesEvent event) -> each(f -> f.registerCapabilities(event)));
        // always registered (optional on both sides), so the network handshake does not depend on the feature switches
        modBus.addListener(org.kylebeep.legacyconnector.extras.ports.hooks.PortFxPayload::register);
        modBus.addListener(org.kylebeep.legacyconnector.extras.chromaticraft.CrystalSurfacePayload::register);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ExtrasClient.register(container);
            modBus.addListener((FMLClientSetupEvent event) -> each(ExtrasFeature::clientSetup));
        }
    }

    /** Runs a hook of every active feature; a feature that fails is logged and the others go on. */
    private static void each(java.util.function.Consumer<ExtrasFeature> hook) {
        for (ExtrasFeature f : Features.ALL) {
            if (!Features.active(f)) continue;
            try {
                hook.accept(f);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Feature {} failed and is skipped: {}", f.key(), e.toString());
            }
        }
    }
}
