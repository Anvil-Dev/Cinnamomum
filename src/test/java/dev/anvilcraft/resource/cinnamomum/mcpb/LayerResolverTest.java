package dev.anvilcraft.resource.cinnamomum.mcpb;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LayerResolverTest {
    @Test
    void ordersMainVersionAndWeightedModulesFromLowestToHighestPriority() {
        McVersionCatalog catalog = new McVersionCatalog(List.of("26.2", "26.1.2", "1.21.11", "1.21.1", "1.20.4"));

        Map<String, McpbVersionModule> versionModules = new LinkedHashMap<>();
        versionModules.put("v_main_recent", new McpbVersionModule("1.21.11", false, Optional.empty()));
        versionModules.put("v_main_old_b", new McpbVersionModule("1.21.1", false, Optional.of("main")));
        versionModules.put("v_main_old_a", new McpbVersionModule("1.21.1", false, Optional.of("main")));
        versionModules.put("v_main_strict_miss", new McpbVersionModule("1.21.1", true, Optional.empty()));
        versionModules.put("v_main_future", new McpbVersionModule("26.2", false, Optional.empty()));
        versionModules.put("v_add_b", new McpbVersionModule("1.21.1", false, Optional.of("add_b")));
        versionModules.put("v_add_unused", new McpbVersionModule("1.21.1", false, Optional.of("add_c")));

        McpbConfig config = new McpbConfig(
            "demo",
            "tester",
            "",
            "1.0.0",
            "./src",
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            "main",
            Optional.empty(),
            Optional.empty(),
            false,
            versionModules,
            Optional.empty(),
            List.of()
        );

        Map<String, McpbModuleConfig> modules = Map.of(
            "add_b", new McpbModuleConfig("B", "", "*", 5, List.of(), List.of()),
            "add_a", new McpbModuleConfig("A", "", "*", 1, List.of(), List.of()),
            "add_c", new McpbModuleConfig("C", "", "*", 2, List.of(), List.of()),
            "add_a2", new McpbModuleConfig("A2", "", "*", 1, List.of(), List.of())
        );

        McpbProject project = new McpbProject(
            config,
            modules,
            Map.of(),
            List.copyOf(versionModules.keySet())
        );

        List<String> resolved = LayerResolver.resolveLayerPaths(
            project,
            Set.of("add_b", "add_a2", "add_a"),
            "26.1.2",
            catalog
        );

        assertEquals(
            List.of(
                "src/main",
                "src/v_main_old_b",
                "src/v_main_old_a",
                "src/v_main_recent",
                "src/add_a",
                "src/add_a2",
                "src/add_b",
                "src/v_add_b"
            ),
            resolved
        );
    }

    @Test
    void respectsVersionReverseFlag() {
        McVersionCatalog catalog = new McVersionCatalog(List.of("26.1.2", "1.21.11", "1.21.1"));

        Map<String, McpbVersionModule> versionModules = new LinkedHashMap<>();
        versionModules.put("v_old", new McpbVersionModule("1.21.1", false, Optional.empty()));
        versionModules.put("v_mid", new McpbVersionModule("1.21.11", false, Optional.empty()));
        versionModules.put("v_new", new McpbVersionModule("26.1.2", false, Optional.empty()));

        McpbConfig config = new McpbConfig(
            "demo",
            "",
            "",
            "1.0.0",
            "src",
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            "main",
            Optional.empty(),
            Optional.empty(),
            true,
            versionModules,
            Optional.empty(),
            List.of()
        );
        McpbProject project = new McpbProject(config, Map.of(), Map.of(), List.copyOf(versionModules.keySet()));

        List<String> resolved = LayerResolver.resolveLayerPaths(project, Set.of(), "1.21.11", catalog);
        assertEquals(List.of("src/main", "src/v_new", "src/v_mid"), resolved);
    }
}
