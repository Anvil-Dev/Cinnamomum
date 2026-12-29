package dev.anvilcraft.resource.cinnamomum.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TransferableSelectionList.class)
public interface TransferableSelectionListAccessor {
    @Accessor("screen")
    PackSelectionScreen cinnamomum$getScreen();

    @Invoker("handleCursor")
    void cinnamomum$handleCursor(GuiGraphicsExtractor graphics);
}
