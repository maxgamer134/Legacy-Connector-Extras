package org.kylebeep.legacyconnector.extras;

import org.kylebeep.legacyconnector.api.LegacyAddon;
import org.kylebeep.legacyconnector.api.LegacyImc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The Legacy Connector entry point: passes the legacy load phases to the features that are switched on. */
public final class ExtrasAddon implements LegacyAddon {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras");

    @Override
    public void onLegacyInterMod(LegacyImc imc) {
        each(f -> f.onLegacyInterMod(imc));
    }

    @Override
    public void onLegacyLoadComplete() {
        if (!ExtrasConfig.MASTER.get()) {
            LOG.info("Legacy Connector Extras is switched off in its config");
            return;
        }
        each(ExtrasFeature::onLegacyLoadComplete);
    }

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
