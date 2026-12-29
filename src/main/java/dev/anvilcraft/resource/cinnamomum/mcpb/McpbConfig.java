package dev.anvilcraft.resource.cinnamomum.mcpb;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.anvilcraft.lib.v2.codec.CodecUtil;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * mcpb 仓库根目录 {@code config.json} 的数据模型。
 *
 * <p>{@code versionModules} 以 {@link LinkedHashMap} 保存声明顺序，用于同版本模块按定义顺序依次覆盖。
 */
public record McpbConfig(
    String packName,
    String author,
    String description,
    String version,
    String basePath,
    Optional<String> setsPath,
    Optional<String> icon,
    Optional<String> license,
    String mainModule,
    Optional<McpbPackType> type,
    Optional<String> suggestedVersion,
    boolean versionReverse,
    Map<String, McpbVersionModule> versionModules,
    Optional<String> defaultSet,
    List<String> defaultModules
) {
    private static final Codec<Map<String, McpbVersionModule>> ORDERED_VERSION_MODULES_CODEC =
        Codec.PASSTHROUGH.flatXmap(
            dynamic -> {
                JsonElement element = dynamic.convert(JsonOps.INSTANCE).getValue();
                if (!element.isJsonObject()) {
                    return DataResult.error(() -> "version_modules must be a JSON object");
                }
                JsonObject obj = element.getAsJsonObject();
                Map<String, McpbVersionModule> result = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                    DataResult<McpbVersionModule> decoded = McpbVersionModule.CODEC.parse(JsonOps.INSTANCE, entry.getValue());
                    if (decoded.isError()) {
                        String message = decoded.error().map(DataResult.Error::message).orElse("unknown error");
                        return DataResult.error(() -> "Invalid version module '" + entry.getKey() + "': " + message);
                    }
                    result.put(entry.getKey(), decoded.getOrThrow());
                }
                return DataResult.success(Collections.unmodifiableMap(result));
            },
            map -> {
                JsonObject obj = new JsonObject();
                for (Map.Entry<String, McpbVersionModule> entry : map.entrySet()) {
                    DataResult<JsonElement> encoded = McpbVersionModule.CODEC.encodeStart(JsonOps.INSTANCE, entry.getValue());
                    if (encoded.isError()) {
                        String message = encoded.error().map(DataResult.Error::message).orElse("unknown error");
                        return DataResult.error(() -> "Failed to encode version module '" + entry.getKey() + "': " + message);
                    }
                    obj.add(entry.getKey(), encoded.getOrThrow());
                }
                return DataResult.success(new com.mojang.serialization.Dynamic<>(JsonOps.INSTANCE, obj));
            }
        );

    public static final Codec<McpbConfig> CODEC = CodecUtil.create(
        Codec.STRING.fieldOf("pack_name").forGetter(McpbConfig::packName),
        Codec.STRING.optionalFieldOf("author", "").forGetter(McpbConfig::author),
        Codec.STRING.optionalFieldOf("description", "").forGetter(McpbConfig::description),
        Codec.STRING.optionalFieldOf("version", "0.0.0").forGetter(McpbConfig::version),
        Codec.STRING.fieldOf("base_path").forGetter(McpbConfig::basePath),
        Codec.STRING.optionalFieldOf("sets_path").forGetter(McpbConfig::setsPath),
        Codec.STRING.optionalFieldOf("icon").forGetter(McpbConfig::icon),
        Codec.STRING.optionalFieldOf("license").forGetter(McpbConfig::license),
        Codec.STRING.fieldOf("main_module").forGetter(McpbConfig::mainModule),
        McpbPackType.CODEC.optionalFieldOf("type").forGetter(McpbConfig::type),
        Codec.STRING.optionalFieldOf("suggested_version").forGetter(McpbConfig::suggestedVersion),
        Codec.BOOL.optionalFieldOf("version_reverse", false).forGetter(McpbConfig::versionReverse),
        ORDERED_VERSION_MODULES_CODEC.optionalFieldOf("version_modules", Map.of()).forGetter(McpbConfig::versionModules),
        Codec.STRING.optionalFieldOf("default_set").forGetter(McpbConfig::defaultSet),
        Codec.STRING.listOf().optionalFieldOf("default_modules", List.of()).forGetter(McpbConfig::defaultModules),
        McpbConfig::new
    );

    public String normalizedBasePath() {
        return normalizeRelativePath(this.basePath);
    }

    public Optional<String> normalizedSetsPath() {
        return this.setsPath.map(McpbConfig::normalizeRelativePath).filter(path -> !path.isEmpty());
    }

    public Optional<String> normalizedIconPath() {
        return this.icon.map(McpbConfig::normalizeRelativePath).filter(path -> !path.isEmpty());
    }

    public static String normalizeRelativePath(String rawPath) {
        String normalized = rawPath.replace('\\', '/').trim();
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
