package dev.anvilcraft.resource.cinnamomum.mixin;

import dev.anvilcraft.lib.v2.util.Util;
import dev.anvilcraft.resource.cinnamomum.pack.McpbPackAccess;
import dev.anvilcraft.resource.cinnamomum.pack.McpbResourcesSupplier;
import net.minecraft.server.packs.repository.Pack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Pack.class)
public abstract class PackMixin implements McpbPackAccess {
    @Shadow
    @Final
    private Pack.ResourcesSupplier resources;

    @Override
    public @Nullable McpbResourcesSupplier cinnamomum$getMcpbSupplier() {
        return Util.castSafely(this.resources, McpbResourcesSupplier.class).orElse(null);
    }
}
