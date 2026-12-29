package dev.anvilcraft.resource.cinnamomum.mixin;

import dev.anvilcraft.lib.v2.util.Util;
import dev.anvilcraft.resource.cinnamomum.pack.McpbPackAccess;
import dev.anvilcraft.resource.cinnamomum.pack.McpbResourcesSupplier;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.Pack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PackSelectionModel.EntryBase.class)
public abstract class PackSelectionModelEntryMixin implements McpbPackAccess {
    @Shadow
    @Final
    private Pack pack;

    @Override
    public @Nullable McpbResourcesSupplier cinnamomum$getMcpbSupplier() {
        return Util.castSafely(this.pack, McpbPackAccess.class)
            .map(McpbPackAccess::cinnamomum$getMcpbSupplier)
            .orElse(null);
    }
}
