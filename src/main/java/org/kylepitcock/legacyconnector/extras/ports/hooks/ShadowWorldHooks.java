/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/ShadowWorldHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.kylepitcock.legacyconnector.api.LegacyEffects;
import org.kylepitcock.legacyconnector.api.LegacyVersion;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/** MOD-SPECIFIC: runtime side of the Shadow World fixes ({@code loader/.../compat/ports/ShadowWorldFixes}). */
public final class ShadowWorldHooks {
    /** The freeze potion's liquid colour, which the mod's renderer compares with the potion colour of a creature. */
    private static final int FREEZE_COLOR = 7842303;
    private static volatile EntityDataAccessor<List<ParticleOptions>> effectParticles;
    private static volatile boolean particlesLooked;
    /** The {@link PortFx} key of the mod's client effects. */
    static final String FX_KEY = "shadowworld";
    private static final String EFFECT_HANDLER = "jajo_11.ShadowWorld.Handlers.EffectHandler";
    private static volatile java.lang.reflect.Method spawnFx;
    private static volatile boolean spawnFxLooked;

    private static final Mc MC = Mc.V1_7_10;
    private static final String BLOCKS = "net.minecraft.init.Blocks";
    private static final String ENTITY = "net.minecraft.entity.Entity";
    private static final String LIVING = "net.minecraft.entity.EntityLivingBase";

    private ShadowWorldHooks() {}

    /** Desk: the 18-slot drawer drops too (breakBlock dropped everything else). */
    public static void dropDrawer(Object world, int x, int y, int z, Object tile) {
        if (world == null || Mc.isRemote(world) || !MC.is(tile, "net.minecraft.inventory.IInventory")) return;
        java.util.Random rand = (java.util.Random) Mc.get(world, "rand");
        for (int i = 0; i < Mc.callInt(tile, "getSizeInventory"); i++) {
            Object stack = Mc.call(tile, "getStackInSlot", i);
            if (stack == null || Mc.count(stack) <= 0) continue;
            Mc.call(tile, "setInventorySlotContents", i, null);
            double dx = rand.nextFloat() * 0.7 + 0.15, dy = rand.nextFloat() * 0.7 + 0.15, dz = rand.nextFloat() * 0.7 + 0.15;
            Object item = MC.make("net.minecraft.entity.item.EntityItem", world, x + dx, y + dy, z + dz, stack);
            if (Mc.entity(item) instanceof ItemEntity modern) modern.setPickUpDelay(10); // delayBeforeCanPickup = 10
            Mc.call(world, "spawnEntityInWorld", item);
        }
    }

    /**
     * Gamandium rune: it takes up to 1 off the table's power, but never more than its share of the other shelves' power (a negative total
     * crashed the cost roll). Shelf rules are the table's own (BOOKSHELF_OFFSETS, a power transmitter in between).
     */
    public static float gamandiumBonus(Object world, int x, int y, int z) {
        LevelAccessor level = level(world);
        if (level == null) return 0.0F;
        BlockPos rune = new BlockPos(x, y, z);
        net.minecraft.world.level.block.Block runeBlock = level.getBlockState(rune).getBlock();
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            BlockPos table = rune.subtract(offset);
            if (!(level.getBlockState(table).getBlock() instanceof EnchantingTableBlock) || !transmits(level, table, offset)) continue;
            float positive = 0.0F;
            int runes = 0;
            for (BlockPos other : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
                if (!transmits(level, table, other)) continue;
                BlockPos at = table.offset(other);
                BlockState state = level.getBlockState(at);
                if (state.getBlock() == runeBlock) {
                    runes++;
                } else if (!state.isAir()) {
                    float bonus = state.getEnchantPowerBonus(level, at);
                    if (bonus > 0) positive += bonus;
                }
            }
            return runes == 0 ? -1.0F : -Math.min(1.0F, positive / runes);
        }
        return -1.0F;
    }

    /** The level a legacy world stands for (server or client; the full level behind a world-generation region), or null. */
    private static Level level(Object world) {
        return Mc.level(world);
    }

    private static boolean transmits(LevelAccessor level, BlockPos table, BlockPos offset) {
        return level.getBlockState(table.offset(offset.getX() / 2, offset.getY(), offset.getZ() / 2)).is(BlockTags.ENCHANTMENT_POWER_TRANSMITTER);
    }

    /** Shadow bush: the berry goes to the inventory on the server only (the client got a ghost berry). */
    public static boolean serverAdd(Object inventory, Object stack, Object world) {
        return world != null && !Mc.isRemote(world) && Mc.callBool(inventory, "addItemStackToInventory", stack);
    }

    /** Weather toggler: its message is sent once, from the server. */
    public static void serverChat(Object player, Object message) {
        Entity modern = Mc.entity(player);
        if (modern != null && !modern.level().isClientSide()) Mc.call(player, "addChatMessage", message);
    }

    /** Eye: no drop when a creative player breaks it. */
    public static void eyeDrop(Object block, Object world, int x, int y, int z, int meta, int fortune, Object player) {
        if (player != null && Mc.creative(player)) return;
        Mc.call(block, "dropBlockAsItem", world, x, y, z, meta, fortune);
    }

    /** Travelling dwarf menus stay open only while the dwarf lives and is within 8 blocks. */
    public static boolean nearDwarf(Object dwarf, Object player) {
        if (!MC.is(dwarf, LIVING) || player == null || !Mc.callBool(dwarf, "isEntityAlive")) return false;
        Entity living = Mc.entity(dwarf), p = Mc.entity(player);
        if (living == null || p == null) return false;
        double dx = living.getX() - p.getX(), dy = living.getY() - p.getY(), dz = living.getZ() - p.getZ();
        return dx * dx + dy * dy + dz * dz < 64.0;
    }

    /** Twin Daggers: the recipe needs exactly one Soul Dagger (the original test was "none"). */
    public static boolean notExactlyOne(java.util.ArrayList<?> daggers) {
        return daggers.size() != 1;
    }

    /** Light in a Jar: the jar draws the Light textures that exist (Light1 to Light4), as the flying Light does. */
    public static int lightSkin(int color) {
        return color >= 2 && color <= 4 ? color : 1;
    }

    /** Light in a Jar: a freed Light gets a real skin (0 to 7); a jar set without an item held the eye colour. */
    public static int freedSkin(int skin) {
        return skin >= 0 && skin <= 7 ? skin : 0;
    }

    /** Falling Angel Portal: it lands only on a replaceable block; otherwise it drops as an item (it overwrote the block). */
    public static boolean placeOrDrop(Object world, int x, int y, int z, Object block, int meta, int flags, Object falling) {
        Object there = Mc.call(world, "getBlock", x, y, z);
        if (there == null || Mc.callBool(there, "isReplaceable", world, x, y, z)) return Mc.callBool(world, "setBlock", x, y, z, block, meta, flags);
        if (MC.is(falling, ENTITY) && !Mc.isRemote(world)) {
            Object drop = MC.make("net.minecraft.item.ItemStack", block, 1, Mc.callInt(block, "damageDropped", meta));
            Mc.call(falling, "entityDropItem", drop, 0.0F);
        }
        return false;
    }

    /** Blazure: it destroys only breakable blocks (bedrock, portal frames and command blocks have a negative hardness). */
    public static boolean blazureDestroys(Object block, Object world, int x, int y, int z, Object entity) {
        return ((Number) Mc.get(block, "blockHardness")).floatValue() >= 0.0F && Mc.callBool(block, "canEntityDestroy", world, x, y, z, entity);
    }

    /** Blazure: a picked-up item stays when only part of it fit. */
    public static void pickedUp(Object item) {
        Object stack = Mc.call(item, "getEntityItem");
        if (stack != null && Mc.count(stack) > 0) Mc.call(item, "setEntityItemStack", stack);
        else Mc.call(item, "setDead");
    }

    /** Blazure's summoned skeleton: its target is the Blazure's target when that is a living creature, else whoever hurt the Blazure. */
    public static Object livingTarget(Object target, Object self) {
        if (MC.is(target, LIVING)) return target;
        return MC.is(self, LIVING) ? Mc.call(self, "getAITarget") : null;
    }

    /** An int tag, or {@code fallback} when the tag lacks the key (a summoned entity). */
    public static int intOr(Object tag, String key, int fallback) {
        return tag != null && Mc.callBool(tag, "hasKey", key) ? Mc.callInt(tag, "getInteger", key) : fallback;
    }

    /** Crossbow bolt: an arrow hit caused by its shooter (it was DamageSource.generic: no retaliation, kill credit or drops). */
    public static Object boltSource(Object bolt, Object shooter) {
        return Mc.call(MC.make("net.minecraft.util.EntityDamageSourceIndirect", "arrow", bolt, shooter == null ? bolt : shooter), "setProjectile");
    }

    /** Crossbow bolt: a burning bolt sets its target alight, as EntityArrow does. */
    public static boolean boltHit(Object target, Object source, float damage, Object bolt) {
        if (MC.is(bolt, ENTITY) && Mc.callBool(bolt, "isBurning") && !MC.is(target, "net.minecraft.entity.monster.EntityEnderman")) {
            Mc.call(target, "setFire", 5);
        }
        return Mc.callBool(target, "attackEntityFrom", source, damage);
    }

    /** Cookie Pet: the owner toggles sitting unless holding a Golden Cookie, which feeds the pet instead. */
    public static boolean ownerToggles(Object pet, Object player, Object goldenCookie) {
        if (!Mc.callBool(pet, "func_152114_e", player)) return false;
        Object held = Mc.call(player, "getHeldItem");
        return held == null || goldenCookie == null || Mc.item(held) != goldenCookie;
    }

    /** Shadow Bucket: the filled bucket goes to the inventory or is dropped like a vanilla bucket (the fluid was lost). */
    public static boolean giveOrDrop(Object inventory, Object filled) {
        Object player = Mc.get(inventory, "player");
        if (!Mc.callBool(inventory, "addItemStackToInventory", filled) && player != null) Mc.call(player, "dropPlayerItemWithRandomChoice", filled, false);
        return true;
    }

    /** Shadow hoes: vanilla grass and dirt count as soil too. */
    public static Object matchSoil(Object shadowGrass, Object found) {
        return found == MC.stat(BLOCKS, "grass") || found == MC.stat(BLOCKS, "dirt") ? found : shadowGrass;
    }

    /** Shadow hoes: vanilla soil becomes farmland, Shadow soil Shadowfield. */
    public static Object tilledFor(Object shadowfield, Object found) {
        return found == MC.stat(BLOCKS, "grass") || found == MC.stat(BLOCKS, "dirt") ? MC.stat(BLOCKS, "farmland") : shadowfield;
    }

    /** Diary on death: it is kept in the inventory (for onPlayerClone) and taken out of the drops (each death duplicated it). */
    public static boolean keepDiary(Object inventory, Object diary, Object drop) {
        if (diary == null) return false;
        boolean kept = Mc.callBool(inventory, "addItemStackToInventory", Mc.call(diary, "copy"));
        if (kept && MC.is(drop, "net.minecraft.entity.item.EntityItem") && Mc.entity(drop) instanceof ItemEntity entity) {
            entity.setItem(net.minecraft.world.item.ItemStack.EMPTY);
        }
        return kept;
    }

    /**
     * Respawn over a quicksilver sea: the scan goes down through air and treats the quicksilver surface (air above) like air, so the
     * mod's quicksilver check below it runs; any other block ends the scan.
     */
    public static Object respawnScan(Object world, int x, int y, int z, Object quicksilver) {
        Object block = Mc.call(world, "getBlock", x, y, z);
        Object air = MC.stat(BLOCKS, "air");
        if (block == air) return air;
        if (block == quicksilver && Mc.callBool(world, "isAirBlock", x, y + 1, z)) return air;
        return block;
    }

    /** Shadow and Cookie saplings: the bone meal that grew the tree is used up (the event was never marked handled). */
    public static void allow(Object event) {
        if (MC.is(event, "cpw.mods.fml.common.eventhandler.Event")) {
            Mc.call(event, "setResult", MC.stat("cpw.mods.fml.common.eventhandler.Event$Result", "ALLOW"));
        }
    }

    /** Frozen creatures: the potion colour the ice check reads, from the creature's effects (freeze among others counts too). */
    public static int iceColor(Object living) {
        if (!MC.is(living, ENTITY) || !(Mc.entity(living) instanceof LivingEntity l)) return 0;
        Object freeze = null;
        for (Object p : (Object[]) MC.stat("net.minecraft.potion.Potion", "potionTypes")) {
            if (p != null && Mc.callInt(p, "getLiquidColor") == FREEZE_COLOR) {
                freeze = p;
                break;
            }
        }
        if (freeze == null) return 0;
        Holder<MobEffect> effect = LegacyEffects.byLegacyId(Mc.getInt(freeze, "id"), LegacyVersion.V1_7_10);
        if (effect == null) return 0;
        if (l.hasEffect(effect)) return FREEZE_COLOR;
        EntityDataAccessor<List<ParticleOptions>> accessor = particlesAccessor();
        if (accessor == null) return 0;
        int rgb = effect.value().getColor() & 0xFFFFFF;
        for (ParticleOptions p : l.getEntityData().get(accessor)) {
            if (p instanceof ColorParticleOption c && rgbOf(c) == rgb) return FREEZE_COLOR;
        }
        return 0;
    }

    private static int rgbOf(ColorParticleOption c) {
        int r = Math.round(c.getRed() * 255.0F), g = Math.round(c.getGreen() * 255.0F), b = Math.round(c.getBlue() * 255.0F);
        return r << 16 | g << 8 | b;
    }

    @SuppressWarnings("unchecked")
    private static EntityDataAccessor<List<ParticleOptions>> particlesAccessor() {
        if (!particlesLooked) {
            try {
                Field f = LivingEntity.class.getDeclaredField("DATA_EFFECT_PARTICLES");
                f.setAccessible(true);
                effectParticles = (EntityDataAccessor<List<ParticleOptions>>) f.get(null);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                effectParticles = null;
            }
            particlesLooked = true;
        }
        return effectParticles;
    }

    /** Frozen creatures: half the ice box (its pixel size as the mod computes it) so the box is centred on the creature. */
    public static float iceHalf(float width) {
        return -((int) (width * 2.0F * 17.5F)) / 32.0F;
    }

    /**
     * Flying Pig under a rider: it flies forward only while the rider holds forward (1.7.10 added a constant push and took the absolute
     * input, so it always flew forward). With no forward input it keeps the level-flight vertical damping and sinks slowly; strafing is
     * left to the caller. Otherwise 1.7.10's formula: pitch sets the climb, the climb speed adds to the push. Returns the forward input.
     */
    public static float pigRidden(Object pig, Object rider) {
        // motionY, moveForward and rotationPitch are the modern entities' movement, forward input and pitch
        if (!MC.is(pig, ENTITY) || !(Mc.entity(pig) instanceof Entity p) || !(Mc.entity(rider) instanceof LivingEntity r)) return 0.0F;
        double motionY = p.getDeltaMovement().y;
        float forward = r.zza;
        if (!(forward > 0.0F)) {
            setMotionY(p, motionY * 0.5890000000043603 - 0.01F);
            return 0.0F;
        }
        float push = forward * 5.0F;
        float pitch = r.getXRot();
        double climb = pitch > 20.0F || pitch < -20.0F ? pitch * -0.00154505806 * push : motionY * 0.5890000000043603;
        push = (float) (push + Math.abs(climb) * 100000.0);
        setMotionY(p, climb - 0.01F);
        return (float) (push + 0.52583);
    }

    /** A legacy {@code motionY} write: the vertical movement, marked changed for the clients (as the layer does for any entity but a player). */
    private static void setMotionY(Entity e, double v) {
        Vec3 m = e.getDeltaMovement();
        e.setDeltaMovement(m.x, v, m.z);
        if (!(e instanceof net.minecraft.server.level.ServerPlayer)) e.hurtMarked = true;
    }

    /**
     * Chair: the box searched for the chair's seat entity. Clicking the back (a block with a zero box) searched an empty box, so it never
     * seated anyone; it gets the seat's cell. A click on the seat keeps the seat's own box.
     */
    public static Object chairSeatBox(Object self, Object world, int x, int y, int z) {
        Object box = Mc.call(self, "getCollisionBoundingBoxFromPool", world, x, y, z);
        if (box != null && coord(box, "maxX") > coord(box, "minX") && coord(box, "maxY") > coord(box, "minY") && coord(box, "maxZ") > coord(box, "minZ")) {
            return box;
        }
        return MC.callStatic("net.minecraft.util.AxisAlignedBB", "getBoundingBox", (double) x, (double) y, (double) z, (double) (x + 1), (double) (y + 1),
                (double) (z + 1));
    }

    private static double coord(Object box, String field) {
        return ((Number) Mc.get(box, field)).doubleValue();
    }

    /**
     * The mod's own client particle ({@code EffectHandler.spawnParticle}) asked for by server code (the Shadow Wolf King's howl, a renamed
     * Soul): sent to the players nearby through {@link PortFx}. On the client it is spawned at once, as before. {@code context} is the
     * calling entity or world.
     */
    public static Object shadowFx(String name, double x, double y, double z, double vx, double vy, double vz, Object context) {
        Object world = MC.is(context, "net.minecraft.world.World") ? context : MC.is(context, ENTITY) ? MC.worldOf(context) : null;
        if (world == null || name == null) return null;
        if (Mc.isRemote(world)) {
            clientFx(name, x, y, z, vx, vy, vz);
        } else if (MC.serverLevel(world) instanceof net.minecraft.server.level.ServerLevel level) {
            PortFx.send(level, FX_KEY, name, x, y, z, vx, vy, vz);
        }
        return null;
    }

    /** Client thread: the mod's EffectHandler spawns the particle (its own distance and particle-setting rules apply). */
    static void clientFx(String name, double x, double y, double z, double vx, double vy, double vz) {
        java.lang.reflect.Method m = effectHandler();
        if (m == null) return;
        try {
            m.invoke(null, name, x, y, z, vx, vy, vz);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error r) throw r;
            throw new IllegalStateException(e.getCause());
        }
    }

    private static java.lang.reflect.Method effectHandler() {
        if (!spawnFxLooked) {
            synchronized (ShadowWorldHooks.class) {
                if (!spawnFxLooked) {
                    for (ClassLoader loader : new ClassLoader[] {ShadowWorldHooks.class.getClassLoader(), Thread.currentThread().getContextClassLoader()}) {
                        if (loader == null) continue;
                        try {
                            Class<?> cls = Class.forName(EFFECT_HANDLER, true, loader);
                            for (java.lang.reflect.Method m : cls.getDeclaredMethods()) {
                                Class<?>[] p = m.getParameterTypes();
                                if (m.getName().equals("spawnParticle") && java.lang.reflect.Modifier.isStatic(m.getModifiers()) && p.length == 7
                                        && p[0] == String.class && p[1] == double.class && p[6] == double.class) {
                                    m.setAccessible(true);
                                    spawnFx = m;
                                }
                            }
                            if (spawnFx != null) break;
                        } catch (ClassNotFoundException | LinkageError e) {
                            // not on this loader
                        }
                    }
                    spawnFxLooked = true;
                }
            }
        }
        return spawnFx;
    }

    /**
     * Material tags: the ores, gems, the Gamandium ingot and the storage blocks go into the ore dictionary (1.7.10 never registered them),
     * which gives them their {@code c:} item and block tags. Called at the start of the mod's init, after preInit made them.
     */
    public static void ore(String name, Object content) {
        if (MC.is(content, "net.minecraft.block.Block") || MC.is(content, "net.minecraft.item.Item")) {
            MC.callStatic("net.minecraftforge.oredict.OreDictionary", "registerOre", name, content);
        }
    }
}
