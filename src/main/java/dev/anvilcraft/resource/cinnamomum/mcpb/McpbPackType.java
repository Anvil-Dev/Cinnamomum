package dev.anvilcraft.resource.cinnamomum.mcpb;

import com.mojang.serialization.Codec;
import dev.anvilcraft.lib.v2.codec.CodecUtil;
import net.minecraft.server.packs.PackType;

/**
 * mcpb 配置文件 {@code type} 字段对应的包类型枚举。
 */
public enum McpbPackType {
    RESOURCE,
    DATA;

    public static final Codec<McpbPackType> CODEC = CodecUtil.enumCodecInLowerName(McpbPackType.class);

    public boolean matches(PackType packType) {
        return switch (this) {
            case RESOURCE -> packType == PackType.CLIENT_RESOURCES;
            case DATA -> packType == PackType.SERVER_DATA;
        };
    }
}
