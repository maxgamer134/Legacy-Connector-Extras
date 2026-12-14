package org.kylepitcock.legacyconnector.extras.ports.patch;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.kylepitcock.legacyconnector.extras.patching.ExtrasSwitch;
import org.kylepitcock.legacyconnector.extras.patching.HookCalls;
import org.kylepitcock.legacyconnector.api.loader.LegacyClassPatcher;
import org.objectweb.asm.tree.ClassNode;

/**
 * The port fixes as a Legacy Connector class patcher (loader API 1.0): runs in the loader, while the 1.7.10 jars are translated. Loaded in
 * the loader's own class loader, so this package uses only the loader API ({@code org.kylepitcock.legacyconnector.api.loader}), ASM and the JDK. Obeys the Extras config file
 * ({@code enabled} and {@code features.port_fixes}) as it is on disk when the game starts.
 */
public final class PortPatcher implements LegacyClassPatcher {
    private final Map<String, List<PortFix>> byClass = new HashMap<>();
    private volatile boolean on = true;

    public PortPatcher() {
        for (PortFix fix : Registry.all()) byClass.computeIfAbsent(fix.owner(), k -> new ArrayList<>()).add(fix);
    }

    @Override
    public String id() {
        return "port_fixes";
    }

    @Override
    public void configure(Path gameDirectory) {
        on = ExtrasSwitch.enabled(gameDirectory.resolve("config").resolve(ExtrasSwitch.CONFIG), id());
    }

    @Override
    public Set<String> targets(String minecraftVersion) {
        return on && "1.7.10".equals(minecraftVersion) ? byClass.keySet() : Set.of();
    }

    @Override
    public List<String> patch(ClassNode node, String minecraftVersion) {
        List<PortFix> fixes = byClass.get(node.name);
        if (fixes == null) return List.of();
        List<String> notes = new ArrayList<>();
        for (PortFix fix : fixes) {
            try {
                if (fix.apply(node)) notes.add(fix.note());
            } catch (RuntimeException e) {
                notes.add("A fix of " + node.name + " was skipped (" + e + ")");
            }
        }
        HookCalls.erase(node); // the hooks take and return legacy objects as Object
        return notes;
    }
}
