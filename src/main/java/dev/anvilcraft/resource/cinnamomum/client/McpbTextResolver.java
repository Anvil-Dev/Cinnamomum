package dev.anvilcraft.resource.cinnamomum.client;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * 将 mcpb 中的名称或描述文本解析为本地化组件；若存在对应翻译键则翻译，否则按字面量显示。
 */
public final class McpbTextResolver {
    private McpbTextResolver() {
    }

    public static Component resolve(String raw) {
        if (raw.isEmpty()) {
            return Component.empty();
        }
        if (I18n.exists(raw)) {
            return Component.translatable(raw);
        }
        return Component.literal(raw);
    }
}
