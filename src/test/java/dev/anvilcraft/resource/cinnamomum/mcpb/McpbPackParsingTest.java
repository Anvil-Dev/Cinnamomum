package dev.anvilcraft.resource.cinnamomum.mcpb;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.anvilcraft.resource.cinnamomum.pack.DirectoryMcpbPackSource;
import dev.anvilcraft.resource.cinnamomum.pack.McpbPackSource;
import dev.anvilcraft.resource.cinnamomum.pack.PackSelectionState;
import dev.anvilcraft.resource.cinnamomum.pack.ZipMcpbPackSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpbPackParsingTest {
    private static final String CONFIG_JSON = """
        {
          "pack_name": "Demo Pack",
          "author": "Tester",
          "description": "Demo description",
          "version": "1.2.3",
          "base_path": "./src",
          "sets_path": "./sets",
          "icon": "./icon.png",
          "main_module": "main",
          "type": "resource",
          "default_set": "starter",
          "version_modules": {
            "v_second": { "version": "1.21.11", "strict": false },
            "v_first": { "version": "1.21.1", "strict": true, "target": "add_1" }
          }
        }
        """;

    private static final String ADD_1_JSON = """
        {
          "module_name": "pack.module.add_1",
          "description": "First module",
          "support_version": ">=1.21.1",
          "weight": 1,
          "breaks": ["add_2"]
        }
        """;

    private static final String SET_JSON = """
        {
          "set_name": "Starter Set",
          "description": "Default preset",
          "modules": ["add_1"]
        }
        """;

    @TempDir
    Path tempDir;

    @Test
    void parsesDirectoryPackAndPreservesVersionModuleOrder() throws IOException {
        Path packRoot = this.tempDir.resolve("demo-dir");
        Files.createDirectories(packRoot.resolve("src/main"));
        Files.createDirectories(packRoot.resolve("src/add_1"));
        Files.createDirectories(packRoot.resolve("src/v_first"));
        Files.createDirectories(packRoot.resolve("src/v_second"));
        Files.createDirectories(packRoot.resolve("sets"));

        Files.writeString(packRoot.resolve("config.json"), CONFIG_JSON, StandardCharsets.UTF_8);
        Files.writeString(packRoot.resolve("src/add_1/module.config.json"), ADD_1_JSON, StandardCharsets.UTF_8);
        Files.writeString(packRoot.resolve("sets/starter.set.config.json"), SET_JSON, StandardCharsets.UTF_8);

        McpbPackSource source = DirectoryMcpbPackSource.tryOpen(packRoot);
        assertNotNull(source);
        assertProjectParsed(source.project());
    }

    @Test
    void parsesStandardZipAndSingleTopDirArchiveZip() throws IOException {
        Path directZip = this.tempDir.resolve("direct.zip");
        writeZip(directZip, "");
        McpbPackSource directSource = ZipMcpbPackSource.tryOpen(directZip);
        assertNotNull(directSource);
        assertProjectParsed(directSource.project());

        Path nestedZip = this.tempDir.resolve("github-archive.zip");
        writeZip(nestedZip, "demo-pack-main/");
        McpbPackSource nestedSource = ZipMcpbPackSource.tryOpen(nestedZip);
        assertNotNull(nestedSource);
        assertProjectParsed(nestedSource.project());
    }

    @Test
    void roundTripsPackSelectionStateCodec() {
        PackSelectionState original = new PackSelectionState(
            PackSelectionState.CURRENT_SCHEMA_VERSION,
            Optional.of("starter"),
            List.of("add_1", "add_2")
        );
        JsonElement encoded = PackSelectionState.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        PackSelectionState decoded = PackSelectionState.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(original, decoded);
    }

    private static void writeZip(Path zipPath, String prefix) throws IOException {
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zipPath))) {
            putEntry(out, prefix + "config.json", CONFIG_JSON);
            putEntry(out, prefix + "src/add_1/module.config.json", ADD_1_JSON);
            putEntry(out, prefix + "sets/starter.set.config.json", SET_JSON);
            putEntry(out, prefix + "src/main/assets/demo/test.txt", "main");
        }
    }

    private static void putEntry(ZipOutputStream out, String name, String content) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(content.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    private static void assertProjectParsed(McpbProject project) {
        assertEquals("Demo Pack", project.config().packName());
        assertEquals("src", project.config().normalizedBasePath());
        assertEquals(Optional.of("starter"), project.config().defaultSet());
        assertEquals(Optional.of(McpbPackType.RESOURCE), project.config().type());
        assertEquals(List.of("v_second", "v_first"), project.versionModuleOrder());
        assertEquals(1, project.modules().size());
        assertTrue(project.modules().containsKey("add_1"));
        assertEquals(1, project.sets().size());
        assertTrue(project.sets().containsKey("starter"));
    }
}
