package dev.anvilcraft.resource.cinnamomum.pack;

import dev.anvilcraft.resource.cinnamomum.mcpb.McpbConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbProject;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.Set;

/**
 * 包装 mcpb 主模块资源的代理实现。
 *
 * <p>当主模块未提供 {@code pack.mcmeta} 时，依据 {@code config.json} 与当前运行时版本合成元数据；
 * 请求 {@code pack.png} 时按 {@code config.icon}、主模块图标、根目录图标的顺序回退查找。
 */
public final class McpbPrimaryPackResources implements PackResources {
    private final PackResources delegate;
    private final McpbPackSource source;
    private final McpbProject project;
    private final PackType packType;

    public McpbPrimaryPackResources(
        PackResources delegate,
        McpbPackSource source,
        McpbProject project,
        PackType packType
    ) {
        this.delegate = delegate;
        this.source = source;
        this.project = project;
        this.packType = packType;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... path) {
        if (path.length == 1 && "pack.png".equals(path[0])) {
            McpbConfig config = this.project.config();
            if (config.normalizedIconPath().isPresent()) {
                IoSupplier<InputStream> icon = this.findExistingRootFile(config.normalizedIconPath().get());
                if (icon != null) {
                    return icon;
                }
            }
            IoSupplier<InputStream> mainIcon = this.delegate.getRootResource(path);
            if (mainIcon != null) {
                return mainIcon;
            }
            return this.findExistingRootFile("pack.png");
        }
        return this.delegate.getRootResource(path);
    }

    private @Nullable IoSupplier<InputStream> findExistingRootFile(String relativePath) {
        if (this.source instanceof ZipMcpbPackSource zipSource && !zipSource.hasRootFile(relativePath)) {
            return null;
        }
        return this.source.getRootFile(relativePath);
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier location) {
        return this.delegate.getResource(type, location);
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
        this.delegate.listResources(type, namespace, directory, output);
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return this.delegate.getNamespaces(type);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> @Nullable T getMetadataSection(MetadataSectionType<T> metadataSerializer) throws IOException {
        T existing = this.delegate.getMetadataSection(metadataSerializer);
        if (existing != null) {
            return existing;
        }
        if (metadataSerializer == PackMetadataSection.CLIENT_TYPE
            || metadataSerializer == PackMetadataSection.SERVER_TYPE
            || metadataSerializer == PackMetadataSection.FALLBACK_TYPE) {
            return (T) this.buildSynthesizedMetadata();
        }
        return null;
    }

    private PackMetadataSection buildSynthesizedMetadata() {
        McpbConfig config = this.project.config();
        String titleLine = config.description().isBlank() ? config.packName() : config.description();
        MutableComponent description = Component.literal(titleLine)
            .withStyle(ChatFormatting.GOLD)
            .append(Component.literal(" v" + config.version()).withStyle(ChatFormatting.YELLOW));
        if (!config.author().isBlank()) {
            description.append(Component.literal("\n"))
                .append(Component.literal("by " + config.author()).withStyle(ChatFormatting.GREEN));
        }
        return new PackMetadataSection(
            description,
            SharedConstants.getCurrentVersion().packVersion(this.packType).minorRange()
        );
    }

    @Override
    public PackLocationInfo location() {
        return this.delegate.location();
    }

    @Override
    public void close() {
        this.delegate.close();
    }
}
