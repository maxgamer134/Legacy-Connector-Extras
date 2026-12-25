package org.kylebeep.legacyconnector.extras.pack;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.SharedConstants;

/**
 * A resource or data pack held in memory, added through NeoForge's {@code AddPackFindersEvent} (the native way a mod ships data). Files are
 * keyed by their pack path ({@code data/tetra/materials/metal/tin.json}); the pack type decides whether {@code data/} or {@code assets/} is served.
 */
public final class MemoryPack implements PackResources {
    private final PackLocationInfo info;
    private final PackType type;
    private final Map<String, byte[]> files = new TreeMap<>();

    public MemoryPack(String id, String title, PackType type) {
        this.info = new PackLocationInfo(id, Component.literal(title), PackSource.BUILT_IN, Optional.empty());
        this.type = type;
    }

    public void put(String path, byte[] bytes) {
        files.put(path, bytes);
    }

    public boolean isEmpty() {
        return files.isEmpty();
    }

    /** The {@link Pack} to offer: always on, at the top, so it also applies to existing worlds without the player enabling it. */
    public Pack toPack() {
        return Pack.readMetaAndCreate(info, new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo location) {
                return MemoryPack.this;
            }

            @Override
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return MemoryPack.this;
            }
        }, type, new PackSelectionConfig(true, Pack.Position.TOP, false));
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... elements) {
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType packType, ResourceLocation location) {
        if (packType != type) return null;
        byte[] b = files.get(prefix() + location.getNamespace() + "/" + location.getPath());
        return b == null ? null : () -> new ByteArrayInputStream(b);
    }

    @Override
    public void listResources(PackType packType, String namespace, String path, ResourceOutput output) {
        if (packType != type) return;
        String start = prefix() + namespace + "/" + path;
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            if (!e.getKey().startsWith(start)) continue;
            byte[] b = e.getValue();
            output.accept(ResourceLocation.fromNamespaceAndPath(namespace, e.getKey().substring((prefix() + namespace + "/").length())), () -> new ByteArrayInputStream(b));
        }
    }

    @Override
    public Set<String> getNamespaces(PackType packType) {
        Set<String> out = new HashSet<>();
        if (packType != type) return out;
        for (String k : files.keySet()) {
            if (!k.startsWith(prefix())) continue;
            int slash = k.indexOf('/', prefix().length());
            if (slash > 0) out.add(k.substring(prefix().length(), slash));
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
        if (serializer.getMetadataSectionName().equals("pack")) {
            return (T) new PackMetadataSection(Component.literal("Legacy Connector Extras generated data"), SharedConstants.getCurrentVersion().getPackVersion(type),
                    Optional.empty());
        }
        return null;
    }

    private String prefix() {
        return type == PackType.SERVER_DATA ? "data/" : "assets/";
    }

    @Override
    public PackLocationInfo location() {
        return info;
    }

    @Override
    public void close() {}
}
