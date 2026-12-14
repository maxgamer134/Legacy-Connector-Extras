package org.kylepitcock.legacyconnector.extras;

import java.util.List;

/**
 * One switchable feature of Extras. Every feature class is listed in {@link Features#ALL}; the config spec, the README table and the
 * unit test are all driven from that list, so a feature without a config key cannot exist.
 */
public interface ExtrasFeature {
    /** Config key (lower_snake_case), unique. Appears in {@code legacyconnector_extras-common.toml} under {@code [features]}. */
    String key();

    /** One line for the config comment and the README table. */
    String description();

    /** Whether the feature is on after a fresh install (it still needs its {@link #requiredMods()}). */
    default boolean defaultEnabled() {
        return true;
    }

    /** Mod ids that must be installed (legacy or modern) for the feature to do anything; empty means none needed. */
    default List<String> requiredMods() {
        return List.of();
    }

    /** Whether changing the switch needs a game restart (said in the config comment and the README). */
    default boolean needsRestart() {
        return true;
    }

    /**
     * Offers generated data or resource packs ({@code AddPackFindersEvent}, once per pack type). Called only when the feature is active.
     * Config values are readable here: the config loads before the pack repositories are built.
     */
    default void addPacks(net.neoforged.neoforge.event.AddPackFindersEvent event) {}

    /**
     * Called once in Legacy Connector's INTER_MOD phase (API 0.4: after the legacy mods' init, before their inter-mod messages are delivered),
     * when the feature is active: send messages to legacy mods with {@code imc}. Never called by an older Legacy Connector.
     */
    default void onLegacyInterMod(org.kylepitcock.legacyconnector.api.LegacyImc imc) {}

    /** Called once at LOAD_COMPLETE when the feature is enabled and its required mods are present; never called otherwise. */
    default void onLegacyLoadComplete() {}

    /** NeoForge's {@code FMLCommonSetupEvent} (both sides), when the feature is active: register game-bus listeners here. */
    default void commonSetup() {}

    /** NeoForge's {@code FMLClientSetupEvent} (client only), when the feature is active. */
    default void clientSetup() {}

    /** NeoForge's {@code RegisterCapabilitiesEvent}, when the feature is active (registries are complete). */
    default void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {}

    /** The feature's own options, defined in section {@code options.<key>} of the config file (read them with {@link ExtrasConfig#option}). */
    default void defineOptions(net.neoforged.neoforge.common.ModConfigSpec.Builder builder) {}
}
