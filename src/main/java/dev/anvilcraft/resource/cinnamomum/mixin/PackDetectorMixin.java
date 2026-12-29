package dev.anvilcraft.resource.cinnamomum.mixin;

import net.minecraft.server.packs.repository.PackDetector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * 放行包含 {@code config.json} 的目录型 mcpb 包，使其在扫描与拖拽导入时均被识别。
 */
@Mixin(PackDetector.class)
public abstract class PackDetectorMixin {
    @Redirect(
        method = "detectPackResources",
        at = @At(
            value = "INVOKE",
            target = "Ljava/nio/file/Files;isRegularFile(Ljava/nio/file/Path;[Ljava/nio/file/LinkOption;)Z"
        )
    )
    private boolean cinnamomum$allowMcpbDirectory(Path path, LinkOption[] options) {
        if (Files.isRegularFile(path, options)) {
            return true;
        }
        Path fileName = path.getFileName();
        Path parent = path.getParent();
        if (fileName != null && parent != null && "pack.mcmeta".equals(fileName.toString())) {
            return Files.isRegularFile(parent.resolve("config.json"), options);
        }
        return false;
    }
}
