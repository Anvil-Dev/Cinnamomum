package dev.anvilcraft.resource.cinnamomum.pack;

import com.google.common.hash.Hashing;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.anvilcraft.resource.cinnamomum.Cinnamomum;
import dev.anvilcraft.resource.cinnamomum.mcpb.McpbProject;
import dev.anvilcraft.resource.cinnamomum.mcpb.ModuleSelectionRules;
import net.minecraft.server.packs.PackType;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 读写每个 mcpb 包的模块选择配置。
 *
 * <p>资源包配置保存在 {@code config/cinnamomum/resourcepacks/}；
 * 数据包配置保存在对应世界的 {@code datapacks/.cinnamomum/} 目录，随存档复制自动迁移。
 */
public final class PackSelectionStorage {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Pattern UNSAFE_CHARS = Pattern.compile("[^a-zA-Z0-9._-]");

    private PackSelectionStorage() {
    }

    public static Path resolveConfigPath(PackType packType, Path packFolder, String packFileName) {
        String sanitized = sanitizeFileName(packFileName);
        if (packType == PackType.CLIENT_RESOURCES) {
            return FMLPaths.CONFIGDIR.get()
                .resolve(Cinnamomum.MOD_ID)
                .resolve("resourcepacks")
                .resolve(sanitized + ".json");
        }
        return packFolder.resolve(".cinnamomum").resolve(sanitized + ".json");
    }

    public static Set<String> loadSelectedModules(
        McpbResourcesSupplier supplier,
        String currentMcVersion,
        boolean allowIncompatible
    ) {
        McpbProject project = supplier.project();
        Path configPath = resolveConfigPath(supplier.packType(), supplier.packFolder(), supplier.packFileName());
        if (!Files.isRegularFile(configPath)) {
            return project.resolveDefaultModules(currentMcVersion, allowIncompatible);
        }
        try {
            String content = Files.readString(configPath, StandardCharsets.UTF_8);
            JsonElement json = JsonParser.parseString(content);
            DataResult<PackSelectionState> decoded = PackSelectionState.CODEC.parse(JsonOps.INSTANCE, json);
            if (decoded.isError()) {
                String message = decoded.error().map(DataResult.Error::message).orElse("unknown error");
                Cinnamomum.LOGGER.warn("Invalid selection config at {}: {}", configPath, message);
                return project.resolveDefaultModules(currentMcVersion, allowIncompatible);
            }
            PackSelectionState state = decoded.getOrThrow();
            return ModuleSelectionRules.sanitizeSelection(
                project,
                state.selectedModules(),
                currentMcVersion,
                allowIncompatible
            );
        } catch (Exception e) {
            Cinnamomum.LOGGER.warn("Failed to load selection config from {}", configPath, e);
            return project.resolveDefaultModules(currentMcVersion, allowIncompatible);
        }
    }

    public static void saveSelectedModules(
        McpbResourcesSupplier supplier,
        Optional<String> activeSet,
        Set<String> selectedModules
    ) {
        Path configPath = resolveConfigPath(supplier.packType(), supplier.packFolder(), supplier.packFileName());
        List<String> ordered = new ArrayList<>(new LinkedHashSet<>(selectedModules));
        PackSelectionState state = new PackSelectionState(
            PackSelectionState.CURRENT_SCHEMA_VERSION,
            activeSet.filter(s -> !s.isEmpty()),
            ordered
        );
        DataResult<JsonElement> encoded = PackSelectionState.CODEC.encodeStart(JsonOps.INSTANCE, state);
        if (encoded.isError()) {
            String message = encoded.error().map(DataResult.Error::message).orElse("unknown error");
            Cinnamomum.LOGGER.error("Failed to encode selection config for {}: {}", configPath, message);
            return;
        }
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(encoded.getOrThrow()) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            Cinnamomum.LOGGER.error("Failed to write selection config to {}", configPath, e);
        }
    }

    public static String sanitizeFileName(String rawName) {
        String safe = UNSAFE_CHARS.matcher(rawName).replaceAll("_");
        if (safe.length() > 64) {
            safe = safe.substring(0, 64);
        }
        String hash = Hashing.sha256().hashString(rawName, StandardCharsets.UTF_8).toString().substring(0, 8);
        return safe + "-" + hash;
    }
}
