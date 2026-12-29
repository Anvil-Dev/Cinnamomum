package dev.anvilcraft.resource.cinnamomum.mixin;

import dev.anvilcraft.lib.v2.ui.flexible.ButtonRenderer;
import dev.anvilcraft.lib.v2.ui.flexible.ButtonType;
import dev.anvilcraft.lib.v2.util.Util;
import dev.anvilcraft.resource.cinnamomum.Cinnamomum;
import dev.anvilcraft.resource.cinnamomum.client.McpbConfigScreen;
import dev.anvilcraft.resource.cinnamomum.pack.McpbPackAccess;
import dev.anvilcraft.resource.cinnamomum.pack.McpbResourcesSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 在可配置的 mcpb 资源包/数据包条目右侧注入配置按钮，使用 AnvilLib {@link ButtonRenderer} 绘制。
 */
@Mixin(TransferableSelectionList.PackEntry.class)
public abstract class TransferableSelectionListPackEntryMixin extends TransferableSelectionList.Entry {
    @Unique
    private static final int CINNAMOMUM$BUTTON_SIZE = 18;

    @Unique
    private static final Identifier CINNAMOMUM$CONFIG_ICON = Identifier.fromNamespaceAndPath(
        Cinnamomum.MOD_ID,
        "textures/gui/sprites/config_icon.png"
    );

    @Unique
    private static final Component CINNAMOMUM$CONFIGURE_TOOLTIP = Component.translatable(
        "cinnamomum.gui.configure_tooltip"
    );

    @Shadow
    @Final
    private TransferableSelectionList parent;

    @Shadow
    @Final
    protected Minecraft minecraft;

    @Shadow
    @Final
    private PackSelectionModel.Entry pack;

    @Unique
    private final ButtonRenderer cinnamomum$buttonRenderer = Util.run(
        new ButtonRenderer(),
        renderer -> renderer.shaded1px().buttonType(ButtonType.MOMENTARY).basedOnMouse()
    );

    private TransferableSelectionListPackEntryMixin(TransferableSelectionList owner) {
        owner.super();
    }

    @Unique
    private @Nullable McpbResourcesSupplier cinnamomum$findConfigurableSupplier() {
        McpbResourcesSupplier supplier = Util.castSafely(this.pack, McpbPackAccess.class)
            .map(McpbPackAccess::cinnamomum$getMcpbSupplier)
            .orElse(null);
        if (supplier == null || !supplier.project().hasConfigurableOptions()) {
            return null;
        }
        return supplier;
    }

    @Unique
    private int cinnamomum$buttonX() {
        return this.getContentRight() - CINNAMOMUM$BUTTON_SIZE - 2;
    }

    @Unique
    private int cinnamomum$buttonY() {
        return this.getContentY() + (TransferableSelectionList.PackEntry.ICON_SIZE - CINNAMOMUM$BUTTON_SIZE) / 2;
    }

    @Unique
    private boolean cinnamomum$isOverButton(double mouseX, double mouseY) {
        int x = this.cinnamomum$buttonX();
        int y = this.cinnamomum$buttonY();
        return mouseX >= x
            && mouseX < x + CINNAMOMUM$BUTTON_SIZE
            && mouseY >= y
            && mouseY < y + CINNAMOMUM$BUTTON_SIZE;
    }

    @ModifyArg(
        method = "extractContent",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/StringWidget;setMaxWidth(I)V"
        )
    )
    private int cinnamomum$shrinkNameWidth(int originalWidth) {
        if (this.cinnamomum$findConfigurableSupplier() != null) {
            return Math.max(20, originalWidth - CINNAMOMUM$BUTTON_SIZE - 4);
        }
        return originalWidth;
    }

    @ModifyArg(
        method = "extractContent",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/MultiLineTextWidget;setMaxWidth(I)V"
        )
    )
    private int cinnamomum$shrinkDescriptionWidth(int originalWidth) {
        if (this.cinnamomum$findConfigurableSupplier() != null) {
            return Math.max(20, originalWidth - CINNAMOMUM$BUTTON_SIZE - 4);
        }
        return originalWidth;
    }

    @Inject(method = "extractContent", at = @At("RETURN"))
    private void cinnamomum$renderConfigButton(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        boolean hovered,
        float a,
        CallbackInfo ci
    ) {
        if (this.cinnamomum$findConfigurableSupplier() == null) {
            return;
        }
        int btnX = this.cinnamomum$buttonX();
        int btnY = this.cinnamomum$buttonY();
        try (ButtonRenderer.Scope scope = this.cinnamomum$buttonRenderer.open()) {
            scope.graphics(graphics)
                .pos(btnX, btnY)
                .size(CINNAMOMUM$BUTTON_SIZE, CINNAMOMUM$BUTTON_SIZE)
                .mousePos(mouseX, mouseY)
                .render();
        }
        int iconOffset = (CINNAMOMUM$BUTTON_SIZE - 12) / 2;
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            CINNAMOMUM$CONFIG_ICON,
            btnX + iconOffset,
            btnY + iconOffset,
            0f,
            0f,
            12,
            12,
            12,
            12
        );
        if (this.cinnamomum$isOverButton(mouseX, mouseY)) {
            ((TransferableSelectionListAccessor) this.parent).cinnamomum$handleCursor(graphics);
            graphics.setTooltipForNextFrame(
                this.minecraft.font,
                List.of(CINNAMOMUM$CONFIGURE_TOOLTIP.getVisualOrderText()),
                mouseX,
                mouseY
            );
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void cinnamomum$handleConfigClick(
        MouseButtonEvent event,
        boolean doubleClick,
        CallbackInfoReturnable<Boolean> cir
    ) {
        McpbResourcesSupplier supplier = this.cinnamomum$findConfigurableSupplier();
        if (supplier == null || event.button() != 0) {
            return;
        }
        if (!this.cinnamomum$isOverButton(event.x(), event.y())) {
            return;
        }
        this.cinnamomum$buttonRenderer.onPress((int) event.x(), (int) event.y());
        this.cinnamomum$buttonRenderer.onRelease();
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        TransferableSelectionListAccessor accessor = (TransferableSelectionListAccessor) this.parent;
        this.minecraft.setScreen(new McpbConfigScreen(accessor.cinnamomum$getScreen(), supplier, this.pack.isSelected()));
        cir.setReturnValue(true);
    }
}
