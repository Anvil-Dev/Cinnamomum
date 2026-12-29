package dev.anvilcraft.resource.cinnamomum.client;

import dev.anvilcraft.lib.v2.config.ConfigManager;
import dev.anvilcraft.resource.cinnamomum.Cinnamomum;
import dev.anvilcraft.resource.cinnamomum.pack.McpbResourcesSupplier;
import org.jspecify.annotations.Nullable;

/**
 * 客户端初始化入口，负责注册 AnvilLib 配置并绑定兼容选项读取器。
 */
public final class CinnamomumClient {
    private static @Nullable CinnamomumClientConfig config;

    private CinnamomumClient() {
    }

    public static void init() {
        CinnamomumClientConfig registered = ConfigManager.register(Cinnamomum.MOD_ID, CinnamomumClientConfig::new);
        config = registered;
        McpbResourcesSupplier.setAllowIncompatibleSupplier(() -> registered.allowIncompatibleModules);
    }

    public static CinnamomumClientConfig config() {
        CinnamomumClientConfig current = config;
        if (current != null) {
            return current;
        }
        return new CinnamomumClientConfig();
    }
}
