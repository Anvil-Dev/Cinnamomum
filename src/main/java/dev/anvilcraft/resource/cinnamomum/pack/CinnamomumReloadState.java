package dev.anvilcraft.resource.cinnamomum.pack;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 记录已启用资源包的子模块配置是否发生变更，供退出资源包选择界面时触发重载。
 */
public final class CinnamomumReloadState {
    private static final AtomicBoolean RESOURCE_RELOAD_NEEDED = new AtomicBoolean(false);

    private CinnamomumReloadState() {
    }

    public static void markResourceReloadNeeded() {
        RESOURCE_RELOAD_NEEDED.set(true);
    }

    public static boolean consumeResourceReloadNeeded() {
        return RESOURCE_RELOAD_NEEDED.getAndSet(false);
    }
}
