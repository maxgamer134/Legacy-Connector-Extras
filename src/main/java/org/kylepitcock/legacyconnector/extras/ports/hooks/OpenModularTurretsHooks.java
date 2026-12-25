/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/OpenModularTurretsHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC: runtime side of the OpenModularTurrets fixes ({@code loader/.../compat/ports/OpenModularTurretsFixes}). Legacy objects come in
 * and go out as {@code Object} (see {@code patching/HookCalls}).
 */
public final class OpenModularTurretsHooks {
    private static final Mc MC = Mc.V1_7_10;
    private static final String STACK = "net.minecraft.item.ItemStack";
    private static final Map<Object, Volley> VOLLEYS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<Object> POTATO_SHOTS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final ConcurrentHashMap<String, Method> STATICS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, Method> RENDER = new ConcurrentHashMap<>();

    private OpenModularTurretsHooks() {}

    /** The ammo a turret drew for one volley, fired in order. */
    private static final class Volley {
        final List<Object> drawn = new ArrayList<>(4);
        int fired;
    }

    // ------------------------------------------------------------------ concealment

    /** TurretHead.concealmentChecks: the shared block bounds stay as they are (each head's box comes from {@link #headBounds}). */
    public static void dropSharedBounds(Object block, float x1, float y1, float z1, float x2, float y2, float z2) {}

    /** BlockAbstractTurretHead.setBlockBoundsBasedOnState: no box while this head is concealed, the head's usual box otherwise. */
    public static void headBounds(Object self, Object world, int x, int y, int z) {
        if (concealed(world == null ? null : Mc.call(world, "getTileEntity", x, y, z))) Mc.call(self, "setBlockBounds", 0F, 0F, 0F, 0F, 0F, 0F);
        else Mc.call(self, "setBlockBounds", 0.2F, 0.0F, 0.2F, 0.8F, 1.0F, 0.8F);
    }

    private static boolean concealed(Object tile) {
        if (tile == null) return false;
        try {
            return Reflect.field(tile.getClass(), "shouldConceal").getBoolean(tile);
        } catch (IllegalAccessException | IllegalStateException e) {
            return false;
        }
    }

    /** The grenade launcher's renderer: draws only while the head is not concealed, like every other head's renderer. */
    public static void renderUnlessConcealed(Object renderer, Object tile, double x, double y, double z, float partial) {
        if (concealed(tile)) return;
        Method m = RENDER.computeIfAbsent(renderer.getClass(), cls -> {
            try {
                Method found = cls.getDeclaredMethod("omt$renderTileEntityAt", MC.cls("net.minecraft.tileentity.TileEntity"), double.class, double.class, double.class, float.class);
                found.setAccessible(true);
                return found;
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException(e);
            }
        });
        invoke(m, renderer, tile, x, y, z, partial);
    }

    // ------------------------------------------------------------------ scattershot

    /** TurretHead.updateEntity, at requiresAmmo(): a new volley. */
    public static boolean beginVolley(boolean requiresAmmo, Object head) {
        VOLLEYS.remove(head);
        return requiresAmmo;
    }

    /** One ammo draw of the volley. */
    public static Object drawn(Object stack, Object head) {
        if (stack != null) VOLLEYS.computeIfAbsent(head, h -> new Volley()).drawn.add(stack);
        return stack;
    }

    /** The volley fires when anything was drawn (it gave up when only the last draw failed). */
    public static Object anyDrawn(Object last, Object head) {
        if (last != null) return last;
        Volley v = VOLLEYS.get(head);
        return v == null || v.drawn.isEmpty() ? null : v.drawn.get(0);
    }

    /** The fire loop's last index: one shot per item drawn (the upgrade count when nothing was drawn: turrets without ammo). */
    public static int volleyBound(int upgrades, Object head) {
        Volley v = VOLLEYS.get(head);
        return v == null || v.drawn.isEmpty() ? upgrades : v.drawn.size() - 1;
    }

    /** The ammo of the next shot of the volley. */
    public static Object nextAmmo(Object last, Object head) {
        Volley v = VOLLEYS.get(head);
        if (v == null || v.fired >= v.drawn.size()) return last;
        return v.drawn.get(v.fired++); // the volley stays until the next one: the loop's bound still reads it
    }

    // ------------------------------------------------------------------ hits, power, particles

    /** Rocket, general branch: players are handled by the player branch (which spares trusted players and the owner). */
    public static boolean rocketHit(Object target, Object source, float damage) {
        if (MC.is(target, "net.minecraft.entity.player.EntityPlayer")) return false;
        return Mc.callBool(target, "attackEntityFrom", source, damage);
    }

    /** Redstone reactor: draws a redstone block from the base only when its 9x power fits. */
    public static Object reactorFromBase(Object base, Object wanted) {
        if (!reactorRoom(base)) return null;
        return callStatic(base.getClass().getClassLoader(), "openmodularturrets.util.TurretHeadUtil", "useSpecificItemStackBlockFromBase",
                new Class<?>[] {turretBase(base), MC.cls(STACK)}, base, wanted);
    }

    /** Redstone reactor: draws a redstone block from the inventory expanders only when its 9x power fits. */
    public static Object reactorFromExpanders(Object world, Object wanted, Object base) {
        if (!reactorRoom(base)) return null;
        return callStatic(base.getClass().getClassLoader(), "openmodularturrets.util.TurretHeadUtil", "getSpecificItemFromInvExpanders",
                new Class<?>[] {MC.cls("net.minecraft.world.World"), MC.cls(STACK), turretBase(base)}, world, wanted, base);
    }

    private static boolean reactorRoom(Object base) {
        if (!MC.is(base, "cofh.api.energy.IEnergyHandler")) return true;
        int gen = ((Number) callStatic(base.getClass().getClassLoader(), "openmodularturrets.handler.ConfigHandler", "getRedstoneReactorAddonGen",
                new Class<?>[0])).intValue();
        Object unknown = MC.stat("net.minecraftforge.common.util.ForgeDirection", "UNKNOWN");
        return gen * 9 <= Mc.callInt(base, "getMaxEnergyStored", unknown) - Mc.callInt(base, "getEnergyStored", unknown);
    }

    private static Class<?> turretBase(Object base) {
        for (Class<?> c = base.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals("openmodularturrets.tileentity.turretbase.TurretBase")) return c;
        }
        throw new IllegalStateException("not a turret base: " + base.getClass().getName());
    }

    /** LaserRenderer: the dust at the bolt's world position (it was given the render offset from the camera). */
    public static void laserDust(Object world, String name, double rx, double ry, double rz, double vx, double vy, double vz, Object bolt) {
        net.minecraft.world.entity.Entity e = world == null ? null : Mc.entity(bolt); // the bolt's posX/Y/Z are its modern entity's
        if (e == null) return;
        Mc.call(world, "spawnParticle", name, e.getX(), e.getY(), e.getZ(), vx, vy, vz);
    }

    /** Teleporter turret: the portal burst the block's randomDisplayTick drew, sent from the server to the players around. */
    public static void teleportBurst(Object block, int flag, Object tile) {
        if (!MC.is(tile, "net.minecraft.tileentity.TileEntity")) return;
        Object world = Mc.call(tile, "getWorldObj");
        net.minecraft.server.level.ServerLevel level = world == null || Mc.isRemote(world) ? null : MC.serverLevel(world);
        if (level == null) return;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL, Mc.getInt(tile, "xCoord") + 0.5, Mc.getInt(tile, "yCoord") + 0.5,
                Mc.getInt(tile, "zCoord") + 0.5, 26, 1.0, 1.0, 1.0, 0.1);
    }

    // ------------------------------------------------------------------ owner, tint, recipes, GUI

    /** /omtchangeowner: the owner is the player's UUID (when the server knows the name) and the name is kept as the owner name. */
    public static void changeOwner(Object base, String name) {
        String owner = name;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.getProfileCache() != null) {
            var profile = server.getProfileCache().get(name);
            if (profile.isPresent()) owner = profile.get().getId().toString();
        }
        Reflect.call(base, "setOwner", String.class, owner);
        Reflect.call(base, "setOwnerName", String.class, name);
    }

    /** Camouflaged turret base: the camouflage block's colour (grass and leaves are tinted). */
    public static int camoTint(Object self, Object world, int x, int y, int z) {
        Object te = world == null ? null : Mc.call(world, "getTileEntity", x, y, z);
        if (te == null) return 0xFFFFFF;
        Object camo;
        try {
            camo = Reflect.get(te, "camoStack");
        } catch (IllegalStateException e) {
            return 0xFFFFFF;
        }
        Object item = MC.is(camo, STACK) ? Mc.item(camo) : null;
        if (item == null) return 0xFFFFFF;
        Object block = MC.callStatic("net.minecraft.block.Block", "getBlockFromItem", item);
        if (block == null || block == self || !Mc.callBool(block, "renderAsNormalBlock")) return 0xFFFFFF;
        return Mc.callInt(block, "colorMultiplier", world, x, y, z);
    }

    /** RecipeHandler: the private computer-integration option of ConfigHandler. */
    public static boolean computerIntegration(Class<?> configHandler) {
        try {
            return Reflect.field(configHandler, "shouldDoComputerIntegration").getBoolean(null);
        } catch (IllegalAccessException | IllegalStateException e) {
            return false;
        }
    }

    /** ConfigureGui.keyTyped: Escape is not typed into the name field; it closes the screen. */
    public static boolean typingInto(Object field, int key) {
        return Mc.callBool(field, "isFocused") && key != 1;
    }

    // ------------------------------------------------------------------ potato cannon

    public static void markPotato(Object shot) {
        if (shot != null) POTATO_SHOTS.add(shot);
    }

    /** DisposableTurretProjectile.onImpact: a potato cannon's shot uses the potato cannon's damage. */
    public static int shotDamage(int disposable, Object shot) {
        if (!POTATO_SHOTS.contains(shot)) return disposable;
        Object setting = callStatic(shot.getClass().getClassLoader(), "openmodularturrets.handler.ConfigHandler", "getPotatoCannonTurretSettings", new Class<?>[0]);
        if (setting == null) return disposable;
        try {
            Method m = setting.getClass().getMethod("getDamage");
            return ((Number) m.invoke(setting)).intValue();
        } catch (ReflectiveOperationException e) {
            return disposable;
        }
    }

    // ------------------------------------------------------------------ helpers

    private static Object callStatic(ClassLoader loader, String cls, String name, Class<?>[] params, Object... args) {
        Method m = STATICS.computeIfAbsent(cls + '#' + name + java.util.Arrays.toString(params), k -> {
            try {
                Method found = Class.forName(cls, false, loader).getDeclaredMethod(name, params);
                found.setAccessible(true);
                return found;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        return invoke(m, null, args);
    }

    private static Object invoke(Method m, Object self, Object... args) {
        try {
            return m.invoke(self, args);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error r) throw r;
            throw new IllegalStateException(e.getCause());
        }
    }
}
