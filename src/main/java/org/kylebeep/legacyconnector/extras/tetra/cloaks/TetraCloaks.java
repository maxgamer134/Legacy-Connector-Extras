/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tetra/TetraCloaks. Tetra's module data is read from
 * the vanilla custom data component (where Legacy Connector keeps a 1.20.1 mod's item NBT) instead of the core's NBT bridge.
 */
package org.kylebeep.legacyconnector.extras.tetra.cloaks;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.kylebeep.legacyconnector.api.LegacyApi;
import org.kylebeep.legacyconnector.extras.tetra.TetraPack;

/**
 * Generated Tetra materials whose item is still cloaked for the player. Mods that reveal items with progress through the Databank library cloak the
 * item itself; Tetra knows nothing of that and would name the material and show its stats in every workbench preview. While the item is cloaked
 * on this client:
 * <ul>
 *   <li>the material's names ({@code tetra.material.<m>}, its prefix, socket and {@code tetra.variant.<module>/<m>} part names) read as
 *   obfuscated text, the way Minecraft draws {@code §k} (a wrapper over the client language, {@link Client});</li>
 *   <li>a workbench preview built with it shows the current item's stats, every value obfuscated (mixins {@code TetraWorkbenchStatsCloakMixin},
 *   {@code TetraMagicCapacityCloakMixin}); an item that already holds it shows its workbench and holosphere stats obfuscated;</li>
 *   <li>an item that holds it shows every tooltip line under its name obfuscated.</li>
 * </ul>
 * Generic: any generated material whose item Databank cloaks, keyed by Databank's own client check ({@code ItemHiddenType.isVisibleClient}).
 * Without Databank, or with the feature off, nothing is cloaked. Once the advancement is done, names and stats show.
 */
public final class TetraCloaks {
    private TetraCloaks() {}

    /** Generated material name -> its item (the one Databank may cloak); filled when the feature's client setup ran. */
    private static volatile Map<String, Item> materials = Map.of();
    private static volatile boolean enabled;
    private static volatile boolean loaded;
    private static volatile MethodHandle visible;
    private static volatile boolean searched;

    /** Switched on by the feature (client only). */
    static void enable() {
        enabled = true;
    }

    /** The generated materials, read once the registries are complete (on the first client tick). */
    private static Map<String, Item> materials() {
        return materials;
    }

    static void loadMaterials() {
        if (!enabled || loaded) return;
        loaded = true;
        materials = Map.copyOf(TetraPack.materialItems());
    }

    private static MethodHandle visibleCheck() {
        if (!searched) {
            synchronized (TetraCloaks.class) {
                if (!searched) {
                    visible = null; // no Databank: nothing is cloaked
                    try {
                        Class<?> c = databankClass("com.cmdpro.databank.hidden.types.ItemHiddenType");
                        if (c != null) visible = MethodHandles.publicLookup().findStatic(c, "isVisibleClient", MethodType.methodType(boolean.class, Item.class));
                    } catch (ReflectiveOperationException | LinkageError e) {
                        visible = null;
                    }
                    searched = true;
                }
            }
        }
        return visible;
    }

    /** Databank's class: a hosted legacy Databank through the addon API, else the native NeoForge Databank. */
    private static Class<?> databankClass(String name) {
        try {
            var legacy = LegacyApi.classOf("databank", name);
            if (legacy.isPresent()) return legacy.get();
        } catch (RuntimeException | LinkageError ignored) {
            // not hosted by Legacy Connector
        }
        try {
            return Class.forName(name, true, TetraCloaks.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    /** Whether the generated material's item is cloaked for this client's player. */
    public static boolean cloaked(String material) {
        if (!enabled || material == null) return false;
        Item item = materials().get(material);
        if (item == null) return false;
        MethodHandle h = visibleCheck();
        if (h == null) return false;
        try {
            return !(boolean) h.invokeExact(item);
        } catch (Throwable t) {
            return false;
        }
    }

    /** The generated material a Tetra name key names (null when the key is not one of ours). */
    static String materialOfKey(String key) {
        Map<String, Item> all = materials();
        String m;
        if (key.startsWith("tetra.material.")) {
            m = key.substring("tetra.material.".length());
            if (m.endsWith(".prefix")) m = m.substring(0, m.length() - ".prefix".length());
            if (m.startsWith("socket_") && !all.containsKey(m)) m = m.substring("socket_".length());
        } else if (key.startsWith("tetra.variant.")) {
            m = key.substring(key.lastIndexOf('/') + 1);
        } else {
            return null;
        }
        return all.containsKey(m) ? m : null;
    }

    /** Whether a Tetra item uses a cloaked material: a module variant value of its data ({@code "<module>/<material>"}) names one. */
    public static boolean cloakedStack(ItemStack stack) {
        if (!enabled || stack == null || stack.isEmpty() || materials().isEmpty() || visibleCheck() == null) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return false;
        try {
            return cloakedIn(data.copyTag(), 0);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean cloakedIn(Tag t, int depth) {
        if (depth > 6) return false;
        if (t instanceof StringTag s) {
            String v = s.getAsString();
            return cloaked(v.substring(v.lastIndexOf('/') + 1));
        }
        if (t instanceof CompoundTag c) {
            for (String k : c.getAllKeys()) if (cloakedIn(c.get(k), depth + 1)) return true;
        } else if (t instanceof ListTag l) {
            for (Tag e : l) if (cloakedIn(e, depth + 1)) return true;
        }
        return false;
    }

    /** Obfuscates the value text of every stat bar in Tetra's static bar list of the given workbench stats element. */
    public static void obfuscateStatValues(Object statsGui) {
        try {
            Field barsField = statsGui.getClass().getDeclaredField("bars");
            barsField.setAccessible(true);
            if (!(barsField.get(null) instanceof List<?> bars)) return;
            for (Object bar : bars) obfuscate(bar, "valueString");
        } catch (ReflectiveOperationException | RuntimeException e) {
            // a Tetra without these fields: values stay as they are (still the current item's, the preview's are not shown)
        }
    }

    /** Obfuscates the text of the GuiString field {@code name} of {@code owner} (searched up its class hierarchy). */
    public static void obfuscate(Object owner, String name) {
        if (owner == null) return;
        for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                Object s = f.get(owner);
                if (s == null) return;
                Field text = null;
                for (Class<?> sc = s.getClass(); sc != null && text == null; sc = sc.getSuperclass()) {
                    try {
                        text = sc.getDeclaredField("string");
                    } catch (NoSuchFieldException ignored) {
                        // up
                    }
                }
                if (text == null) return;
                text.setAccessible(true);
                Object v = text.get(s);
                if (v instanceof String str && !str.startsWith("§k")) {
                    s.getClass().getMethod("setString", String.class).invoke(s, obfuscated(str));
                }
                return;
            } catch (NoSuchFieldException e) {
                // up
            } catch (ReflectiveOperationException | RuntimeException e) {
                return;
            }
        }
    }

    static String obfuscated(String s) {
        return s == null || s.isEmpty() ? s : "§k" + s + "§r";
    }

    /** Client side: wraps the client language (and I18n's copy of it) so cloaked materials' names read as gibberish. */
    static final class Client {
        private Client() {}

        private static Field i18n;
        private static boolean i18nSearched;

        static void register() {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class, e -> install());
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                    net.neoforged.neoforge.event.entity.player.ItemTooltipEvent.class, Client::tooltip);
        }

        /** Obfuscates every tooltip line under the name of an item that holds a cloaked material. */
        private static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
            List<net.minecraft.network.chat.Component> lines = e.getToolTip();
            if (lines.size() < 2 || !cloakedStack(e.getItemStack())) return;
            for (int i = 1; i < lines.size(); i++) {
                net.minecraft.network.chat.Component l = lines.get(i);
                if (!l.getString().isBlank()) lines.set(i, l.copy().withStyle(net.minecraft.ChatFormatting.OBFUSCATED));
            }
        }

        /** Wraps the current language when a reload replaced it (cheap: two reference checks a tick). */
        static void install() {
            loadMaterials();
            if (materials().isEmpty() || visibleCheck() == null) return;
            net.minecraft.locale.Language current = net.minecraft.locale.Language.getInstance();
            if (!(current instanceof Cloaked)) net.minecraft.locale.Language.inject(new Cloaked(current));
            try {
                if (!i18nSearched) {
                    i18nSearched = true;
                    for (Field f : net.minecraft.client.resources.language.I18n.class.getDeclaredFields()) {
                        if (f.getType() == net.minecraft.locale.Language.class) {
                            f.setAccessible(true);
                            i18n = f;
                        }
                    }
                }
                if (i18n != null) {
                    Object l = i18n.get(null);
                    if (l instanceof net.minecraft.locale.Language lang && !(lang instanceof Cloaked)) i18n.set(null, new Cloaked(lang));
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                i18n = null;
            }
        }
    }

    /** The client language with cloaked materials' names obfuscated. */
    static final class Cloaked extends net.minecraft.locale.Language {
        private final net.minecraft.locale.Language base;

        Cloaked(net.minecraft.locale.Language base) {
            this.base = base;
        }

        @Override
        public String getOrDefault(String key, String fallback) {
            String v = base.getOrDefault(key, fallback);
            if (key.startsWith("tetra.")) {
                String m = materialOfKey(key);
                if (m != null && cloaked(m)) return obfuscated(v);
            }
            return v;
        }

        @Override
        public boolean has(String key) {
            return base.has(key);
        }

        @Override
        public boolean isDefaultRightToLeft() {
            return base.isDefaultRightToLeft();
        }

        @Override
        public net.minecraft.util.FormattedCharSequence getVisualOrder(net.minecraft.network.chat.FormattedText text) {
            return base.getVisualOrder(text);
        }
    }
}
