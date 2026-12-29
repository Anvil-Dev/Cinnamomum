package dev.anvilcraft.resource.cinnamomum.mixin;

import dev.anvilcraft.resource.cinnamomum.mcpb.McpbPackType;
import dev.anvilcraft.resource.cinnamomum.pack.McpbPackSource;
import dev.anvilcraft.resource.cinnamomum.pack.McpbResourcesSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.util.FileUtil;
import net.minecraft.world.level.validation.DirectoryValidator;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * 在目录包发现阶段拦截包含 {@code config.json} 的目录或压缩包，改为构造 {@link McpbResourcesSupplier}。
 */
@Mixin(FolderRepositorySource.class)
public abstract class FolderRepositorySourceMixin {
    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    @Final
    private static PackSelectionConfig DISCOVERED_PACK_SELECTION_CONFIG;

    @Shadow
    @Final
    private Path folder;

    @Shadow
    @Final
    private PackType packType;

    @Shadow
    @Final
    private PackSource packSource;

    @Shadow
    @Final
    private DirectoryValidator validator;

    @Shadow
    protected abstract PackLocationInfo createDiscoveredFilePackInfo(Path content);

    @Inject(method = "loadPacks", at = @At("HEAD"), cancellable = true)
    private void cinnamomum$loadMcpbPacks(Consumer<Pack> result, CallbackInfo ci) {
        try {
            FileUtil.createDirectoriesSafe(this.folder);
            FolderRepositorySource.discoverPacks(this.folder, this.validator, (content, resources) -> {
                McpbPackSource mcpbSource = McpbPackSource.tryOpen(content);
                if (mcpbSource != null) {
                    Optional<McpbPackType> declaredType = mcpbSource.project().config().type();
                    if (declaredType.isPresent() && !declaredType.get().matches(this.packType)) {
                        return;
                    }
                    String fileName = content.getFileName().toString();
                    String packName = mcpbSource.project().config().packName();
                    Component title = packName.isBlank() ? Component.literal(fileName) : Component.literal(packName);
                    PackLocationInfo locationInfo = new PackLocationInfo(
                        "file/" + fileName,
                        title,
                        this.packSource,
                        Optional.empty()
                    );
                    McpbResourcesSupplier supplier = new McpbResourcesSupplier(
                        mcpbSource,
                        this.packType,
                        this.folder,
                        fileName
                    );
                    Pack pack = Pack.readMetaAndCreate(
                        locationInfo,
                        supplier,
                        this.packType,
                        DISCOVERED_PACK_SELECTION_CONFIG
                    );
                    if (pack != null) {
                        result.accept(pack);
                    }
                    return;
                }
                PackLocationInfo locationInfo = this.createDiscoveredFilePackInfo(content);
                Pack pack = Pack.readMetaAndCreate(
                    locationInfo,
                    resources,
                    this.packType,
                    DISCOVERED_PACK_SELECTION_CONFIG
                );
                if (pack != null) {
                    result.accept(pack);
                }
            });
        } catch (IOException e) {
            LOGGER.warn("Failed to list packs in {}", this.folder, e);
        }
        ci.cancel();
    }
}
