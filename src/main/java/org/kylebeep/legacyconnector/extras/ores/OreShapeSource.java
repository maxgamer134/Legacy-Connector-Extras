package org.kylebeep.legacyconnector.extras.ores;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.kylebeep.legacyconnector.api.LegacyApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A source of the block atlas (named in the pack of {@link ModernOreShapesFeature}): the old mods' ore sprites that have the old pattern, redrawn. It runs after
 * the atlas' other sources and replaces their sprites, reading the textures as the packs of the game leave them, so a resource pack's ores count too.
 */
final class OreShapeSource implements SpriteSource {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/OreShapes");
    static final MapCodec<OreShapeSource> CODEC = MapCodec.unit(OreShapeSource::new);
    static SpriteSourceType type;
    private static final FileToIdConverter TEXTURES = new FileToIdConverter("textures", ".png");
    private static final String[] HOSTS = {"stone", "deepslate", "netherrack", "end_stone"};

    @Override
    public void run(ResourceManager resources, Output output) {
        List<int[]> hosts = new ArrayList<>();
        for (String h : HOSTS) {
            int[] pixels = game(resources, h);
            if (pixels == null) return; // a pack with larger pictures: its rocks are not in the mods' textures
            hosts.add(pixels);
        }
        Map<String, OreShapes.Shape> shapes = new HashMap<>();
        for (String s : OreShapes.SHAPES) {
            int[] pixels = game(resources, s + "_ore");
            OreShapes.Shape shape = pixels == null ? null : OreShapes.shapeOf(pixels);
            if (shape != null) shapes.put(s, shape);
        }
        Map<String, String> drawn = new java.util.TreeMap<>();
        Map<String, List<int[]>> plain = new HashMap<>();
        int sprites = 0;
        for (String folder : new String[] {"textures/block", "textures/blocks"}) {
            for (Map.Entry<ResourceLocation, Resource> e : resources.listResources(folder, l -> l.getPath().endsWith(".png") && OreShapes.isOre(name(l)) && old(l.getNamespace()))
                    .entrySet()) {
                if (folder.equals("textures/block") && e.getKey().getPath().startsWith("textures/blocks/")) continue;
                String kind = OreShapes.kind(name(e.getKey())), named = OreShapes.shape(kind);
                OreShapes.Shape shape = shapes.get(named);
                if (shape == null) continue;
                byte[] png = redrawn(e.getValue(), shape, shapes, hosts, () -> plain.computeIfAbsent(e.getKey().getNamespace(), n -> plain(resources, n)));
                if (png == null) continue;
                Resource made = new Resource(e.getValue().source(), () -> new ByteArrayInputStream(png), e.getValue()::metadata);
                ResourceLocation id = TEXTURES.fileToId(e.getKey());
                output.add(id, loader -> loader.loadSprite(id, made));
                drawn.put(kind, named);
                sprites++;
            }
        }
        LOG.info("{} ore textures of old mods redrawn in the patterns of today's ores: {}", sprites, drawn);
    }

    private static boolean old(String namespace) {
        return !namespace.equals("minecraft") && LegacyApi.versionOfNamespace(namespace).isPresent();
    }

    /** The texture's path below the block folder, without the ending. */
    private static String name(ResourceLocation file) {
        String p = file.getPath();
        return p.substring(p.indexOf('/', "textures/".length()) + 1, p.length() - ".png".length());
    }

    private static int[] game(ResourceManager resources, String texture) {
        Resource r = resources.getResource(ResourceLocation.withDefaultNamespace("textures/block/" + texture + ".png")).orElse(null);
        if (r == null) return null;
        try (InputStream in = r.open(); NativeImage image = NativeImage.read(in)) {
            return image.getWidth() == OreShapes.SIZE && image.getHeight() >= OreShapes.SIZE ? frame(image, 0) : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** The picture (or strip of them) in the new pattern, null when it stays as it is. */
    private static byte[] redrawn(Resource texture, OreShapes.Shape shape, Map<String, OreShapes.Shape> shapes, List<int[]> hosts,
            java.util.function.Supplier<List<int[]>> rocks) {
        try (InputStream in = texture.open(); NativeImage image = NativeImage.read(in)) {
            if (image.getWidth() != OreShapes.SIZE || image.getHeight() % OreShapes.SIZE != 0) return null;
            for (int f = 0; f < image.getHeight() / OreShapes.SIZE; f++) {
                OreShapes.Ore ore = OreShapes.read(frame(image, f), hosts, rocks);
                if (ore == null) return null;
                int[] out = OreShapes.draw(ore, ore.shape() == null ? shape : shapes.getOrDefault(ore.shape(), shape));
                for (int i = 0; i < OreShapes.PIXELS; i++) image.setPixelRGBA(i % OreShapes.SIZE, f * OreShapes.SIZE + i / OreShapes.SIZE, swap(out[i]));
            }
            return image.asByteArray();
        } catch (IOException | RuntimeException e) {
            return null; // the game reports a broken texture itself
        }
    }

    /** The mod's block textures that are no ores (its rocks are among them). */
    private static List<int[]> plain(ResourceManager resources, String namespace) {
        List<int[]> out = new ArrayList<>();
        for (String folder : new String[] {"textures/block", "textures/blocks"}) {
            resources.listResources(folder, l -> l.getNamespace().equals(namespace) && l.getPath().endsWith(".png") && !OreShapes.isOre(name(l))).forEach((id, r) -> {
                try (InputStream in = r.open(); NativeImage image = NativeImage.read(in)) {
                    if (image.getWidth() == OreShapes.SIZE && image.getHeight() == OreShapes.SIZE) out.add(frame(image, 0));
                } catch (IOException | RuntimeException e) {
                    // the game reports a broken texture itself
                }
            });
        }
        return out;
    }

    private static int[] frame(NativeImage image, int frame) {
        int[] out = new int[OreShapes.PIXELS];
        for (int i = 0; i < out.length; i++) out[i] = swap(image.getPixelRGBA(i % OreShapes.SIZE, frame * OreShapes.SIZE + i / OreShapes.SIZE));
        return out;
    }

    /** Between the picture's alpha, blue, green, red and the usual alpha, red, green, blue. */
    private static int swap(int c) {
        return c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
    }

    @Override
    public SpriteSourceType type() {
        return type;
    }
}
