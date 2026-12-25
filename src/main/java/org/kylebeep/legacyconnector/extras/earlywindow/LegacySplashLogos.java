package org.kylebeep.legacyconnector.extras.earlywindow;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import net.neoforged.fml.earlydisplay.ElementShader;
import net.neoforged.fml.earlydisplay.QuadHelper;
import net.neoforged.fml.earlydisplay.RenderElement;
import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;
import net.neoforged.fml.loading.FMLPaths;
import org.kylebeep.legacyconnector.loader.transform.VanillaJar;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The two logos of the Forge 1.12.2 loading screen, drawn in FML's early window with FML's own shader and quad helper:
 * <ul>
 * <li>the old Mojang logo ({@code textures/gui/title/mojang.png} of the player's Minecraft 1.12.2, else 1.7.10, client jar): Forge drew it
 * 512 wide in the middle of its 640x480 page; its white background is left out, so it sits on the page in either colour scheme;</li>
 * <li>Forge's animated anvil ({@code forge.png}, 32 frames of 128x128, shipped with Legacy Connector under Forge's LGPL), in the bottom right
 * corner where Forge drew it.</li>
 * <li>(not logos) the bars, {@link LegacySplashBars}.</li>
 * </ul>
 * Images are read on the main thread when the window starts and uploaded on the render thread the first time they are drawn.
 */
public final class LegacySplashLogos {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/EarlyWindow");
    static final int MOJANG = 0;
    static final int FORGE = 1;
    /** Not a logo: saves the frame drawn so far (last element) when {@code -Dlegacyconnector.splashShots=<dir>} is set. */
    static final int SHOT = 2;
    /** Not logos: the memory bar and the progress bars ({@link LegacySplashBars}). */
    static final int MEMORY = 3;
    static final int BARS = 4;
    static final String SHOTS = org.kylebeep.legacyconnector.loader.LoaderFlags.SPLASH_SHOTS.get();
    private static long nextShot;
    private static int shots;
    /** Texture units no FML element uses. */
    private static final int[] UNITS = {11, 12};
    private static final int FORGE_FRAME = 128;
    private static final long FORGE_FRAME_NANOS = 50_000_000L;

    private static final Image[] IMAGES = new Image[2];
    private static final int[] TEXTURES = new int[2];
    private static SimpleBufferBuilder buffer;
    private static boolean broken;

    private record Image(int width, int height, byte[] rgba) {}

    private LegacySplashLogos() {}

    static boolean hasMojang() {
        return IMAGES[MOJANG] != null;
    }

    static boolean hasForge() {
        return IMAGES[FORGE] != null;
    }

    /** Reads both images (main thread, before the window starts). */
    static void load() {
        try (InputStream in = LegacySplashLogos.class.getResourceAsStream("/legacyconnector/earlywindow/forge.png")) {
            if (in != null) IMAGES[FORGE] = decode(javax.imageio.ImageIO.read(in), false);
        } catch (Exception | LinkageError e) {
            LOG.debug("Legacy loading screen: Forge's logo could not be read: {}", e.toString());
        }
        try {
            Path gameDir = FMLPaths.GAMEDIR.get();
            for (String mc : new String[] {"1.12.2", "1.7.10"}) {
                Path jar = VanillaJar.findLocal(gameDir, mc);
                if (jar == null) continue;
                try (ZipFile zip = new ZipFile(jar.toFile())) {
                    var entry = zip.getEntry("assets/minecraft/textures/gui/title/mojang.png");
                    if (entry == null) continue;
                    try (InputStream in = zip.getInputStream(entry)) {
                        IMAGES[MOJANG] = decode(javax.imageio.ImageIO.read(in), true);
                    }
                }
                if (IMAGES[MOJANG] != null) break;
            }
        } catch (Exception | LinkageError e) {
            LOG.debug("Legacy loading screen: the old Mojang logo could not be read: {}", e.toString());
        }
        if (IMAGES[MOJANG] == null) LOG.info("Legacy loading screen: no Minecraft 1.12.2 or 1.7.10 client jar found, FML's Mojang Studios logo stays");
    }

    /** RGBA bytes of an image; {@code clearWhite}: near-white pixels become transparent (the old logo's page). */
    private static Image decode(BufferedImage image, boolean clearWhite) {
        if (image == null) return null;
        int w = image.getWidth(), h = image.getHeight();
        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        byte[] out = new byte[w * h * 4];
        for (int i = 0; i < argb.length; i++) {
            int c = argb[i];
            int a = c >>> 24, r = c >> 16 & 0xFF, g = c >> 8 & 0xFF, b = c & 0xFF;
            if (clearWhite && r >= 250 && g >= 250 && b >= 250) a = 0;
            out[i * 4] = (byte) r;
            out[i * 4 + 1] = (byte) g;
            out[i * 4 + 2] = (byte) b;
            out[i * 4 + 3] = (byte) a;
        }
        return new Image(w, h, out);
    }

    /** Called by the generated element on FML's render thread; true keeps the element. */
    public static boolean paint(int kind, RenderElement.DisplayContext ctx, int frame) {
        if (kind == SHOT) {
            shot();
            return true;
        }
        if (kind == MEMORY || kind == BARS) return LegacySplashBars.paint(kind, ctx, frame);
        if (broken || IMAGES[kind] == null) return true;
        try {
            paint0(kind, ctx);
        } catch (RuntimeException | LinkageError e) {
            broken = true;
            LOG.warn("Legacy loading screen stopped drawing its logos", e);
        }
        return true;
    }

    private static void paint0(int kind, RenderElement.DisplayContext ctx) {
        int texture = texture(kind);
        if (buffer == null) buffer = new SimpleBufferBuilder(1 << 12);
        float w = ctx.scaledWidth(), h = ctx.scaledHeight();
        // Forge's 640x480 page, fitted to the window
        float page = Math.min(w / 640F, h / 480F);
        ElementShader shader = ctx.elementShader();
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + UNITS[kind]);
        GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, texture);
        shader.updateTextureUniform(UNITS[kind]);
        shader.updateRenderTypeUniform(ElementShader.RenderType.TEXTURE);
        buffer.begin(SimpleBufferBuilder.Format.POS_TEX_COLOR, SimpleBufferBuilder.Mode.QUADS);
        if (kind == MOJANG) {
            // a little above the middle: FML's bars start just below it
            float size = 512F * page, x = (w - size) / 2F, y = (h - size) / 2F - 40F * page;
            QuadHelper.loadQuad(buffer, x, x + size, y, y + size, 0F, 1F, 0F, 1F, 0xFFFFFFFF);
        } else {
            Image image = IMAGES[FORGE];
            int frames = Math.max(1, image.height() / FORGE_FRAME);
            int index = (int) ((System.nanoTime() / FORGE_FRAME_NANOS) % frames);
            // in the bottom right corner, as Forge drew it (FML's version line, which it stood on, is left out)
            float size = FORGE_FRAME * page, x = w - size, y = h - size;
            float v0 = index / (float) frames, v1 = (index + 1) / (float) frames;
            QuadHelper.loadQuad(buffer, x, x + size, y, y + size, 0F, 1F, v0, v1, 0xFFFFFFFF);
        }
        buffer.draw();
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0);
    }

    /** Saves the frame drawn so far into the active framebuffer, every two seconds (development check of this screen). */
    private static void shot() {
        long now = System.nanoTime();
        if (now < nextShot || shots >= 90) return;
        nextShot = now + 2_000_000_000L;
        try {
            int[] viewport = new int[4];
            GL32C.glGetIntegerv(GL32C.GL_VIEWPORT, viewport);
            int w = viewport[2], h = viewport[3];
            ByteBuffer pixels = ByteBuffer.allocateDirect(w * h * 4);
            GL32C.glPixelStorei(GL32C.GL_PACK_ALIGNMENT, 4);
            GL32C.glReadPixels(viewport[0], viewport[1], w, h, GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, pixels);
            int index = shots++;
            Thread writer = new Thread(() -> {
                BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                // FML's framebuffer holds the page top row first
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                    int i = (y * w + x) * 4;
                    image.setRGB(x, y, (pixels.get(i) & 0xFF) << 16 | (pixels.get(i + 1) & 0xFF) << 8 | pixels.get(i + 2) & 0xFF);
                }
                try {
                    Path dir = Path.of(SHOTS);
                    java.nio.file.Files.createDirectories(dir);
                    javax.imageio.ImageIO.write(image, "png", dir.resolve(String.format("splash_%03d.png", index)).toFile());
                } catch (java.io.IOException e) {
                    LOG.warn("Legacy loading screen shot failed: {}", e.toString());
                }
            }, "LegacySplashShot");
            writer.setDaemon(true);
            writer.start();
        } catch (RuntimeException | LinkageError e) {
            shots = 90;
            LOG.warn("Legacy loading screen shots stopped: {}", e.toString());
        }
    }

    private static int texture(int kind) {
        if (TEXTURES[kind] != 0) return TEXTURES[kind];
        Image image = IMAGES[kind];
        int id = GL32C.glGenTextures();
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + UNITS[kind]);
        GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, id);
        GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_NEAREST);
        GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAG_FILTER, GL32C.GL_NEAREST);
        GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_S, GL32C.GL_CLAMP_TO_EDGE);
        GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_T, GL32C.GL_CLAMP_TO_EDGE);
        ByteBuffer pixels = MemoryUtil.memAlloc(image.rgba().length);
        try {
            pixels.put(image.rgba()).flip();
            GL32C.glPixelStorei(GL32C.GL_UNPACK_ALIGNMENT, 4);
            GL32C.glTexImage2D(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA8, image.width(), image.height(), 0, GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, pixels);
        } finally {
            MemoryUtil.memFree(pixels);
        }
        TEXTURES[kind] = id;
        return id;
    }
}
