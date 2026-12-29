package dev.anvilcraft.resource.cinnamomum.mcpb;

import com.mojang.serialization.Codec;
import dev.anvilcraft.lib.v2.codec.CodecUtil;

import java.util.List;

/**
 * mcpb 合集目录中 {@code *.set.config.json} 的数据模型。
 */
public record McpbSetConfig(
    String setName,
    String description,
    List<String> modules
) {
    public static final Codec<McpbSetConfig> CODEC = CodecUtil.create(
        Codec.STRING.fieldOf("set_name").forGetter(McpbSetConfig::setName),
        Codec.STRING.optionalFieldOf("description", "").forGetter(McpbSetConfig::description),
        Codec.STRING.listOf().optionalFieldOf("modules", List.of()).forGetter(McpbSetConfig::modules),
        McpbSetConfig::new
    );
}
