package org.kylebeep.legacyconnector.extras.betweenlands;

import java.lang.reflect.Array;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.api.LegacyItems;
import org.kylebeep.legacyconnector.api.LegacyOreDictionary;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.kylebeep.legacyconnector.extras.catalog.LegacyMetals;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Mirebound modifier of Tinkers' Construct 1.7.10: a valonite shard and an octine ingot in the tool station, one modifier slot, once per tool.
 * It is Tinkers' own on/off modifier class ({@code ModBoolean}) in Tinkers' own registry; the tool keeps it as {@code InfiTool.Mirebound}.
 */
final class MireboundTinkers {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Betweenlands");
    static final String KEY = "Mirebound";
    /** The picture on the tool: Tinkers' own moss (effect 4 in its {@code TinkerTools}). An index without a picture would draw none and return null. */
    private static final int MOSS_PICTURE = 4;
    private static final String DARK_AQUA = "\u00a73";

    private static final Map<Item, Boolean> TOOLS = new ConcurrentHashMap<>();
    private static volatile Class<?> toolCore;

    private MireboundTinkers() {}

    static void register() {
        toolCore = LegacyMetals.tinkers("tconstruct.library.tools.ToolCore");
        Class<?> modifier = LegacyMetals.tinkers("tconstruct.modifiers.tools.ModBoolean");
        Class<?> builder = LegacyMetals.tinkers("tconstruct.library.crafting.ModifyBuilder");
        if (toolCore == null || modifier == null || builder == null) return;
        ItemStack gem = first("gemValonite"), ingot = first("ingotOctine");
        if (gem.isEmpty() || ingot.isEmpty()) {
            LOG.warn("No valonite shard or octine ingot in the ore dictionary: Tinkers' tools get no {} modifier", KEY);
            return;
        }
        Object a = LegacyItems.toLegacy(gem, LegacyVersion.V1_7_10), b = LegacyItems.toLegacy(ingot, LegacyVersion.V1_7_10);
        Object cost = Array.newInstance(a.getClass(), 2);
        Array.set(cost, 0, a);
        Array.set(cost, 1, b);
        LegacyAccess.invokeStatic(builder, "registerModifier", LegacyAccess.newInstance(modifier, cost, MOSS_PICTURE, KEY, DARK_AQUA, KEY));
        LOG.info("Tinkers' Construct modifier {}: valonite shard + octine ingot", KEY);
    }

    private static ItemStack first(String ore) {
        List<ItemStack> stacks = LegacyOreDictionary.stacks(ore, LegacyVersion.V1_12_2);
        return stacks.isEmpty() ? ItemStack.EMPTY : stacks.get(0).copyWithCount(1);
    }

    /** Whether the item is a Tinkers' Construct 1.7.10 tool or weapon. */
    static boolean tool(ItemStack stack) {
        Class<?> core = toolCore;
        return core != null && TOOLS.computeIfAbsent(stack.getItem(),
                i -> core.isInstance(LegacyAccess.invoke(LegacyItems.toLegacy(new ItemStack(i), LegacyVersion.V1_7_10), "getItem")));
    }

    static boolean has(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains("InfiTool") && data.copyTag().getCompound("InfiTool").getBoolean(KEY);
    }
}
