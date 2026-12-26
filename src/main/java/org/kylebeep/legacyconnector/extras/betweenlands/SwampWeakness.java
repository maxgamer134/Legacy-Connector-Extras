package org.kylebeep.legacyconnector.extras.betweenlands;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.api.LegacyApi;
import org.kylebeep.legacyconnector.api.LegacyItems;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.kylebeep.legacyconnector.extras.tetra.traits.TetraTraits;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Betweenlands weakens foreign tools: 0.3x mining speed in its dimension, and against its mobs 0.3x knockback and 0.3x of a hit that is first
 * cut to 40 damage. Its own rule only knows {@code ItemTool}, {@code ItemSword} and {@code ItemBow} (hoes and shears are left alone), so modular
 * tools slip past. {@code OverworldItemHandler} asks two public maps of predicates: any match in {@code TOOL_WHITELIST} frees a tool, then any match
 * in {@code TOOL_BLACKLIST} weakens it. This adds one predicate to each. The mod's config lists, its {@code use_tool_weakness} switch and its game
 * rule {@code blToolWeakness} keep working.
 */
final class SwampWeakness {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Betweenlands");
    static final String MOD = "thebetweenlands";
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private SwampWeakness() {}

    static void install() {
        Class<?> handler = LegacyApi.classOf(MOD, "thebetweenlands.common.handler.OverworldItemHandler").orElse(null);
        Class<?> name = LegacyApi.minecraftClass(LegacyVersion.V1_12_2, "net.minecraft.util.ResourceLocation").orElse(null);
        if (handler == null || name == null) {
            LOG.warn("The Betweenlands' tool rules were not found: other mods' special tools stay as they are");
            return;
        }
        TetraTraits.resolve();
        put(handler, "TOOL_WHITELIST", LegacyAccess.newInstance(name, "legacyconnector_extras", "mirebound"), SwampWeakness::free);
        put(handler, "TOOL_BLACKLIST", LegacyAccess.newInstance(name, "legacyconnector_extras", "special_tools"), SwampWeakness::foreignTool);
        LOG.info("The Betweenlands' tool weakness now covers modular and other special tools; Mirebound lifts it");
    }

    @SuppressWarnings("unchecked")
    private static void put(Class<?> handler, String map, Object key, Predicate<ItemStack> rule) {
        ((Map<Object, Object>) LegacyAccess.getStatic(handler, map)).put(key, (Predicate<Object>) legacy -> test(rule, legacy));
    }

    /** Runs in every mining tick and hit: a failure leaves the tool to The Betweenlands' own rule. */
    private static boolean test(Predicate<ItemStack> rule, Object legacy) {
        try {
            ItemStack stack = LegacyItems.fromLegacy(legacy);
            return !stack.isEmpty() && rule.test(stack);
        } catch (RuntimeException | LinkageError e) {
            if (WARNED.compareAndSet(false, true)) LOG.warn("Could not check a tool for The Betweenlands", e);
            return false;
        }
    }

    /** Mirebound, or a Tetra tool whose main parts are all of the dimension's own materials (as the mod's own tools). */
    static boolean free(ItemStack stack) {
        return MireboundTinkers.has(stack) || MireboundTetra.has(stack);
    }

    static boolean foreignTool(ItemStack stack) {
        if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(MOD)) return false;
        if (stack.getItem() instanceof HoeItem || stack.getItem() instanceof ShearsItem) return false;
        return TetraTraits.modular(stack) || MireboundTinkers.tool(stack) || stack.getItem() instanceof ProjectileWeaponItem
                || digs(stack) || hits(stack);
    }

    /** Mines some blocks faster than a hand. */
    private static boolean digs(ItemStack stack) {
        var tool = stack.get(DataComponents.TOOL);
        return tool != null && tool.rules().stream().anyMatch(r -> r.speed().orElse(1F) > 1F);
    }

    /** Adds attack damage in the main hand. */
    private static boolean hits(ItemStack stack) {
        boolean[] found = {false};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE) && modifier.amount() > 0) found[0] = true;
        });
        return found[0];
    }
}
