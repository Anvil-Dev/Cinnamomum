package dev.anvilcraft.resource.cinnamomum.mcpb;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 计算运行时 {@link net.minecraft.server.packs.CompositePackResources} 所需的有序子包路径列表。
 *
 * <p>输出顺序从低优先级到高优先级：主模块、主模块的版本补丁（由远及近）、
 * 按权重升序排列的已选可选模块及其各自的版本补丁（由远及近）。
 */
public final class LayerResolver {
    private LayerResolver() {
    }

    public static List<String> resolveLayerPaths(
        McpbProject project,
        Set<String> selectedModules,
        String currentMcVersion,
        McVersionCatalog catalog
    ) {
        McpbConfig config = project.config();
        String mainModule = config.mainModule();
        boolean reverse = config.versionReverse();

        List<String> sortedSelected = selectedModules.stream()
            .filter(project.modules()::containsKey)
            .sorted(Comparator
                .comparingInt((String id) -> project.modules().get(id).weight())
                .thenComparing(String::compareTo))
            .toList();

        Set<String> activeTargets = Set.copyOf(sortedSelected);
        Map<String, List<VersionEntry>> versionModulesByTarget = new HashMap<>();

        List<String> orderKeys = project.versionModuleOrder().isEmpty()
            ? List.copyOf(config.versionModules().keySet())
            : project.versionModuleOrder();

        for (int i = 0; i < orderKeys.size(); i++) {
            String key = orderKeys.get(i);
            McpbVersionModule vm = config.versionModules().get(key);
            if (vm == null) {
                continue;
            }
            String target = vm.target().filter(t -> !t.isEmpty()).orElse(mainModule);
            if (!target.equals(mainModule) && !activeTargets.contains(target)) {
                continue;
            }
            int cmp = catalog.compareMc(currentMcVersion, vm.version(), reverse);
            if (cmp < 0) {
                continue;
            }
            if (vm.strict() && cmp != 0) {
                continue;
            }
            versionModulesByTarget
                .computeIfAbsent(target, ignored -> new ArrayList<>())
                .add(new VersionEntry(key, vm.version(), i));
        }

        Comparator<VersionEntry> versionComparator = (a, b) -> {
            int cmp = catalog.compareMc(a.version(), b.version(), reverse);
            if (cmp != 0) {
                return cmp;
            }
            return Integer.compare(a.order(), b.order());
        };
        for (List<VersionEntry> entries : versionModulesByTarget.values()) {
            entries.sort(versionComparator);
        }

        List<String> layers = new ArrayList<>();
        layers.add(project.moduleRelativePath(mainModule));
        appendVersionLayers(layers, project, versionModulesByTarget.get(mainModule));

        for (String moduleId : sortedSelected) {
            layers.add(project.moduleRelativePath(moduleId));
            appendVersionLayers(layers, project, versionModulesByTarget.get(moduleId));
        }

        return List.copyOf(layers);
    }

    private static void appendVersionLayers(
        List<String> layers,
        McpbProject project,
        @Nullable List<VersionEntry> entries
    ) {
        if (entries == null) {
            return;
        }
        for (VersionEntry entry : entries) {
            layers.add(project.moduleRelativePath(entry.moduleDirName()));
        }
    }

    private record VersionEntry(String moduleDirName, String version, int order) {
    }
}
