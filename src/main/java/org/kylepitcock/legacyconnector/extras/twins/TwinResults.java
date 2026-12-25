package org.kylepitcock.legacyconnector.extras.twins;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The items {@link VersionTwins} paired, for code that crafts across both versions (Thaumcraft 4's recipes in Thaumcraft 6's machines): a
 * result is the newer version's item. Its own class so {@code VersionTwins} stays loadable without the game (its unit tests).
 */
public final class TwinResults {
    /** The older version's item -> the newer version's (the one recipes make). */
    private static final Map<Item, Item> NEWER = new ConcurrentHashMap<>();

    private TwinResults() {}

    static void pair(Item older, Item newer) {
        NEWER.put(older, newer);
    }

    /** The older version's item becomes the newer version's, with the same count and components; anything else is returned as it is. */
    public static ItemStack result(ItemStack stack) {
        if (stack == null || stack.isEmpty() || NEWER.isEmpty()) return stack;
        Item newer = NEWER.get(stack.getItem());
        return newer == null ? stack : new ItemStack(newer.builtInRegistryHolder(), stack.getCount(), stack.getComponentsPatch());
    }
}
