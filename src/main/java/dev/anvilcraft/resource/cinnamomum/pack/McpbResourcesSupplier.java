package dev.anvilcraft.resource.cinnamomum.pack;

import dev.anvilcraft.resource.cinnamomum.mcpb.LayerResolver;
import dev.anvilcraft.resource.cinnamomum.mcpb.McVersionCatalog;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbProject;
import net.minecraft.SharedConstants;
import net.minecraft.server.packs.CompositePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * 为 mcpb 包提供 {@link Pack.ResourcesSupplier}，在每次资源重载时动态计算子包覆盖层。
 */
public final class McpbResourcesSupplier implements Pack.ResourcesSupplier {
    private static volatile BooleanSupplier allowIncompatibleSupplier = () -> false;

    private final McpbPackSource source;
    private final McpbProject project;
    private final PackType packType;
    private final Path packFolder;
    private final String packFileName;

    public McpbResourcesSupplier(
        McpbPackSource source,
        PackType packType,
        Path packFolder,
        String packFileName
    ) {
        this.source = source;
        this.project = source.project();
        this.packType = packType;
        this.packFolder = packFolder;
        this.packFileName = packFileName;
    }

    public static void setAllowIncompatibleSupplier(BooleanSupplier supplier) {
        allowIncompatibleSupplier = supplier;
    }

    public static boolean allowIncompatibleModules() {
        return allowIncompatibleSupplier.getAsBoolean();
    }

    public McpbProject project() {
        return this.project;
    }

    public PackType packType() {
        return this.packType;
    }

    public Path packFolder() {
        return this.packFolder;
    }

    public String packFileName() {
        return this.packFileName;
    }

    @Override
    public PackResources openPrimary(PackLocationInfo location) {
        McpbPackSource.LayerSession session = this.source.openSession(location);
        String mainPath = this.project.moduleRelativePath(this.project.config().mainModule());
        return new McpbPrimaryPackResources(session.openLayer(mainPath), this.source, this.project, this.packType);
    }

    @Override
    public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
        String currentMcVersion = SharedConstants.getCurrentVersion().name();
        boolean allowIncompatible = allowIncompatibleModules();
        Set<String> selected = PackSelectionStorage.loadSelectedModules(this, currentMcVersion, allowIncompatible);
        List<String> layerPaths = LayerResolver.resolveLayerPaths(
            this.project,
            selected,
            currentMcVersion,
            McVersionCatalog.getDefault()
        );

        McpbPackSource.LayerSession session = this.source.openSession(location);
        PackResources primary = new McpbPrimaryPackResources(
            session.openLayer(layerPaths.getFirst()),
            this.source,
            this.project,
            this.packType
        );
        if (layerPaths.size() == 1) {
            return primary;
        }
        List<PackResources> overlays = new ArrayList<>(layerPaths.size() - 1);
        for (int i = 1; i < layerPaths.size(); i++) {
            overlays.add(session.openLayer(layerPaths.get(i)));
        }
        return new CompositePackResources(primary, overlays);
    }
}
