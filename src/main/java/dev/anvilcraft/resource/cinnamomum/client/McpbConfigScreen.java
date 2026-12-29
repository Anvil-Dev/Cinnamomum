package dev.anvilcraft.resource.cinnamomum.client;

import dev.anvilcraft.lib.v2.ui.flexible.ButtonRenderer;
import dev.anvilcraft.lib.v2.ui.flexible.ButtonType;
import dev.anvilcraft.lib.v2.util.Util;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbModuleConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbProject;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbSetConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.ModuleSelectionRules;
import dev.anvilcraft.resource.cinnamomum.pack.CinnamomumReloadState;
import dev.anvilcraft.resource.cinnamomum.pack.McpbResourcesSupplier;
import dev.anvilcraft.resource.cinnamomum.pack.PackSelectionStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * mcpb 资源包/数据包的子模块配置界面，提供预设合集切换、实时冲突与传递绑定校验。
 */
public class McpbConfigScreen extends Screen {
    private static final int LIST_ROW_HEIGHT = 36;
    private static final int LIST_ROW_WIDTH = 340;
    private static final int SEARCH_WIDTH = 180;
    private static final int PRESET_WIDTH = 140;
    private static final String CUSTOM_SET_TOKEN = "";

    private final Screen parentScreen;
    private final McpbResourcesSupplier supplier;
    private final McpbProject project;
    private final boolean packCurrentlySelected;
    private final String currentMcVersion;
    private final boolean allowIncompatible;
    private final Set<String> initialSelection;
    private Set<String> currentSelection;
    private String activeSetId;

    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private final ButtonRenderer weightBadgeRenderer = Util.run(
        new ButtonRenderer(),
        renderer -> renderer.dark().flat().buttonType(ButtonType.DISPLAY)
    );

    private @Nullable EditBox searchBox;
    private @Nullable CycleButton<String> presetButton;
    private @Nullable ModuleList moduleList;
    private String searchQuery = "";
    private boolean updatingPresetButton = false;

    public McpbConfigScreen(Screen parentScreen, McpbResourcesSupplier supplier, boolean packCurrentlySelected) {
        super(McpbTextResolver.resolve(supplier.project().config().packName()));
        this.parentScreen = parentScreen;
        this.supplier = supplier;
        this.project = supplier.project();
        this.packCurrentlySelected = packCurrentlySelected;
        this.currentMcVersion = SharedConstants.getCurrentVersion().name();
        this.allowIncompatible = CinnamomumClient.config().allowIncompatibleModules;
        Set<String> loaded = PackSelectionStorage.loadSelectedModules(
            supplier,
            this.currentMcVersion,
            this.allowIncompatible
        );
        this.initialSelection = Set.copyOf(loaded);
        this.currentSelection = new LinkedHashSet<>(loaded);
        this.activeSetId = ModuleSelectionRules.detectActiveSet(
            this.project,
            this.currentSelection,
            this.currentMcVersion,
            this.allowIncompatible
        );
    }

    @Override
    protected void init() {
        McpbConfig config = this.project.config();
        boolean hasSets = !this.project.sets().isEmpty();
        this.layout.setHeaderHeight(58);

        LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(this.getTitle(), this.font));

        Component subtitle = config.author().isBlank()
            ? Component.translatable("cinnamomum.gui.subtitle_version_only", config.version())
            : Component.translatable("cinnamomum.gui.subtitle_with_author", config.version(), config.author());
        header.addChild(new StringWidget(subtitle.copy().withStyle(ChatFormatting.GRAY), this.font));

        LinearLayout controlsRow = LinearLayout.horizontal().spacing(8);
        int effectiveSearchWidth = hasSets ? SEARCH_WIDTH : LIST_ROW_WIDTH - 20;
        this.searchBox = new EditBox(this.font, 0, 0, effectiveSearchWidth, 18, Component.empty());
        this.searchBox.setHint(Component.translatable("cinnamomum.gui.search_hint").withStyle(EditBox.SEARCH_HINT_STYLE));
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(value -> {
            this.searchQuery = value;
            this.rebuildModuleEntries(false);
        });
        controlsRow.addChild(this.searchBox);

        if (hasSets) {
            List<String> presetValues = new ArrayList<>();
            presetValues.add(CUSTOM_SET_TOKEN);
            presetValues.addAll(this.project.sets().keySet());
            this.presetButton = CycleButton.builder(this::formatSetLabel, this.activeSetId)
                .withValues(presetValues)
                .withTooltip(setId -> {
                    if (setId.isEmpty()) {
                        return null;
                    }
                    McpbSetConfig setConfig = this.project.sets().get(setId);
                    if (setConfig == null || setConfig.description().isBlank()) {
                        return null;
                    }
                    return Tooltip.create(McpbTextResolver.resolve(setConfig.description()));
                })
                .create(
                    0,
                    0,
                    PRESET_WIDTH,
                    18,
                    Component.translatable("cinnamomum.gui.preset_label"),
                    (button, value) -> {
                        if (this.updatingPresetButton || value.isEmpty()) {
                            return;
                        }
                        this.activeSetId = value;
                        this.currentSelection = new LinkedHashSet<>(ModuleSelectionRules.applySet(
                            this.project,
                            value,
                            this.currentMcVersion,
                            this.allowIncompatible
                        ));
                        this.rebuildModuleEntries(true);
                    }
                );
            controlsRow.addChild(this.presetButton);
        }
        header.addChild(controlsRow);

        this.moduleList = this.layout.addToContents(
            new ModuleList(this.minecraft, this.width, this.layout.getContentHeight(), this.layout.getHeaderHeight())
        );

        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(Component.translatable("cinnamomum.gui.reset"), button -> {
            this.currentSelection = new LinkedHashSet<>(
                this.project.resolveDefaultModules(this.currentMcVersion, this.allowIncompatible)
            );
            this.syncActiveSet();
            this.rebuildModuleEntries(true);
        }).width(90).build());
        footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).width(90).build());
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.saveAndClose()).width(90).build());

        this.layout.visitWidgets(this::addRenderableWidget);
        this.repositionElements();
        this.rebuildModuleEntries(false);
    }

    @Override
    protected void setInitialFocus() {
        if (this.searchBox != null) {
            this.setInitialFocus(this.searchBox);
        } else {
            super.setInitialFocus();
        }
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        if (this.moduleList != null) {
            this.moduleList.updateSizeAndPosition(
                this.width,
                this.layout.getContentHeight(),
                0,
                this.layout.getHeaderHeight()
            );
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parentScreen);
    }

    private void saveAndClose() {
        Optional<String> savedSet = this.activeSetId.isEmpty() ? Optional.empty() : Optional.of(this.activeSetId);
        PackSelectionStorage.saveSelectedModules(this.supplier, savedSet, this.currentSelection);
        if (this.supplier.packType() == PackType.CLIENT_RESOURCES
            && this.packCurrentlySelected
            && !this.currentSelection.equals(this.initialSelection)) {
            CinnamomumReloadState.markResourceReloadNeeded();
        }
        this.minecraft.setScreen(this.parentScreen);
    }

    private Component formatSetLabel(String setId) {
        if (setId.isEmpty()) {
            return Component.translatable("cinnamomum.gui.preset_custom");
        }
        McpbSetConfig setConfig = this.project.sets().get(setId);
        if (setConfig == null) {
            return Component.literal(setId);
        }
        return McpbTextResolver.resolve(setConfig.setName());
    }

    private void syncActiveSet() {
        this.activeSetId = ModuleSelectionRules.detectActiveSet(
            this.project,
            this.currentSelection,
            this.currentMcVersion,
            this.allowIncompatible
        );
        if (this.presetButton != null) {
            this.updatingPresetButton = true;
            this.presetButton.setValue(this.activeSetId);
            this.updatingPresetButton = false;
        }
    }

    private void rebuildModuleEntries(boolean preserveScroll) {
        if (this.moduleList == null) {
            return;
        }
        double previousScroll = preserveScroll ? this.moduleList.scrollAmount() : 0d;
        this.moduleList.clearEntries();
        String lowerQuery = this.searchQuery.toLowerCase(Locale.ROOT).trim();

        List<Map.Entry<String, McpbModuleConfig>> ordered = this.project.modules().entrySet().stream()
            .sorted(Comparator
                .comparingInt((Map.Entry<String, McpbModuleConfig> entry) -> entry.getValue().weight())
                .thenComparing(Map.Entry::getKey))
            .toList();

        for (Map.Entry<String, McpbModuleConfig> entry : ordered) {
            String moduleId = entry.getKey();
            McpbModuleConfig moduleConfig = entry.getValue();
            if (!lowerQuery.isEmpty() && !matchesSearch(moduleId, moduleConfig, lowerQuery)) {
                continue;
            }
            this.moduleList.addModuleEntry(new ModuleEntry(moduleId, moduleConfig));
        }

        if (this.moduleList.children().isEmpty()) {
            this.moduleList.addModuleEntry(new EmptyEntry());
        }
        if (preserveScroll) {
            this.moduleList.setScrollAmount(previousScroll);
        } else {
            this.moduleList.refreshScrollAmount();
        }
    }

    private static boolean matchesSearch(String moduleId, McpbModuleConfig config, String lowerQuery) {
        if (moduleId.toLowerCase(Locale.ROOT).contains(lowerQuery)) {
            return true;
        }
        Component resolvedName = McpbTextResolver.resolve(config.moduleName());
        if (resolvedName.getString().toLowerCase(Locale.ROOT).contains(lowerQuery)) {
            return true;
        }
        Component resolvedDesc = McpbTextResolver.resolve(config.description());
        return resolvedDesc.getString().toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    private String formatModuleList(List<String> moduleIds) {
        return moduleIds.stream()
            .map(id -> {
                McpbModuleConfig config = this.project.modules().get(id);
                if (config == null) {
                    return id;
                }
                return McpbTextResolver.resolve(config.moduleName()).getString();
            })
            .collect(Collectors.joining(", "));
    }

    private class ModuleList extends ContainerObjectSelectionList<EntryBase> {
        ModuleList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, LIST_ROW_HEIGHT);
            this.centerListVertically = false;
        }

        @Override
        public int getRowWidth() {
            return Math.min(LIST_ROW_WIDTH, Math.max(200, this.width - 24));
        }

        @Override
        protected int scrollBarX() {
            return this.getRowRight() + 6;
        }

        void addModuleEntry(EntryBase entry) {
            this.addEntry(entry);
        }
    }

    private abstract static class EntryBase extends ContainerObjectSelectionList.Entry<EntryBase> {
    }

    private class EmptyEntry extends EntryBase {
        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
            graphics.centeredText(
                McpbConfigScreen.this.font,
                Component.translatable("cinnamomum.gui.empty_modules").withStyle(ChatFormatting.GRAY),
                this.getContentX() + this.getContentWidth() / 2,
                this.getContentYMiddle() - 4,
                0xFFAAAAAA
            );
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private class ModuleEntry extends EntryBase {
        private final String moduleId;
        private final McpbModuleConfig config;
        private final boolean selected;
        private final boolean compatible;
        private final ModuleSelectionRules.SelectionBlock block;
        private final Checkbox checkbox;
        private final List<FormattedCharSequence> tooltipLines;

        ModuleEntry(String moduleId, McpbModuleConfig config) {
            this.moduleId = moduleId;
            this.config = config;
            this.selected = McpbConfigScreen.this.currentSelection.contains(moduleId);
            this.compatible = ModuleSelectionRules.isVersionCompatible(config, McpbConfigScreen.this.currentMcVersion);
            this.block = this.selected
                ? new ModuleSelectionRules.SelectionBlock(List.of(), List.of(), List.of())
                : ModuleSelectionRules.checkCanSelect(
                    McpbConfigScreen.this.project,
                    McpbConfigScreen.this.currentSelection,
                    moduleId,
                    McpbConfigScreen.this.currentMcVersion,
                    McpbConfigScreen.this.allowIncompatible
                );
            this.checkbox = Checkbox.builder(Component.empty(), McpbConfigScreen.this.font)
                .selected(this.selected)
                .onValueChange((box, value) -> this.toggle(value))
                .build();
            this.checkbox.active = this.selected || !this.block.isBlocked();
            this.tooltipLines = this.buildTooltipLines();
        }

        private void toggle(boolean enable) {
            if (enable) {
                McpbConfigScreen.this.currentSelection = new LinkedHashSet<>(ModuleSelectionRules.selectModule(
                    McpbConfigScreen.this.project,
                    McpbConfigScreen.this.currentSelection,
                    this.moduleId,
                    McpbConfigScreen.this.currentMcVersion,
                    McpbConfigScreen.this.allowIncompatible
                ));
            } else {
                McpbConfigScreen.this.currentSelection = new LinkedHashSet<>(ModuleSelectionRules.deselectModule(
                    McpbConfigScreen.this.project,
                    McpbConfigScreen.this.currentSelection,
                    this.moduleId
                ));
            }
            McpbConfigScreen.this.syncActiveSet();
            McpbConfigScreen.this.rebuildModuleEntries(true);
        }

        private List<FormattedCharSequence> buildTooltipLines() {
            List<Component> raw = new ArrayList<>();
            raw.add(McpbTextResolver.resolve(this.config.moduleName()).copy().withStyle(ChatFormatting.BOLD));
            raw.add(Component.translatable("cinnamomum.gui.module_id", this.moduleId).withStyle(ChatFormatting.DARK_GRAY));
            if (!this.config.description().isBlank()) {
                raw.add(McpbTextResolver.resolve(this.config.description()).copy().withStyle(ChatFormatting.GRAY));
            }
            raw.add(Component.translatable("cinnamomum.gui.support_version", this.config.supportVersion())
                .withStyle(this.compatible ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
            if (!this.compatible) {
                raw.add(Component.translatable(
                    "cinnamomum.gui.tooltip.incompatible",
                    McpbConfigScreen.this.currentMcVersion,
                    this.config.supportVersion()
                ).withStyle(ChatFormatting.RED));
            }
            if (!this.config.bindings().isEmpty()) {
                raw.add(Component.translatable(
                    "cinnamomum.gui.tooltip.bindings",
                    McpbConfigScreen.this.formatModuleList(this.config.bindings())
                ).withStyle(ChatFormatting.AQUA));
            }
            if (!this.config.breaks().isEmpty()) {
                raw.add(Component.translatable(
                    "cinnamomum.gui.tooltip.breaks",
                    McpbConfigScreen.this.formatModuleList(this.config.breaks())
                ).withStyle(ChatFormatting.GOLD));
            }
            if (!this.block.conflicts().isEmpty()) {
                raw.add(Component.translatable(
                    "cinnamomum.gui.tooltip.conflict",
                    McpbConfigScreen.this.formatModuleList(this.block.conflicts())
                ).withStyle(ChatFormatting.RED));
            }
            if (!this.block.missingBindings().isEmpty()) {
                raw.add(Component.translatable(
                    "cinnamomum.gui.tooltip.missing_bindings",
                    String.join(", ", this.block.missingBindings())
                ).withStyle(ChatFormatting.RED));
            }
            if (!this.block.incompatibleModules().isEmpty()) {
                raw.add(Component.translatable(
                    "cinnamomum.gui.tooltip.incompatible_bindings",
                    McpbConfigScreen.this.formatModuleList(this.block.incompatibleModules())
                ).withStyle(ChatFormatting.RED));
            }
            if (this.selected) {
                List<String> dependents = ModuleSelectionRules.findSelectedDependents(
                    McpbConfigScreen.this.project,
                    McpbConfigScreen.this.currentSelection,
                    this.moduleId
                );
                if (!dependents.isEmpty()) {
                    raw.add(Component.translatable(
                        "cinnamomum.gui.tooltip.cascade_deselect",
                        McpbConfigScreen.this.formatModuleList(dependents)
                    ).withStyle(ChatFormatting.YELLOW));
                }
            }

            List<FormattedCharSequence> wrapped = new ArrayList<>();
            for (Component line : raw) {
                wrapped.addAll(McpbConfigScreen.this.font.split(line, 240));
            }
            return wrapped;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
            int rowX = this.getContentX();
            int rowY = this.getContentY();
            int rowWidth = this.getContentWidth();
            int rowHeight = this.getContentHeight();

            if (hovered) {
                graphics.fill(rowX, rowY, rowX + rowWidth, rowY + rowHeight, 0x33FFFFFF);
            }
            if (!this.compatible) {
                graphics.fill(rowX, rowY, rowX + 2, rowY + rowHeight, 0xFFD9534F);
            }

            this.checkbox.setPosition(rowX + 4, rowY + (rowHeight - Checkbox.getBoxSize(McpbConfigScreen.this.font)) / 2);
            this.checkbox.extractRenderState(graphics, mouseX, mouseY, a);

            int textX = rowX + 26;
            int badgeReserved = 0;
            if (CinnamomumClient.config().showModuleWeights) {
                Component weightText = Component.translatable("cinnamomum.gui.weight_badge", this.config.weight())
                    .withStyle(ChatFormatting.GRAY);
                int badgeWidth = McpbConfigScreen.this.font.width(weightText) + 10;
                int badgeHeight = McpbConfigScreen.this.font.lineHeight + 6;
                int badgeX = rowX + rowWidth - badgeWidth - 4;
                int badgeY = rowY + 3;
                try (ButtonRenderer.Scope scope = McpbConfigScreen.this.weightBadgeRenderer.open()) {
                    scope.graphics(graphics)
                        .font(McpbConfigScreen.this.font)
                        .pos(badgeX, badgeY)
                        .size(badgeWidth, badgeHeight)
                        .text(weightText)
                        .textOffset(2, 0)
                        .render();
                }
                badgeReserved = badgeWidth + 8;
            }

            int maxTextWidth = Math.max(40, rowWidth - 32 - badgeReserved);
            Component name = McpbTextResolver.resolve(this.config.moduleName());
            int nameColor = this.checkbox.active ? 0xFFFFFFFF : 0xFF999999;
            if (!this.compatible) {
                name = name.copy().append(Component.literal(" "))
                    .append(Component.translatable("cinnamomum.gui.incompatible_badge").withStyle(ChatFormatting.RED));
            }
            String trimmedName = McpbConfigScreen.this.font.plainSubstrByWidth(name.getString(), maxTextWidth);
            graphics.text(McpbConfigScreen.this.font, trimmedName, textX, rowY + 5, nameColor);

            String descText = McpbTextResolver.resolve(this.config.description()).getString();
            if (!descText.isBlank()) {
                String trimmedDesc = McpbConfigScreen.this.font.plainSubstrByWidth(descText, rowWidth - 36);
                if (!trimmedDesc.equals(descText) && trimmedDesc.length() > 1) {
                    trimmedDesc = trimmedDesc.substring(0, trimmedDesc.length() - 1) + "…";
                }
                graphics.text(McpbConfigScreen.this.font, trimmedDesc, textX, rowY + 18, 0xFFAAAAAA);
            }

            if (hovered) {
                graphics.setTooltipForNextFrame(McpbConfigScreen.this.font, this.tooltipLines, mouseX, mouseY);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(this.checkbox);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(this.checkbox);
        }
    }
}
