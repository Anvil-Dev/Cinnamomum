package dev.anvilcraft.resource.cinnamomum.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.anvilcraft.resource.cinnamomum.Cinnamomum;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbModuleConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbProject;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbSetConfig;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * 抽象 mcpb 包的底层存储（目录或 ZIP 归档），提供项目解析与子层资源创建能力。
 */
public interface McpbPackSource {
    McpbProject project();

    /**
     * 创建一个与本次资源打开生命周期绑定的会话，用于在同一次 {@code openFull} 内共享 ZIP 句柄。
     */
    LayerSession openSession(PackLocationInfo location);

    @Nullable IoSupplier<InputStream> getRootFile(String relativePath);

    /**
     * 尝试将给定目录或 {@code .zip} 归档识别为 mcpb 包。
     * 若不包含有效的 {@code config.json} 则返回 {@code null}。
     */
    static @Nullable McpbPackSource tryOpen(Path content) {
        if (Files.isDirectory(content)) {
            return DirectoryMcpbPackSource.tryOpen(content);
        }
        String fileName = content.getFileName().toString().toLowerCase(Locale.ROOT);
        if (Files.isRegularFile(content) && fileName.endsWith(".zip")) {
            return ZipMcpbPackSource.tryOpen(content);
        }
        return null;
    }

    static String extractSetId(String fileName) {
        if (fileName.endsWith(".set.config.json")) {
            return fileName.substring(0, fileName.length() - ".set.config.json".length());
        }
        if (fileName.endsWith(".json")) {
            return fileName.substring(0, fileName.length() - ".json".length());
        }
        return fileName;
    }

    static @Nullable McpbConfig decodeConfig(InputStream stream, String sourceDesc) {
        JsonElement json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        DataResult<McpbConfig> result = McpbConfig.CODEC.parse(JsonOps.INSTANCE, json);
        if (result.isError()) {
            String message = result.error().map(DataResult.Error::message).orElse("unknown error");
            Cinnamomum.LOGGER.warn("Failed to parse mcpb config.json in {}: {}", sourceDesc, message);
            return null;
        }
        return result.getOrThrow();
    }

    static @Nullable McpbModuleConfig decodeModule(InputStream stream, String sourceDesc) {
        JsonElement json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        DataResult<McpbModuleConfig> result = McpbModuleConfig.CODEC.parse(JsonOps.INSTANCE, json);
        if (result.isError()) {
            String message = result.error().map(DataResult.Error::message).orElse("unknown error");
            Cinnamomum.LOGGER.warn("Failed to parse mcpb module.config.json in {}: {}", sourceDesc, message);
            return null;
        }
        return result.getOrThrow();
    }

    static @Nullable McpbSetConfig decodeSet(InputStream stream, String sourceDesc) {
        JsonElement json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        DataResult<McpbSetConfig> result = McpbSetConfig.CODEC.parse(JsonOps.INSTANCE, json);
        if (result.isError()) {
            String message = result.error().map(DataResult.Error::message).orElse("unknown error");
            Cinnamomum.LOGGER.warn("Failed to parse mcpb set config in {}: {}", sourceDesc, message);
            return null;
        }
        return result.getOrThrow();
    }

    static List<String> versionModuleKeys(McpbConfig config) {
        return List.copyOf(config.versionModules().keySet());
    }

    interface LayerSession {
        PackResources openLayer(String relativeSubPath);
    }
}
