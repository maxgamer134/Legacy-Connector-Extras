package org.kylebeep.legacyconnector.extras.sable;

import java.util.List;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/**
 * Sable's ship storage is used by one thread at a time ({@code SableStorageLockMixin}): with an add-on that saves ships on a thread of its own, two
 * threads changed its unsynchronized cache at once and the game froze.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): {@code mixin/compat/SableRegionCacheLockMixin}.
 */
public final class SableSaveLockFeature implements ExtrasFeature {
    /** Set once while the game starts, before any world exists: a lock only some threads take would be none. */
    public static boolean on;

    @Override
    public String key() {
        return "sable_save_lock";
    }

    @Override
    public String description() {
        return "Sable ships are saved and loaded by one thread at a time, against a freeze after assembling a ship with an add-on that saves ships on "
                + "a thread of its own. Sable alone does not need it. Off by default.";
    }

    /** Off: in a game with Sable alone nothing went wrong without the lock; only two threads at once, which takes such an add-on, broke the storage. */
    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public List<String> requiredMods() {
        return List.of("sable");
    }

    @Override
    public void commonSetup() {
        on = true;
    }
}
