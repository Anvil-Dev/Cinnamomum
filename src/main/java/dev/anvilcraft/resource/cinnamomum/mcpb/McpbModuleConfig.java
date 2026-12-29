package dev.anvilcraft.resource.cinnamomum.mcpb;

import com.mojang.serialization.Codec;
import dev.anvilcraft.lib.v2.codec.CodecUtil;

import java.util.List;

/**
 * mcpb 模块目录中 {@code module.config.json} 的数据模型。
 */
public record McpbModuleConfig(
    String moduleName,
    String description,
    String supportVersion,
    int weight,
    List<String> breaks,
    List<String> bindings
) {
    public static final Codec<McpbModuleConfig> CODEC = CodecUtil.create(
        Codec.STRING.fieldOf("module_name").forGetter(McpbModuleConfig::moduleName),
        Codec.STRING.optionalFieldOf("description", "").forGetter(McpbModuleConfig::description),
        Codec.STRING.optionalFieldOf("support_version", "*").forGetter(McpbModuleConfig::supportVersion),
        Codec.INT.optionalFieldOf("weight", 0).forGetter(McpbModuleConfig::weight),
        Codec.STRING.listOf().optionalFieldOf("breaks", List.of()).forGetter(McpbModuleConfig::breaks),
        Codec.STRING.listOf().optionalFieldOf("bindings", List.of()).forGetter(McpbModuleConfig::bindings),
        McpbModuleConfig::new
    );
}
