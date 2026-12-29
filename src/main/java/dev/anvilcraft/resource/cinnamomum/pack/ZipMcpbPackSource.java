package dev.anvilcraft.resource.cinnamomum.pack;

import dev.anvilcraft.resource.cinnamomum.Cinnamomum;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbModuleConfig;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbProject;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbSetConfig;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 基于 ZIP 归档的 mcpb 包源。
 *
 * <p>支持根目录直接包含 {@code config.json} 的标准压缩包，以及 GitHub 下载的单层顶目录归档包。
 */
public final class ZipMcpbPackSource implements McpbPackSource {
    private final Path zipPath;
    private final String rootPrefix;
    private final McpbProject project;

    private ZipMcpbPackSource(Path zipPath, String rootPrefix, McpbProject project) {
        this.zipPath = zipPath;
        this.rootPrefix = rootPrefix;
        this.project = project;
    }

    public static @Nullable ZipMcpbPackSource tryOpen(Path zipPath) {
        try (ZipFile zipFile = new ZipFile(zipPath.toFile())) {
            String rootPrefix = detectRootPrefix(zipFile);
            if (rootPrefix == null) {
                return null;
            }
            ZipEntry configEntry = zipFile.getEntry(rootPrefix + "config.json");
            if (configEntry == null || configEntry.isDirectory()) {
                return null;
            }
            McpbConfig config;
            try (InputStream input = zipFile.getInputStream(configEntry)) {
                config = McpbPackSource.decodeConfig(input, zipPath.toString());
            }
            if (config == null) {
                return null;
            }
            Map<String, McpbModuleConfig> modules = loadModules(zipFile, rootPrefix, config, zipPath);
            Map<String, McpbSetConfig> sets = loadSets(zipFile, rootPrefix, config, zipPath);
            McpbProject project = new McpbProject(config, modules, sets, McpbPackSource.versionModuleKeys(config));
            return new ZipMcpbPackSource(zipPath, rootPrefix, project);
        } catch (IOException e) {
            Cinnamomum.LOGGER.warn("Failed to inspect zip archive {}", zipPath, e);
            return null;
        }
    }

    private static @Nullable String detectRootPrefix(ZipFile zipFile) {
        ZipEntry direct = zipFile.getEntry("config.json");
        if (direct != null && !direct.isDirectory()) {
            return "";
        }
        Set<String> topDirs = new HashSet<>();
        Enumeration<? extends ZipEntry> entries = zipFile.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            if (name.isEmpty()) {
                continue;
            }
            int slash = name.indexOf('/');
            if (slash < 0) {
                return null;
            }
            topDirs.add(name.substring(0, slash + 1));
            if (topDirs.size() > 1) {
                return null;
            }
        }
        if (topDirs.size() != 1) {
            return null;
        }
        String candidatePrefix = topDirs.iterator().next();
        ZipEntry nested = zipFile.getEntry(candidatePrefix + "config.json");
        return nested != null && !nested.isDirectory() ? candidatePrefix : null;
    }

    private static Map<String, McpbModuleConfig> loadModules(
        ZipFile zipFile,
        String rootPrefix,
        McpbConfig config,
        Path zipPath
    ) {
        Map<String, McpbModuleConfig> modules = new LinkedHashMap<>();
        String basePath = config.normalizedBasePath();
        String basePrefix = rootPrefix + (basePath.isEmpty() ? "" : basePath + "/");
        Enumeration<? extends ZipEntry> entries = zipFile.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) {
                continue;
            }
            String name = entry.getName();
            if (!name.startsWith(basePrefix)) {
                continue;
            }
            String relative = name.substring(basePrefix.length());
            int slash = relative.indexOf('/');
            if (slash <= 0) {
                continue;
            }
            String dirName = relative.substring(0, slash);
            String remainder = relative.substring(slash + 1);
            if (!remainder.equals("module.config.json")) {
                continue;
            }
            if (dirName.equals(config.mainModule()) || config.versionModules().containsKey(dirName)) {
                continue;
            }
            try (InputStream input = zipFile.getInputStream(entry)) {
                McpbModuleConfig moduleConfig = McpbPackSource.decodeModule(input, zipPath + "!" + name);
                if (moduleConfig != null) {
                    modules.put(dirName, moduleConfig);
                }
            } catch (IOException e) {
                Cinnamomum.LOGGER.warn("Failed to read {} inside {}", name, zipPath, e);
            }
        }
        return modules;
    }

    private static Map<String, McpbSetConfig> loadSets(
        ZipFile zipFile,
        String rootPrefix,
        McpbConfig config,
        Path zipPath
    ) {
        Map<String, McpbSetConfig> sets = new LinkedHashMap<>();
        Optional<String> setsPathOpt = config.normalizedSetsPath();
        if (setsPathOpt.isEmpty()) {
            return sets;
        }
        String setsPrefix = rootPrefix + setsPathOpt.get() + "/";
        Enumeration<? extends ZipEntry> entries = zipFile.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) {
                continue;
            }
            String name = entry.getName();
            if (!name.startsWith(setsPrefix)) {
                continue;
            }
            String fileName = name.substring(setsPrefix.length());
            if (fileName.contains("/") || !fileName.endsWith(".json")) {
                continue;
            }
            try (InputStream input = zipFile.getInputStream(entry)) {
                McpbSetConfig setConfig = McpbPackSource.decodeSet(input, zipPath + "!" + name);
                if (setConfig != null) {
                    sets.put(McpbPackSource.extractSetId(fileName), setConfig);
                }
            } catch (IOException e) {
                Cinnamomum.LOGGER.warn("Failed to read {} inside {}", name, zipPath, e);
            }
        }
        return sets;
    }

    @Override
    public McpbProject project() {
        return this.project;
    }

    @Override
    public LayerSession openSession(PackLocationInfo location) {
        // 每次 openFull 创建独立的 SharedZipFileAccess 供本次全部子层共享，
        // 避免重载关闭旧 CompositePackResources 时影响新资源句柄。
        FilePackResources.SharedZipFileAccess sharedAccess = new FilePackResources.SharedZipFileAccess(this.zipPath.toFile());
        return relativeSubPath -> {
            String normalized = McpbConfig.normalizeRelativePath(relativeSubPath);
            String fullPrefix;
            if (this.rootPrefix.isEmpty()) {
                fullPrefix = normalized;
            } else {
                String trimmedRoot = this.rootPrefix.endsWith("/")
                    ? this.rootPrefix.substring(0, this.rootPrefix.length() - 1)
                    : this.rootPrefix;
                fullPrefix = normalized.isEmpty() ? trimmedRoot : trimmedRoot + "/" + normalized;
            }
            return new FilePackResources(location, sharedAccess, fullPrefix);
        };
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootFile(String relativePath) {
        String normalized = McpbConfig.normalizeRelativePath(relativePath);
        if (normalized.isEmpty()) {
            return null;
        }
        String entryName = this.rootPrefix + normalized;
        return () -> {
            try (ZipFile zipFile = new ZipFile(this.zipPath.toFile())) {
                ZipEntry entry = zipFile.getEntry(entryName);
                if (entry == null || entry.isDirectory()) {
                    throw new IOException("Missing entry " + entryName + " in " + this.zipPath);
                }
                try (InputStream input = zipFile.getInputStream(entry)) {
                    return new ByteArrayInputStream(input.readAllBytes());
                }
            }
        };
    }

    public boolean hasRootFile(String relativePath) {
        String normalized = McpbConfig.normalizeRelativePath(relativePath);
        if (normalized.isEmpty()) {
            return false;
        }
        try (ZipFile zipFile = new ZipFile(this.zipPath.toFile())) {
            ZipEntry entry = zipFile.getEntry(this.rootPrefix + normalized);
            return entry != null && !entry.isDirectory();
        } catch (IOException ignored) {
            return false;
        }
    }
}
