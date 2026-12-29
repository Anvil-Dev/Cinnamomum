package dev.anvilcraft.resource.cinnamomum.mcpb;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleSelectionRulesTest {
    private static McpbProject sampleProject() {
        McpbConfig config = new McpbConfig(
            "demo",
            "tester",
            "desc",
            "1.0.0",
            "./src",
            Optional.of("./sets"),
            Optional.empty(),
            Optional.empty(),
            "main",
            Optional.of(McpbPackType.RESOURCE),
            Optional.empty(),
            false,
            Map.of(),
            Optional.of("preset_a"),
            List.of()
        );
        Map<String, McpbModuleConfig> modules = new LinkedHashMap<>();
        modules.put("base_lib", new McpbModuleConfig("Base", "", "*", 0, List.of(), List.of()));
        modules.put("mid_addon", new McpbModuleConfig("Mid", "", "*", 1, List.of(), List.of("base_lib")));
        modules.put("top_addon", new McpbModuleConfig("Top", "", "*", 2, List.of(), List.of("mid_addon")));
        modules.put("conflict_x", new McpbModuleConfig("Conflict X", "", "*", 3, List.of("base_lib"), List.of()));
        modules.put("cycle_a", new McpbModuleConfig("Cycle A", "", "*", 4, List.of(), List.of("cycle_b")));
        modules.put("cycle_b", new McpbModuleConfig("Cycle B", "", "*", 5, List.of(), List.of("cycle_a")));
        modules.put("old_only", new McpbModuleConfig("Old Only", "", "<=1.20.4", 6, List.of(), List.of()));

        Map<String, McpbSetConfig> sets = Map.of(
            "preset_a", new McpbSetConfig("Preset A", "", List.of("mid_addon", "old_only"))
        );
        return new McpbProject(config, modules, sets, List.of());
    }

    @Test
    void selectsTransitiveBindingsAndCascadesDeselect() {
        McpbProject project = sampleProject();
        Set<String> selected = ModuleSelectionRules.selectModule(project, Set.of(), "top_addon", "26.1.2", false);
        assertEquals(Set.of("top_addon", "mid_addon", "base_lib"), selected);

        Set<String> afterDeselectBase = ModuleSelectionRules.deselectModule(project, selected, "base_lib");
        assertTrue(afterDeselectBase.isEmpty());

        Set<String> afterDeselectMid = ModuleSelectionRules.deselectModule(project, selected, "mid_addon");
        assertEquals(Set.of("base_lib"), afterDeselectMid);
    }

    @Test
    void detectsBidirectionalAndTransitiveConflicts() {
        McpbProject project = sampleProject();
        Set<String> withConflict = Set.of("conflict_x");

        ModuleSelectionRules.SelectionBlock blockDirect = ModuleSelectionRules.checkCanSelect(
            project, withConflict, "base_lib", "26.1.2", false
        );
        assertTrue(blockDirect.isBlocked());
        assertEquals(List.of("conflict_x"), blockDirect.conflicts());

        ModuleSelectionRules.SelectionBlock blockTransitive = ModuleSelectionRules.checkCanSelect(
            project, withConflict, "top_addon", "26.1.2", false
        );
        assertTrue(blockTransitive.isBlocked());
        assertEquals(List.of("conflict_x"), blockTransitive.conflicts());
    }

    @Test
    void handlesCyclicBindingsWithoutInfiniteLoop() {
        McpbProject project = sampleProject();
        Set<String> selected = ModuleSelectionRules.selectModule(project, Set.of(), "cycle_a", "26.1.2", false);
        assertEquals(Set.of("cycle_a", "cycle_b"), selected);

        Set<String> afterDeselect = ModuleSelectionRules.deselectModule(project, selected, "cycle_b");
        assertTrue(afterDeselect.isEmpty());
    }

    @Test
    void filtersIncompatibleModulesInSetsAndDefaults() {
        McpbProject project = sampleProject();
        Set<String> defaults = project.resolveDefaultModules("26.1.2", false);
        assertEquals(Set.of("mid_addon", "base_lib"), defaults);
        assertFalse(defaults.contains("old_only"));

        Set<String> defaultsAllowed = project.resolveDefaultModules("26.1.2", true);
        assertEquals(Set.of("mid_addon", "base_lib", "old_only"), defaultsAllowed);
    }
}
