package dev.anvilcraft.resource.cinnamomum.pack;

import dev.anvilcraft.resource.cinnamomum.Cinnamomum;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbModuleConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbProject;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbSetConfig;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 基于本地目录的 mcpb 包源。
 */
public final class DirectoryMcpbPackSource implements McpbPackSource {
    private final Path rootDir;
    private final McpbProject project;

    private DirectoryMcpbPackSource(Path rootDir, McpbProject project) {
        this.rootDir = rootDir;
        this.project = project;
    }

    public static @Nullable DirectoryMcpbPackSource tryOpen(Path rootDir) {
        Path configFile = rootDir.resolve("config.json");
        if (!Files.isRegularFile(configFile)) {
            return null;
        }
        McpbConfig config;
        try (InputStream stream = Files.newInputStream(configFile)) {
            config = McpbPackSource.decodeConfig(stream, rootDir.toString());
        } catch (IOException e) {
            Cinnamomum.LOGGER.warn("Failed to read config.json from {}", rootDir, e);
            return null;
        }
        if (config == null) {
            return null;
        }

        Map<String, McpbModuleConfig> modules = loadModules(rootDir, config);
        Map<String, McpbSetConfig> sets = loadSets(rootDir, config);
        McpbProject project = new McpbProject(config, modules, sets, McpbPackSource.versionModuleKeys(config));
        return new DirectoryMcpbPackSource(rootDir, project);
    }

    private static Map<String, McpbModuleConfig> loadModules(Path rootDir, McpbConfig config) {
        Map<String, McpbModuleConfig> modules = new LinkedHashMap<>();
        String basePath = config.normalizedBasePath();
        Path baseDir = basePath.isEmpty() ? rootDir : rootDir.resolve(basePath);
        if (!Files.isDirectory(baseDir)) {
            return modules;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(baseDir)) {
            for (Path child : stream) {
                if (!Files.isDirectory(child)) {
                    continue;
                }
                String dirName = child.getFileName().toString();
                if (dirName.equals(config.mainModule()) || config.versionModules().containsKey(dirName)) {
                    continue;
                }
                Path moduleConfigPath = child.resolve("module.config.json");
                if (!Files.isRegularFile(moduleConfigPath)) {
                    continue;
                }
                try (InputStream input = Files.newInputStream(moduleConfigPath)) {
                    McpbModuleConfig moduleConfig = McpbPackSource.decodeModule(input, moduleConfigPath.toString());
                    if (moduleConfig != null) {
                        modules.put(dirName, moduleConfig);
                    }
                } catch (IOException e) {
                    Cinnamomum.LOGGER.warn("Failed to read {}", moduleConfigPath, e);
                }
            }
        } catch (IOException e) {
            Cinnamomum.LOGGER.warn("Failed to list mcpb modules in {}", baseDir, e);
        }
        return modules;
    }

    private static Map<String, McpbSetConfig> loadSets(Path rootDir, McpbConfig config) {
        Map<String, McpbSetConfig> sets = new LinkedHashMap<>();
        Optional<String> setsPathOpt = config.normalizedSetsPath();
        if (setsPathOpt.isEmpty()) {
            return sets;
        }
        Path setsDir = rootDir.resolve(setsPathOpt.get());
        if (!Files.isDirectory(setsDir)) {
            return sets;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(setsDir)) {
            for (Path child : stream) {
                if (!Files.isRegularFile(child)) {
                    continue;
                }
                String fileName = child.getFileName().toString();
                if (!fileName.endsWith(".json")) {
                    continue;
                }
                try (InputStream input = Files.newInputStream(child)) {
                    McpbSetConfig setConfig = McpbPackSource.decodeSet(input, child.toString());
                    if (setConfig != null) {
                        sets.put(McpbPackSource.extractSetId(fileName), setConfig);
                    }
                } catch (IOException e) {
                    Cinnamomum.LOGGER.warn("Failed to read {}", child, e);
                }
            }
        } catch (IOException e) {
            Cinnamomum.LOGGER.warn("Failed to list mcpb sets in {}", setsDir, e);
        }
        return sets;
    }

    @Override
    public McpbProject project() {
        return this.project;
    }

    @Override
    public LayerSession openSession(PackLocationInfo location) {
        return relativeSubPath -> {
            Path subPath = relativeSubPath.isEmpty() ? this.rootDir : this.rootDir.resolve(relativeSubPath);
            return new PathPackResources(location, subPath);
        };
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootFile(String relativePath) {
        String normalized = McpbConfig.normalizeRelativePath(relativePath);
        if (normalized.isEmpty()) {
            return null;
        }
        Path target = this.rootDir.resolve(normalized).normalize();
        if (!target.startsWith(this.rootDir.normalize()) || !Files.isRegularFile(target)) {
            return null;
        }
        return IoSupplier.create(target);
    }
}
