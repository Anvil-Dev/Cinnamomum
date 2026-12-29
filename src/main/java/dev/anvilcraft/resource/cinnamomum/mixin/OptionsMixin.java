package dev.anvilcraft.resource.cinnamomum.mixin;

import dev.anvilcraft.resource.cinnamomum.client.CinnamomumClient;
import dev.anvilcraft.resource.cinnamomum.pack.CinnamomumReloadState;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/**
 * 外层启用包列表未发生变化时，若已启用资源包的子模块选择被修改，则强制触发资源重载。
 */
@Mixin(Options.class)
public abstract class OptionsMixin {
    @Redirect(
        method = "updateResourcePacks",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/List;equals(Ljava/lang/Object;)Z"
        )
    )
    private boolean cinnamomum$forceReloadOnModuleChange(List<String> newPacks, Object oldPacks) {
        boolean unchanged = newPacks.equals(oldPacks);
        boolean reloadNeeded = CinnamomumReloadState.consumeResourceReloadNeeded();
        if (reloadNeeded && CinnamomumClient.config().autoReloadOnApply) {
            return false;
        }
        return unchanged;
    }
}
