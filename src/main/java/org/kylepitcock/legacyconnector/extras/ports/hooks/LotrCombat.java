/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/LotrCombat.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import org.kylepitcock.legacyconnector.api.LegacyItems;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC (The Lord of the Rings Mod, Legacy 36.15): LOTR melee combat fitted to 1.21's attack cooldown, as the hand port did
 * ({@code compat.lotr.modernCombat}, default on). 1.7.10 LOTR had its own hard player cooldown (its server net handler dropped an attack
 * until 15 / speed-factor ticks had passed) and its own reach (its entity renderer's mouse-over); neither runs under Legacy Connector, so
 * every LOTR weapon swung like a fist with no cooldown. Its client half (LOTRAttackTiming: swallowed clicks, its own meter, a slowed swing)
 * did run, on top of the vanilla cooldown; with this on it is switched off ({@link #attackTimingPlayer}). A LOTR melee weapon
 * (LOTRWeaponStats.isMeleeWeapon) gets:
 * <ul>
 *   <li>attack damage 1 less than in 1.7.10, as 1.9 did to vanilla swords, so LOTR weapons keep their place against vanilla ones;</li>
 *   <li>attack speed 1.6 x its LOTR speed factor (a factor-1 sword swings like a vanilla sword; dagger 1.5, spear 0.833, battleaxe 0.75,
 *       hammer and polearm 0.667, pike and lance 0.5), with vanilla's partial damage for early hits;</li>
 *   <li>interaction range +3 x (reach factor - 1) (spear 4.5, pike 6).</li>
 * </ul>
 * Knockback, NPC weapon damage and the 1.7.10 sword block are left as LOTR runs them.
 */
public final class LotrCombat {
    private static final ResourceLocation REACH_ID = ResourceLocation.fromNamespaceAndPath("legacyconnector", "lotr_weapon_reach");
    /** The player's base attack speed: the modifier makes the total 1.6 x the factor. */
    private static final double PLAYER_ATTACK_SPEED = 4.0D;

    private record Stats(boolean melee, float speed, float reach, boolean fitted) {}

    private static final Stats NONE = new Stats(false, 1F, 1F, false);
    private static final Map<Item, Stats> STATS = new ConcurrentHashMap<>();
    private static volatile Class<?> weaponStats;

    private LotrCombat() {}

    /**
     * LOTRAttackTiming.doAttackTiming's read of the client player: null (LOTR then resets its timer) while LOTR weapons use 1.21's cooldown, so
     * LOTR's own timer neither swallows attack clicks nor draws its meter or slows the swing on top of the vanilla cooldown.
     */
    public static Object attackTimingPlayer(Object player) {
        return PortOptions.lotrModernCombat() ? null : player;
    }

    /** Called at the end of LOTRWeaponStats' static initializer (its tables are filled then). */
    public static synchronized void install(Class<?> stats) {
        if (weaponStats != null || stats == null || !PortOptions.lotrModernCombat()) return;
        weaponStats = stats;
        NeoForge.EVENT_BUS.addListener(LotrCombat::onModifiers);
    }

    private static void onModifiers(ItemAttributeModifierEvent event) {
        net.minecraft.world.item.ItemStack modern = event.getItemStack();
        if (modern.isEmpty()) return;
        Stats s = STATS.computeIfAbsent(modern.getItem(), item -> stats(modern));
        if (!s.melee) return;
        double damage = Double.NaN;
        for (ItemAttributeModifiers.Entry e : event.getModifiers()) {
            if (e.attribute().equals(Attributes.ATTACK_DAMAGE) && e.modifier().id().equals(Item.BASE_ATTACK_DAMAGE_ID)) damage = e.modifier().amount();
        }
        if (!Double.isNaN(damage) && !s.fitted) {
            event.replaceModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, Math.max(0, damage - 1), AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        event.replaceModifier(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, 1.6D * s.speed - PLAYER_ATTACK_SPEED, AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND);
        if (s.reach != 1F) {
            event.replaceModifier(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(REACH_ID, 3.0D * (s.reach - 1F), AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
    }

    /** The LOTR stats of a stack's item, or NONE for an item that is not one of LOTR's (its stats are per item, not per stack). */
    private static Stats stats(net.minecraft.world.item.ItemStack modern) {
        Class<?> stats = weaponStats;
        Object legacy = Mc.V1_7_10.stack(modern.copyWithCount(1));
        Object item = Mc.item(legacy);
        if (stats == null || item == null || item.getClass().getClassLoader() != stats.getClassLoader()
                || !item.getClass().getName().startsWith("lotr.")) return NONE;
        Class<?>[] arg = {Mc.V1_7_10.cls("net.minecraft.item.ItemStack")};
        if (!Boolean.TRUE.equals(Reflect.invoke(stats, "isMeleeWeapon", arg, legacy))) return NONE;
        float speed = ((Number) Reflect.invoke(stats, "getMeleeSpeed", arg, legacy)).floatValue();
        float reach = ((Number) Reflect.invoke(stats, "getMeleeReachFactor", arg, legacy)).floatValue();
        // a LOTR sword already lost the 1 damage at registration (items.modernCombat, ItemBridge): it is not taken twice
        boolean fitted = Mc.V1_7_10.is(item, "net.minecraft.item.ItemSword") && !Double.isNaN(LegacyItems.attackSpeed(item));
        return new Stats(true, speed > 0 ? speed : 1F, reach > 0 ? reach : 1F, fitted);
    }
}
