package org.kylebeep.legacyconnector.extras.enderio;

import java.util.Locale;
import java.util.Map;

/** 1.7.10 entity names (what Ender IO's Soul Binder stores) as 1.12.2 entity ids. Its own class so it loads without the game (its unit test). */
final class SoulNames {
    /** Vanilla names 1.12.2 changed beyond their spelling. */
    private static final Map<String, String> VANILLA = Map.ofEntries(
            Map.entry("PigZombie", "zombie_pigman"), Map.entry("LavaSlime", "magma_cube"), Map.entry("WitherBoss", "wither"),
            Map.entry("MushroomCow", "mooshroom"), Map.entry("SnowMan", "snowman"), Map.entry("Ozelot", "ocelot"),
            Map.entry("EntityHorse", "horse"));

    private SoulNames() {}

    /** {@code CaveSpider} is {@code minecraft:cave_spider}; a mod's {@code TwilightForest.Naga} is {@code twilightforest:naga}. */
    static String id(String legacy) {
        String mapped = VANILLA.get(legacy);
        if (mapped != null) return "minecraft:" + mapped;
        int dot = legacy.indexOf('.');
        if (dot > 0) return legacy.substring(0, dot).toLowerCase(Locale.ROOT) + ":" + snake(legacy.substring(dot + 1));
        return "minecraft:" + snake(legacy);
    }

    private static String snake(String name) {
        return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }
}
