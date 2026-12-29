package dev.anvilcraft.resource.cinnamomum.mcpb;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 已解析的 mcpb 包项目，包含主配置、可选模块映射、预设合集与版本模块声明顺序。
 */
public record McpbProject(
    McpbConfig config,
    Map<String, McpbModuleConfig> modules,
    Map<String, McpbSetConfig> sets,
    List<String> versionModuleOrder
) {
    public McpbProject {
        Map<String, McpbModuleConfig> sortedModules = new LinkedHashMap<>();
        modules.entrySet().stream()
            .sorted(Map.Entry.comparingByKey(String::compareToIgnoreCase))
            .forEach(entry -> sortedModules.put(entry.getKey(), entry.getValue()));
        modules = Collections.unmodifiableMap(sortedModules);

        Map<String, McpbSetConfig> sortedSets = new LinkedHashMap<>();
        sets.entrySet().stream()
            .sorted(Map.Entry.comparingByKey(String::compareToIgnoreCase))
            .forEach(entry -> sortedSets.put(entry.getKey(), entry.getValue()));
        sets = Collections.unmodifiableMap(sortedSets);

        versionModuleOrder = List.copyOf(new ArrayList<>(versionModuleOrder));
    }

    public boolean hasConfigurableOptions() {
        return !this.modules.isEmpty() || !this.sets.isEmpty();
    }

    /**
     * 计算无用户配置时应采用的初始模块集合。
     * 优先使用 {@code default_modules}（若非空），其次匹配 {@code default_set}，否则返回空集合（仅主模块）。
     */
    public Set<String> resolveDefaultModules(String currentMcVersion, boolean allowIncompatible) {
        if (!this.config.defaultModules().isEmpty()) {
            return ModuleSelectionRules.sanitizeSelection(
                this,
                this.config.defaultModules(),
                currentMcVersion,
                allowIncompatible
            );
        }
        if (this.config.defaultSet().isPresent()) {
            String setKey = this.findSetId(this.config.defaultSet().get());
            if (setKey != null) {
                return ModuleSelectionRules.applySet(this, setKey, currentMcVersion, allowIncompatible);
            }
        }
        return new LinkedHashSet<>();
    }

    /**
     * 按合集 ID（文件名去后缀）或合集展示名查找内部键。
     */
    public @Nullable String findSetId(String identifier) {
        if (this.sets.containsKey(identifier)) {
            return identifier;
        }
        for (Map.Entry<String, McpbSetConfig> entry : this.sets.entrySet()) {
            if (entry.getValue().setName().equals(identifier)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public String moduleRelativePath(String moduleDirName) {
        String base = this.config.normalizedBasePath();
        return base.isEmpty() ? moduleDirName : base + "/" + moduleDirName;
    }
}
