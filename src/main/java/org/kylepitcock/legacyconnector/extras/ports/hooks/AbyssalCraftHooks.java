/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/AbyssalCraftHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.kylepitcock.legacyconnector.api.LegacyEntities;
import org.kylepitcock.legacyconnector.api.LegacyVersion;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/** MOD-SPECIFIC: runtime side of the AbyssalCraft fixes ({@code loader/.../compat/ports/AbyssalCraftFixes}). */
public final class AbyssalCraftHooks {
    private static final String MOD = "com.shinoow.abyssalcraft.";
    /** Sacthoth's tracking range (registerEntityWithEgg(..., 80, 3, true)). */
    private static final double SACTHOTH_RANGE = 80.0D;

    private static final Mc MC = Mc.V1_7_10;
    private static final String PLAYER = "net.minecraft.entity.player.EntityPlayer";
    private static final String STACK = "net.minecraft.item.ItemStack";

    private AbyssalCraftHooks() {}

    // ------------------------------------------------------------------ Sacthoth

    /**
     * EntitySacthoth.attackEntityFrom: the immunity line ("Sacthoth: ...") goes from the server to every player within his tracking range and
     * to the attacker. 1.7.10 printed it on the client only, so the explosion line never showed.
     */
    public static void sacthothText(String key, Object self, Object source) {
        Entity sacthoth = Mc.entity(self);
        if (sacthoth == null) return;
        Object world = MC.world(sacthoth.level());
        if (world == null || Mc.isRemote(world)) return;
        Object message = Mc.call(MC.make("net.minecraft.util.ChatComponentText", "Sacthoth: "), "appendSibling",
                MC.make("net.minecraft.util.ChatComponentTranslation", key, new Object[0]));
        Object attacker = source == null ? null : Mc.call(source, "getEntity");
        boolean attackerTold = false;
        for (Player modern : sacthoth.level().players()) {
            Object player = MC.legacy(modern);
            if (!MC.is(player, PLAYER)) continue;
            if (player == attacker || modern.distanceToSqr(sacthoth) <= SACTHOTH_RANGE * SACTHOTH_RANGE) {
                Mc.call(player, "addChatMessage", message);
                if (player == attacker) attackerTold = true;
            }
        }
        if (!attackerTold && MC.is(attacker, PLAYER)) Mc.call(attacker, "addChatMessage", message);
    }

    // ------------------------------------------------------------------ Remnant

    private static final Map<Object, Object> REMNANT_TARGET = Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * EntityRemnant: an angry remnant added a new nearest-target task on every tick (2400 of them per anger). It keeps one: the first, or a
     * new one when the class it targets changed.
     */
    public static void remnantAddTarget(Object tasks, int priority, Object task, Object remnant) {
        Object old = REMNANT_TARGET.get(remnant);
        if (old != null && targetClass(old) == targetClass(task)) return;
        if (old != null) Mc.call(tasks, "removeTask", old);
        REMNANT_TARGET.put(remnant, task);
        Mc.call(tasks, "addTask", priority, task);
    }

    /** EntityRemnant calming down: removes the target task it really added (1.7.10 removed a fresh instance, which removed nothing). */
    public static void remnantRemoveTarget(Object tasks, Object ignored, Object remnant) {
        Object old = REMNANT_TARGET.remove(remnant);
        if (old != null) Mc.call(tasks, "removeTask", old);
    }

    private static Object targetClass(Object task) {
        try {
            return Reflect.get(task, "targetClass");
        } catch (RuntimeException e) {
            return task.getClass();
        }
    }

    // ------------------------------------------------------------------ Coralium arrow

    private static volatile boolean arrowListener;

    /** EntityCoraliumArrow.onUpdate: the arrow moves once per tick (the vanilla pass); its plague comes from the damage listener. */
    public static void coraliumArrowTick() {
        if (arrowListener) return;
        synchronized (AbyssalCraftHooks.class) {
            if (arrowListener) return;
            arrowListener = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(AbyssalCraftHooks::coraliumArrowHit);
        }
    }

    private static void coraliumArrowHit(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        var direct = e.getSource().getDirectEntity();
        if (direct == null || e.getEntity().level().isClientSide()) return;
        Object arrow = LegacyEntities.existing(direct, LegacyVersion.V1_7_10);
        if (arrow == null || !arrow.getClass().getName().equals(MOD + "common.entity.EntityCoraliumArrow")) return;
        Object victim = MC.legacy(e.getEntity());
        Class<?> living = MC.find("net.minecraft.entity.EntityLivingBase");
        if (living == null || !living.isInstance(victim)) return;
        try {
            ClassLoader loader = arrow.getClass().getClassLoader();
            Method coralium = loader.loadClass(MOD + "common.util.EntityUtil").getMethod("isEntityCoralium", living);
            if ((Boolean) coralium.invoke(null, victim)) return;
            Object potion = loader.loadClass(MOD + "AbyssalCraft").getField("Cplague").get(null);
            int id = potion.getClass().getField("id").getInt(potion);
            Mc.call(victim, "addPotionEffect", MC.make("net.minecraft.potion.PotionEffect", id, 100));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // AbyssalCraft without these members: no plague
        }
    }

    // ------------------------------------------------------------------ Crystallizer

    /** TileEntityCrystallizer.canCrystallize: both outputs must take their result (same item, damage and tags, within the stack limit). */
    public static boolean crystallizerCanRun(Object tile) {
        Object[] slots = (Object[]) Reflect.get(tile, "crystallizerItemStacks");
        if (slots == null || slots.length < 4 || slots[0] == null) return false;
        Object[] out = crystallizerResult(tile, slots[0]);
        if (out == null || out.length == 0 || out[0] == null) return false;
        int limit = Mc.callInt(tile, "getInventoryStackLimit");
        return fits(slots[2], out[0], limit) && fits(slots[3], out.length > 1 ? out[1] : null, limit);
    }

    private static boolean fits(Object slot, Object add, int limit) {
        if (add == null || slot == null) return true;
        if (!Mc.callBool(slot, "isItemEqual", add) || !Boolean.TRUE.equals(MC.callStatic(STACK, "areItemStackTagsEqual", slot, add))) return false;
        int sum = Mc.count(slot) + Mc.count(add);
        return sum <= limit && sum <= Mc.callInt(slot, "getMaxStackSize");
    }

    private static Object[] crystallizerResult(Object tile, Object input) {
        try {
            Class<?> recipes = tile.getClass().getClassLoader().loadClass(MOD + "api.recipe.CrystallizerRecipes");
            Object instance = recipes.getMethod("instance").invoke(null);
            return (Object[]) recipes.getMethod("getCrystallizationResult", MC.cls(STACK)).invoke(instance, input);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static boolean crystallizerFuel(Object container, Object stack) {
        try {
            return (Boolean) container.getClass().getClassLoader().loadClass(MOD + "common.blocks.tile.TileEntityCrystallizer")
                    .getMethod("isItemFuel", MC.cls(STACK)).invoke(null, stack);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** ContainerCrystallizer.transferStackInSlot with its four machine slots (1.7.10 used the furnace's three: slot 3 counted as the player's). */
    public static Object crystallizerTransfer(Object container, Object player, int index) {
        return transfer(container, player, index, 4, 2, (i, stack) -> i == 0 ? crystallizerResult(container, stack) != null
                : crystallizerFuel(container, stack));
    }

    /** ContainerMaterializer.transferStackInSlot with its 20 machine slots (bag, Necronomicon, 18 outputs; 1.7.10 used the furnace's numbers). */
    public static Object materializerTransfer(Object container, Object player, int index) {
        return transfer(container, player, index, 20, 2, (i, stack) -> Mc.callBool(slot(container, i), "isItemValid", stack));
    }

    private interface Accepts {
        boolean test(int slot, Object stack);
    }

    /** The container's {@code inventorySlots} (a real field of the legacy Container). */
    private static List<?> slots(Object container) {
        return (List<?>) Mc.get(container, "inventorySlots");
    }

    private static Object slot(Object container, int index) {
        return Mc.call(container, "getSlot", index);
    }

    /**
     * A machine's shift-click: machine slots {@code [0, machine)}, of which {@code [firstOutput, machine)} are outputs, then the player's 27 + 9
     * slots. Outputs and inputs go to the player; the player's stacks go to the first input that accepts them, else between inventory and hotbar.
     */
    private static Object transfer(Object c, Object player, int index, int machine, int firstOutput, Accepts accepts) {
        List<?> inventorySlots = slots(c);
        if (index < 0 || index >= inventorySlots.size()) return null;
        Object slot = inventorySlots.get(index);
        if (slot == null || !Mc.callBool(slot, "getHasStack")) return null;
        Object stack = Mc.call(slot, "getStack");
        Object copy = Mc.call(stack, "copy");
        int inventoryEnd = machine + 27, end = machine + 36;
        if (index >= firstOutput && index < machine) {
            if (!merge(c, stack, machine, end, true)) return null;
            Mc.call(slot, "onSlotChange", stack, copy);
        } else if (index >= machine) {
            boolean moved = false;
            for (int i = 0; i < firstOutput && !moved; i++) {
                if (accepts.test(i, stack)) moved = merge(c, stack, i, i + 1, false);
            }
            if (!moved) {
                if (index < inventoryEnd) {
                    if (!merge(c, stack, inventoryEnd, end, false)) return null;
                } else if (!merge(c, stack, machine, inventoryEnd, false)) {
                    return null;
                }
            }
        } else if (!merge(c, stack, machine, end, false)) {
            return null;
        }
        if (Mc.count(stack) == 0) Mc.call(slot, "putStack", (Object) null);
        else Mc.call(slot, "onSlotChanged");
        if (Mc.count(stack) == Mc.count(copy)) return null;
        Mc.call(slot, "onPickupFromSlot", player, stack);
        return copy;
    }

    /** The legacy {@code Container.mergeItemStack} (protected; LegacyAccess makes it accessible, as the reflective call before did). */
    private static boolean merge(Object c, Object stack, int from, int to, boolean reverse) {
        return Mc.callBool(c, "mergeItemStack", stack, from, to, reverse);
    }

    // ------------------------------------------------------------------ Crystal Bag

    /**
     * ContainerCrystalBag.slotClick: a number-key or offhand swap that would move a crystal bag (the open one) is turned into a click on the
     * bag's own slot, which the container already refuses. Other clicks keep their slot.
     */
    public static int crystalBagSlot(int slot, int button, int mode, Object player, Object container) {
        if (mode != 2 || player == null || !MC.is(container, "net.minecraft.inventory.Container")) return slot;
        Object inv = Mc.get(player, "inventory");
        Object moved = button >= 0 && button < 9 ? Mc.call(inv, "getStackInSlot", button) : button == 40 ? offhand(player) : null;
        if (!isBag(moved)) return slot;
        Player modern = Mc.player(player);
        if (modern == null) return slot;
        int held = modern.getInventory().selected; // InventoryPlayer.currentItem
        List<?> inventorySlots = slots(container);
        for (int i = 0; i < inventorySlots.size(); i++) {
            Object s = inventorySlots.get(i);
            if (Mc.get(s, "inventory") == inv && Mc.callInt(s, "getSlotIndex") == held && isBag(Mc.call(s, "getStack"))) return i;
        }
        for (int i = 0; i < inventorySlots.size(); i++) {
            if (isBag(Mc.call(inventorySlots.get(i), "getStack"))) return i;
        }
        return slot;
    }

    private static Object offhand(Object player) {
        Player modern = Mc.player(player);
        return modern == null ? null : MC.stack(modern.getOffhandItem());
    }

    private static boolean isBag(Object stack) {
        Object item = Mc.item(stack);
        return item != null && item.getClass().getName().equals(MOD + "common.items.ItemCrystalBag");
    }
}
