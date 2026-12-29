package dev.anvilcraft.resource.cinnamomum.client;

import dev.anvilcraft.lib.v2.config.Comment;
import dev.anvilcraft.lib.v2.config.Config;
import dev.anvilcraft.lib.v2.config.ConfigScreenStyle;
import net.neoforged.fml.config.ModConfig;

/**
 * Cinnamomum 客户端配置，通过 AnvilLib Config 自动生成配置与侧栏界面。
 */
@Config(name = "cinnamomum", type = ModConfig.Type.CLIENT, screenStyle = ConfigScreenStyle.SIDEBAR)
public class CinnamomumClientConfig {
    @Comment("Allow selecting modules whose support_version does not match the current Minecraft version.")
    public boolean allowIncompatibleModules = false;

    @Comment("Show module weight badges in the pack configuration screen.")
    public boolean showModuleWeights = true;

    @Comment("Automatically reload resource packs when closing the pack screen after editing module selections.")
    public boolean autoReloadOnApply = true;
}
