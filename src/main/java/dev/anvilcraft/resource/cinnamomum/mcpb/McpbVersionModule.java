package dev.anvilcraft.resource.cinnamomum.mcpb;

import com.mojang.serialization.Codec;
import dev.anvilcraft.lib.v2.codec.CodecUtil;

import java.util.Optional;

/**
 * mcpb {@code config.json} 中单个版本覆盖模块声明。
 */
public record McpbVersionModule(
    String version,
    boolean strict,
    Optional<String> target
) {
    public static final Codec<McpbVersionModule> CODEC = CodecUtil.create(
        Codec.STRING.fieldOf("version").forGetter(McpbVersionModule::version),
        Codec.BOOL.optionalFieldOf("strict", false).forGetter(McpbVersionModule::strict),
        Codec.STRING.optionalFieldOf("target").forGetter(McpbVersionModule::target),
        McpbVersionModule::new
    );
}
