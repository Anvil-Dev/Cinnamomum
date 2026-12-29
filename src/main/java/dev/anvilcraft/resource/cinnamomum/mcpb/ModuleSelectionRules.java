package dev.anvilcraft.resource.cinnamomum.mcpb;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * mcpb 模块勾选规则引擎：处理版本兼容、双向冲突、传递绑定以及级联取消。
 */
public final class ModuleSelectionRules {
    private ModuleSelectionRules() {
    }

    public static boolean isVersionCompatible(McpbModuleConfig module, String currentMcVersion) {
        return VersionRange.parse(module.supportVersion()).contains(currentMcVersion);
    }

    /**
     * 收集 {@code moduleId} 自身及全部传递 {@code bindings}（含环检测）。
     */
    public static Set<String> collectSelfAndTransitiveBindings(McpbProject project, String moduleId) {
        Set<String> visited = new LinkedHashSet<>();
        Deque<String> stack = new ArrayDeque<>();
        stack.push(moduleId);
        while (!stack.isEmpty()) {
            String current = stack.pop();
            if (!visited.add(current)) {
                continue;
            }
            McpbModuleConfig config = project.modules().get(current);
            if (config == null) {
                continue;
            }
            List<String> bindings = config.bindings();
            for (int i = bindings.size() - 1; i >= 0; i--) {
                String binding = bindings.get(i);
                if (!binding.isEmpty() && !visited.contains(binding)) {
                    stack.push(binding);
                }
            }
        }
        return visited;
    }

    /**
     * 检查在当前已选集合基础上勾选 {@code candidateId} 是否受阻，返回结构化的阻断原因。
     */
    public static SelectionBlock checkCanSelect(
        McpbProject project,
        Set<String> currentSelected,
        String candidateId,
        String currentMcVersion,
        boolean allowIncompatible
    ) {
        if (!project.modules().containsKey(candidateId)) {
            return new SelectionBlock(List.of(), List.of(candidateId), List.of());
        }
        Set<String> requiredModules = collectSelfAndTransitiveBindings(project, candidateId);
        Set<String> conflicts = new LinkedHashSet<>();
        Set<String> missing = new LinkedHashSet<>();
        Set<String> incompatible = new LinkedHashSet<>();

        for (String requiredId : requiredModules) {
            McpbModuleConfig requiredConfig = project.modules().get(requiredId);
            if (requiredConfig == null) {
                missing.add(requiredId);
                continue;
            }
            if (!allowIncompatible && !isVersionCompatible(requiredConfig, currentMcVersion)) {
                incompatible.add(requiredId);
            }
            for (String selectedId : currentSelected) {
                if (selectedId.equals(requiredId)) {
                    continue;
                }
                if (areMutuallyBreaking(project, requiredId, selectedId)) {
                    conflicts.add(selectedId);
                }
            }
            for (String otherRequiredId : requiredModules) {
                if (otherRequiredId.equals(requiredId)) {
                    continue;
                }
                if (areMutuallyBreaking(project, requiredId, otherRequiredId)) {
                    conflicts.add(otherRequiredId);
                }
            }
        }
        return new SelectionBlock(List.copyOf(conflicts), List.copyOf(missing), List.copyOf(incompatible));
    }

    /**
     * 判定两个模块之间是否存在正向或反向 {@code breaks} 冲突。
     */
    public static boolean areMutuallyBreaking(McpbProject project, String idA, String idB) {
        McpbModuleConfig configA = project.modules().get(idA);
        if (configA != null && configA.breaks().contains(idB)) {
            return true;
        }
        McpbModuleConfig configB = project.modules().get(idB);
        return configB != null && configB.breaks().contains(idA);
    }

    /**
     * 勾选目标模块并自动加入其所有传递绑定；若存在冲突、缺失或不兼容则返回原集合副本。
     */
    public static Set<String> selectModule(
        McpbProject project,
        Set<String> currentSelected,
        String moduleId,
        String currentMcVersion,
        boolean allowIncompatible
    ) {
        Set<String> next = new LinkedHashSet<>(currentSelected);
        if (currentSelected.contains(moduleId)) {
            return next;
        }
        SelectionBlock block = checkCanSelect(project, currentSelected, moduleId, currentMcVersion, allowIncompatible);
        if (block.isBlocked()) {
            return next;
        }
        next.addAll(collectSelfAndTransitiveBindings(project, moduleId));
        return next;
    }

    /**
     * 取消勾选目标模块，并自动级联取消所有直接或间接 {@code bindings} 依赖它的已选模块。
     */
    public static Set<String> deselectModule(
        McpbProject project,
        Set<String> currentSelected,
        String moduleId
    ) {
        Set<String> remaining = new LinkedHashSet<>(currentSelected);
        if (!remaining.remove(moduleId)) {
            return remaining;
        }
        Set<String> removed = new LinkedHashSet<>();
        removed.add(moduleId);

        boolean changed = true;
        while (changed) {
            changed = false;
            List<String> toRemove = new ArrayList<>();
            for (String selectedId : remaining) {
                McpbModuleConfig config = project.modules().get(selectedId);
                if (config == null) {
                    continue;
                }
                for (String binding : config.bindings()) {
                    if (removed.contains(binding)) {
                        toRemove.add(selectedId);
                        break;
                    }
                }
            }
            for (String id : toRemove) {
                if (remaining.remove(id)) {
                    removed.add(id);
                    changed = true;
                }
            }
        }
        return remaining;
    }

    /**
     * 应用指定预设合集，按序加入合集模块及其传递绑定，自动跳过无效或冲突项。
     */
    public static Set<String> applySet(
        McpbProject project,
        String setId,
        String currentMcVersion,
        boolean allowIncompatible
    ) {
        McpbSetConfig setConfig = project.sets().get(setId);
        if (setConfig == null) {
            return new LinkedHashSet<>();
        }
        return sanitizeSelection(project, setConfig.modules(), currentMcVersion, allowIncompatible);
    }

    /**
     * 清洗持久化或外部提供的模块列表：剔除缺失、不兼容与冲突模块，并补齐传递绑定。
     */
    public static Set<String> sanitizeSelection(
        McpbProject project,
        Collection<String> savedModules,
        String currentMcVersion,
        boolean allowIncompatible
    ) {
        Set<String> result = new LinkedHashSet<>();
        for (String moduleId : savedModules) {
            if (result.contains(moduleId)) {
                continue;
            }
            SelectionBlock block = checkCanSelect(project, result, moduleId, currentMcVersion, allowIncompatible);
            if (!block.isBlocked()) {
                result.addAll(collectSelfAndTransitiveBindings(project, moduleId));
            }
        }
        return result;
    }

    /**
     * 计算当前仍直接或间接依赖 {@code targetId} 的已选模块列表（用于 UI 提示级联取消影响）。
     */
    public static List<String> findSelectedDependents(
        McpbProject project,
        Set<String> currentSelected,
        String targetId
    ) {
        List<String> dependents = new ArrayList<>();
        for (String selectedId : currentSelected) {
            if (selectedId.equals(targetId)) {
                continue;
            }
            Set<String> closure = collectSelfAndTransitiveBindings(project, selectedId);
            if (closure.contains(targetId)) {
                dependents.add(selectedId);
            }
        }
        return List.copyOf(dependents);
    }

    public record SelectionBlock(
        List<String> conflicts,
        List<String> missingBindings,
        List<String> incompatibleModules
    ) {
        public boolean isBlocked() {
            return !this.conflicts.isEmpty()
                || !this.missingBindings.isEmpty()
                || !this.incompatibleModules.isEmpty();
        }
    }

    /**
     * 判断当前选择是否与某个预设合集在展开绑定后完全一致。
     */
    public static String detectActiveSet(
        McpbProject project,
        Set<String> currentSelected,
        String currentMcVersion,
        boolean allowIncompatible
    ) {
        for (Map.Entry<String, McpbSetConfig> entry : project.sets().entrySet()) {
            Set<String> setModules = sanitizeSelection(
                project,
                entry.getValue().modules(),
                currentMcVersion,
                allowIncompatible
            );
            if (setModules.equals(currentSelected)) {
                return entry.getKey();
            }
        }
        return "";
    }
}
