package org.kylebeep.legacyconnector.extras.enderio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SoulNamesTest {
    @Test
    void oldEntityNamesBecomeNewIds() {
        assertEquals("minecraft:zombie", SoulNames.id("Zombie"));
        assertEquals("minecraft:cave_spider", SoulNames.id("CaveSpider"));
        assertEquals("minecraft:ender_dragon", SoulNames.id("EnderDragon"));
        assertEquals("minecraft:villager_golem", SoulNames.id("VillagerGolem"));
        assertEquals("minecraft:zombie_pigman", SoulNames.id("PigZombie"));
        assertEquals("minecraft:magma_cube", SoulNames.id("LavaSlime"));
        assertEquals("minecraft:ocelot", SoulNames.id("Ozelot"));
        assertEquals("twilightforest:hydra_head", SoulNames.id("TwilightForest.HydraHead"));
    }
}
