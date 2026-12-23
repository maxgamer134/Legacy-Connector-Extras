package org.kylebeep.legacyconnector.extras.earlywindow;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import net.neoforged.fml.earlydisplay.DisplayWindow;
import net.neoforged.fml.earlydisplay.ElementShader;
import net.neoforged.fml.earlydisplay.PerformanceInfo;
import net.neoforged.fml.earlydisplay.QuadHelper;
import net.neoforged.fml.earlydisplay.RenderElement;
import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;
import net.neoforged.fml.earlydisplay.SimpleFont;
import net.neoforged.fml.loading.progress.ProgressMeter;
import net.neoforged.fml.loading.progress.StartupNotificationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The bars of the legacy loading screen, drawn in place of FML's: the memory bar on top and the progress bars below the logo, wider than
 * FML's fixed 400 pixels (three quarters of the window), and above FML's own bars a first bar with the legacy FML stage the load is in
 * ("Construction 1/7" ... "Available 7/7", as Forge 1.7.10/1.12.2 counted its lifecycle). Modern loading steps are mapped onto those stages
 * ({@link #stageOf}), legacy mods' own phases (Legacy Connector's "Legacy mods: init ..." bar) give theirs directly; the stage never goes
 * back, since legacy mods load inside NeoForge's registration step.
 *
 * <p>FML's font metrics, memory reading and global fade are package-private, so they are read by reflection once; when that fails the
 * window keeps FML's own bars ({@link #init}).
 */
public final class LegacySplashBars {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/EarlyWindow");
    static final String[] STAGES = {"Construction", "PreInit", "Init", "IMC", "PostInit", "LoadComplete", "Available"};
    private static final int BAR_HEIGHT = 20;
    private static final int SHOWN_BARS = 2;

    private static SimpleFont font;
    private static int lineSpacing, descent, fontTexture;
    private static Field memory, globalAlpha;
    private static Method memoryText;
    private static SimpleBufferBuilder buffer;
    private static volatile int stage;
    private static boolean broken;

    private LegacySplashBars() {}

    /** Reads FML's font and the package-private bits the bars need; false keeps FML's own bars. */
    static boolean init(DisplayWindow window) {
        try {
            Field f = DisplayWindow.class.getDeclaredField("font");
            f.setAccessible(true);
            SimpleFont fnt = (SimpleFont) f.get(window);
            if (fnt == null) return false;
            lineSpacing = intField(fnt, "lineSpacing");
            descent = intField(fnt, "descent");
            fontTexture = intField(fnt, "textureNumber");
            memory = PerformanceInfo.class.getDeclaredField("memory");
            memory.setAccessible(true);
            memoryText = PerformanceInfo.class.getDeclaredMethod("text");
            memoryText.setAccessible(true);
            globalAlpha = RenderElement.class.getDeclaredField("globalAlpha");
            globalAlpha.setAccessible(true);
            font = fnt;
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Legacy loading screen bars unavailable, FML's own stay: {}", e.toString());
            return false;
        }
    }

    private static int intField(Object o, String name) throws ReflectiveOperationException {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.getInt(o);
    }

    /** The legacy stage (1 to 7) a progress label belongs to, 0 when it says nothing about one. */
    static int stageOf(String label) {
        if (label == null) return 0;
        String l = label.toLowerCase(Locale.ROOT);
        if (l.startsWith("legacy mods: ")) {
            String phase = l.substring("legacy mods: ".length());
            if (phase.startsWith("construction")) return 1;
            if (phase.startsWith("preinit")) return 2;
            if (phase.startsWith("init")) return 3;
            if (phase.startsWith("imc")) return 4;
            if (phase.startsWith("postinit")) return 5;
            if (phase.startsWith("loadcomplete")) return 6;
            return 0;
        }
        if (l.contains("construction")) return 1;
        if (l.contains("registry init") || l.contains("registration") || l.contains("config")) return 2;
        if (l.contains("setup")) return 3;
        if (l.contains("imc")) return 4;
        if (l.contains("complete loading") || l.contains("load complete")) return 6;
        if (l.contains("registry lock") || l.contains("freez")) return 7;
        return 0;
    }

    /** Called by the generated element on FML's render thread; true keeps the element. */
    static boolean paint(int kind, RenderElement.DisplayContext ctx, int frame) {
        if (broken || font == null) return true;
        try {
            if (buffer == null) buffer = new SimpleBufferBuilder(1 << 14);
            if (kind == LegacySplashLogos.MEMORY) memory(ctx, frame);
            else progress(ctx, frame);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            LOG.warn("Legacy loading screen stopped drawing its bars", e);
        }
        return true;
    }

    private static int alpha() throws IllegalAccessException {
        return globalAlpha.getInt(null);
    }

    private static int barWidth(RenderElement.DisplayContext ctx) {
        return Math.max(400 * ctx.scale(), ctx.scaledWidth() * 3 / 4);
    }

    private static void memory(RenderElement.DisplayContext ctx, int frame) throws ReflectiveOperationException {
        PerformanceInfo pi = ctx.performance();
        float used = memory.getFloat(pi);
        String text = (String) memoryText.invoke(pi);
        int y = 10 * ctx.scale();
        int width = barWidth(ctx), x = (ctx.scaledWidth() - width) / 2;
        int colour = hsv((1F - (float) Math.pow(used, 1.5)) / 3F);
        bar(ctx, x, y, width, colour, 0F, used);
        text(ctx, ctx.scaledWidth() / 2 - font.stringWidth(text) / 2, y + 18, text, ctx.colourScheme().foreground().packedint(alpha()));
    }

    private static void progress(RenderElement.DisplayContext ctx, int frame) throws ReflectiveOperationException {
        List<ProgressMeter> meters = StartupNotificationManager.getCurrentProgress();
        int s = stage;
        for (ProgressMeter pm : meters) s = Math.max(s, stageOf(pm.label().getText()));
        stage = s;
        int width = barWidth(ctx), x = (ctx.scaledWidth() - width) / 2;
        int spacing = lineSpacing - descent + BAR_HEIGHT + 4;
        int y = 250 * ctx.scale();
        int colour = ctx.colourScheme().foreground().packedint(alpha());
        int row = 0;
        if (s > 0) {
            labelledBar(ctx, x, y, width, colour, STAGES[s - 1] + " " + s + "/" + STAGES.length, 0F, s / (float) STAGES.length);
            row++;
        }
        for (int i = 0; i < SHOWN_BARS && i < meters.size(); i++, row++) {
            ProgressMeter pm = meters.get(i);
            float[] p = pm.steps() == 0 ? indeterminate(frame, i == 0) : new float[] {0F, pm.progress()};
            labelledBar(ctx, x, y + row * spacing, width, colour, pm.label().getText(), p[0], p[1]);
        }
    }

    private static float[] indeterminate(int frame, boolean active) throws IllegalAccessException {
        if (alpha() != 255 || !active) return new float[] {0F, 1F};
        int at = frame % 100;
        return new float[] {Math.clamp((at - 2) / 100F, 0F, 1F), Math.clamp((at + 2) / 100F, 0F, 1F)};
    }

    private static void labelledBar(RenderElement.DisplayContext ctx, int x, int y, int width, int colour, String label, float from, float to)
            throws IllegalAccessException {
        bar(ctx, x, y + lineSpacing - descent, width, colour, from, to);
        text(ctx, x, y, label, colour);
    }

    /** FML's bar: a frame in the foreground colour, the page inside, the done part in {@code colour}. */
    private static void bar(RenderElement.DisplayContext ctx, int x, int y, int width, int colour, float from, float to) throws IllegalAccessException {
        int alpha = colour >>> 24;
        ctx.elementShader().updateTextureUniform(0);
        ctx.elementShader().updateRenderTypeUniform(ElementShader.RenderType.BAR);
        buffer.begin(SimpleBufferBuilder.Format.POS_TEX_COLOR, SimpleBufferBuilder.Mode.QUADS);
        int inset = 2;
        int x0 = x, x1 = x + width + 4 * inset, y0 = y, y1 = y + BAR_HEIGHT;
        QuadHelper.loadQuad(buffer, x0, x1, y0, y1, 0F, 0F, 0F, 0F, ctx.colourScheme().foreground().packedint(alpha));
        x0 += inset;
        x1 -= inset;
        y0 += inset;
        y1 -= inset;
        QuadHelper.loadQuad(buffer, x0, x1, y0, y1, 0F, 0F, 0F, 0F, ctx.colourScheme().background().packedint(alpha()));
        int fx1 = x0 + inset + (int) (to * width);
        int fx0 = (int) (x0 + inset + from * width);
        QuadHelper.loadQuad(buffer, fx0, fx1, y0 + inset, y1 - inset, 0F, 0F, 0F, 0F, colour);
        buffer.draw();
    }

    private static void text(RenderElement.DisplayContext ctx, int x, int y, String text, int colour) {
        ctx.elementShader().updateTextureUniform(fontTexture);
        ctx.elementShader().updateRenderTypeUniform(ElementShader.RenderType.FONT);
        buffer.begin(SimpleBufferBuilder.Format.POS_TEX_COLOR, SimpleBufferBuilder.Mode.QUADS);
        font.generateVerticesForTexts(x, y, buffer, new SimpleFont.DisplayText(text, colour));
        buffer.draw();
    }

    /** FML's memory colour: green to red as the heap fills. */
    private static int hsv(float hue) {
        int c = java.awt.Color.HSBtoRGB(hue, 1F, 0.5F);
        return 0xFF000000 | c & 0xFFFFFF;
    }
}
