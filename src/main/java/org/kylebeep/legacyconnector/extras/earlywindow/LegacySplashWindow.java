package org.kylebeep.legacyconnector.extras.earlywindow;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.List;
import net.neoforged.fml.earlydisplay.ColourScheme;
import net.neoforged.fml.earlydisplay.DisplayWindow;
import net.neoforged.fml.earlydisplay.RenderElement;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * FML's own early loading window dressed as the Forge loading screen of 1.7.10 and 1.12.2: a white page, the old Mojang logo in the
 * middle, Forge's animated anvil in the bottom right corner, the memory bar and wide progress bars in black, the first of them the legacy
 * FML stage ({@link LegacySplashBars}), and no version line. Chosen in {@code config/fml.toml}
 * with {@code earlyWindowProvider = "legacyconnector"}; the default stays FML's own window.
 *
 * <p>The window, its bars, memory bar, font, the hand-over to the game and the loading overlay are FML's ({@link DisplayWindow}); this
 * sets FML's colour schemes (the light one white and black, the dark Mojang Studios background one black and white), puts the old Mojang
 * logo where FML would draw the Mojang Studios one (and keeps NeoForge's loading overlay from adding that one on top, {@link #addMojangTexture}),
 * Forge's logo where FML draws its fox ({@link LegacySplashLogos}), and its own bars where FML draws its memory and progress bars. The old Mojang logo is
 * Mojang's art and is not shipped: it is read from the player's own Minecraft 1.12.2 or 1.7.10 client jar (where a launcher keeps it); without
 * one, FML's Mojang Studios logo stays. Forge's logo is Forge's (LGPL 2.1, shipped with its notice). If anything of it fails, FML's own
 * screen stays.
 *
 * <p>FML's element class takes a package-private initializer type, which Java source outside its package cannot name, so the logo
 * elements' class is generated here (the JVM checks access to the classes an instruction names, not to the types in a method's descriptor).
 */
public class LegacySplashWindow extends DisplayWindow {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/EarlyWindow");
    public static final String NAME = "legacyconnector";

    private static final int[] PAGE = {255, 255, 255};
    private static final int[] BLACK = {0, 0, 0};

    private volatile boolean dressed;
    private volatile boolean failed;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Runnable start(String mcVersion, String forgeVersion) {
        recolour();
        LegacySplashLogos.load();
        // the game side adds Forge 1.12's ModelLoader bars only under this window (ModelLoaderProgress)
        org.kylebeep.legacyconnector.loader.LoaderFlags.LEGACY_SPLASH.set("true");
        Runnable tick = super.start(mcVersion, forgeVersion);
        // FML's render thread paints its elements itself (render(int) is only the game's overlay): dress the list once FML has made it
        Thread waiter = new Thread(() -> {
            for (int i = 0; i < 1500 && !dressed && !failed; i++) {
                dress();
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "LegacySplashDress");
        waiter.setDaemon(true);
        waiter.start();
        return tick;
    }

    /**
     * FML's own version adds a read edge with {@code getClass().getModule().addReads(...)}; for this subclass that is another module than the
     * caller's, which Java refuses (IllegalCallerException, the game does not start). Same work, done from this module.
     */
    @Override
    public void updateModuleReads(ModuleLayer layer) {
        Module neoforge = layer.findModule("neoforge").orElseThrow();
        LegacySplashWindow.class.getModule().addReads(neoforge);
        try {
            Class<?> overlay = Class.forName(neoforge, "net.neoforged.neoforge.client.loading.NeoForgeLoadingOverlay");
            java.lang.reflect.Method newInstance = null;
            for (java.lang.reflect.Method m : overlay.getMethods()) {
                if (m.getName().equals("newInstance") && java.lang.reflect.Modifier.isStatic(m.getModifiers())) newInstance = m;
            }
            Field f = DisplayWindow.class.getDeclaredField("loadingOverlay");
            f.setAccessible(true);
            f.set(this, newInstance);
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new IllegalStateException("Legacy loading screen: cannot find NeoForge's loading overlay", e);
        }
    }

    @Override
    public void render(int alpha) {
        if (!dressed && !failed) dress();
        super.render(alpha);
    }

    /**
     * NeoForge's loading overlay hands the game's Mojang Studios logo to the window when the game's first resource reload starts; with the
     * old logo already drawn, both showed at once. The old logo stays alone; without it, FML's logo comes as usual.
     */
    @Override
    public void addMojangTexture(int textureId) {
        if (LegacySplashLogos.hasMojang() && !failed) return;
        super.addMojangTexture(textureId);
    }

    /** Sets FML's two colour schemes before its window starts. */
    private static void recolour() {
        try {
            Field background = ColourScheme.class.getDeclaredField("background");
            Field foreground = ColourScheme.class.getDeclaredField("foreground");
            background.setAccessible(true);
            foreground.setAccessible(true);
            background.set(ColourScheme.RED, colour(PAGE));
            foreground.set(ColourScheme.RED, colour(BLACK));
            background.set(ColourScheme.BLACK, colour(BLACK));
            foreground.set(ColourScheme.BLACK, colour(PAGE));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Legacy loading screen colours unavailable, FML's own stay: {}", e.toString());
        }
    }

    private static ColourScheme.Colour colour(int[] rgb) {
        return new ColourScheme.Colour(rgb[0], rgb[1], rgb[2]);
    }

    /**
     * Once FML has made its elements (on its render thread): Forge's logo takes the fox's place, the old Mojang logo goes first, the version
     * line goes, and the bars become {@link LegacySplashBars}'. FML's list is {@code [fox, log messages, version, performance, progress bars]}
     * (a squirrel in front of them on April 1st), so the fox is the fifth from the end.
     */
    @SuppressWarnings("unchecked")
    private synchronized void dress() {
        if (dressed || failed) return;
        try {
            Field f = DisplayWindow.class.getDeclaredField("elements");
            f.setAccessible(true);
            List<RenderElement> current = (List<RenderElement>) f.get(this);
            if (current == null || current.size() < 5) return; // not set up yet
            Thread.sleep(50); // FML adds the squirrel right after making the list
            // a new list swapped in whole: FML's render thread may be walking the old one
            List<RenderElement> elements = new java.util.ArrayList<>((List<RenderElement>) f.get(this));
            int end = elements.size();
            if (LegacySplashBars.init(this)) {
                elements.set(end - 1, newElement(LegacySplashLogos.BARS));
                elements.set(end - 2, newElement(LegacySplashLogos.MEMORY));
            }
            if (LegacySplashLogos.hasForge()) elements.set(end - 5, newElement(LegacySplashLogos.FORGE));
            elements.remove(end - 3); // FML's "<minecraft>-<neoforge>" version line
            if (LegacySplashLogos.hasMojang()) elements.add(0, newElement(LegacySplashLogos.MOJANG));
            if (LegacySplashLogos.SHOTS != null) elements.add(newElement(LegacySplashLogos.SHOT));
            f.set(this, elements);
            dressed = true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            LOG.warn("Legacy loading screen logos unavailable, FML's own stay: {}", e.toString());
        }
    }

    private static Class<?> elementClass;

    /** An element whose {@code render} draws one logo ({@link LegacySplashLogos#paint}). */
    private static synchronized RenderElement newElement(int kind) throws ReflectiveOperationException {
        if (elementClass == null) elementClass = MethodHandles.lookup().defineClass(elementBytes());
        Class<?> initializer = Class.forName("net.neoforged.fml.earlydisplay.RenderElement$Initializer", false, RenderElement.class.getClassLoader());
        Class<?> renderer = Class.forName("net.neoforged.fml.earlydisplay.RenderElement$Renderer", false, RenderElement.class.getClassLoader());
        // the element's own renderer is never used: render is overridden
        Object noRenderer = java.lang.reflect.Proxy.newProxyInstance(renderer.getClassLoader(), new Class<?>[] {renderer}, LegacySplashWindow::objectMethods);
        Object init = java.lang.reflect.Proxy.newProxyInstance(initializer.getClassLoader(), new Class<?>[] {initializer},
                (p, m, a) -> m.getName().equals("get") && m.getParameterCount() == 0 ? noRenderer : objectMethods(p, m, a));
        return (RenderElement) elementClass.getConstructor(Object.class, int.class).newInstance(init, kind);
    }

    private static Object objectMethods(Object proxy, java.lang.reflect.Method m, Object[] args) {
        return switch (m.getName()) {
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> args != null && args.length == 1 && args[0] == proxy;
            case "toString" -> "LegacySplash" + m.getDeclaringClass().getSimpleName();
            default -> m.getReturnType() == boolean.class ? Boolean.FALSE : m.getReturnType().isPrimitive() && m.getReturnType() != void.class ? 0 : null;
        };
    }

    /**
     * {@code final class LegacySplashElement extends RenderElement}: a constructor taking the initializer as {@code Object} (an interface type,
     * which the verifier accepts any reference for) and the logo kind, and {@code render(DisplayContext, int)} calling
     * {@code LegacySplashLogos.paint(kind, context, frame)}.
     */
    private static byte[] elementBytes() {
        String self = Type.getInternalName(LegacySplashWindow.class).replace("LegacySplashWindow", "LegacySplashElement");
        String parent = Type.getInternalName(RenderElement.class);
        String context = "net/neoforged/fml/earlydisplay/RenderElement$DisplayContext";
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SUPER, self, null, parent, null);
        cw.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "kind", "I", null, null).visitEnd();
        MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/Object;I)V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitVarInsn(Opcodes.ALOAD, 1);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, parent, "<init>", "(Lnet/neoforged/fml/earlydisplay/RenderElement$Initializer;)V", false);
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitVarInsn(Opcodes.ILOAD, 2);
        init.visitFieldInsn(Opcodes.PUTFIELD, self, "kind", "I");
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();
        MethodVisitor render = cw.visitMethod(Opcodes.ACC_PUBLIC, "render", "(L" + context + ";I)Z", null, null);
        render.visitCode();
        render.visitVarInsn(Opcodes.ALOAD, 0);
        render.visitFieldInsn(Opcodes.GETFIELD, self, "kind", "I");
        render.visitVarInsn(Opcodes.ALOAD, 1);
        render.visitVarInsn(Opcodes.ILOAD, 2);
        render.visitMethodInsn(Opcodes.INVOKESTATIC, Type.getInternalName(LegacySplashLogos.class), "paint", "(IL" + context + ";I)Z", false);
        render.visitInsn(Opcodes.IRETURN);
        render.visitMaxs(0, 0);
        render.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }
}
