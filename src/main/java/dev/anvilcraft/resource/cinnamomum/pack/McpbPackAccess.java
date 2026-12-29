package dev.anvilcraft.resource.cinnamomum.pack;

import org.jspecify.annotations.Nullable;

/**
 * 为 {@code Pack} 与 {@code PackSelectionModel.EntryBase} 附加 mcpb 资源供应器访问入口。
 */
public interface McpbPackAccess {
    @Nullable McpbResourcesSupplier cinnamomum$getMcpbSupplier();
}
