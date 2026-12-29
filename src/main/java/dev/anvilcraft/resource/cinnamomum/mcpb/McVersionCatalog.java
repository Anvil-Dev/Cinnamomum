package dev.anvilcraft.resource.cinnamomum.mcpb;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.anvilcraft.resource.cinnamomum.Cinnamomum;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 内嵌 Minecraft 版本序列表，用于实现与 mcpb {@code compareMC} 一致的新旧顺序判定。
 */
public final class McVersionCatalog {
    private static final String RESOURCE_PATH = "/assets/cinnamomum/minecraft_versions.json";
    private static volatile McVersionCatalog defaultInstance;

    private final Map<String, Integer> versionIndices;

    public McVersionCatalog(List<String> versionsNewestFirst) {
        Map<String, Integer> map = new HashMap<>(versionsNewestFirst.size());
        for (int i = 0; i < versionsNewestFirst.size(); i++) {
            map.putIfAbsent(versionsNewestFirst.get(i), i);
        }
        this.versionIndices = Map.copyOf(map);
    }

    public static McVersionCatalog getDefault() {
        McVersionCatalog instance = defaultInstance;
        if (instance != null) {
            return instance;
        }
        synchronized (McVersionCatalog.class) {
            if (defaultInstance == null) {
                defaultInstance = loadFromClasspath();
            }
            return defaultInstance;
        }
    }

    private static McVersionCatalog loadFromClasspath() {
        try (InputStream stream = McVersionCatalog.class.getResourceAsStream(RESOURCE_PATH)) {
            if (stream == null) {
                Cinnamomum.LOGGER.warn("Missing bundled version catalog at {}", RESOURCE_PATH);
                return new McVersionCatalog(List.of());
            }
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            if (!parsed.isJsonArray()) {
                Cinnamomum.LOGGER.warn("Bundled version catalog at {} is not a JSON array", RESOURCE_PATH);
                return new McVersionCatalog(List.of());
            }
            JsonArray array = parsed.getAsJsonArray();
            List<String> versions = array.asList().stream()
                .filter(JsonElement::isJsonPrimitive)
                .map(JsonElement::getAsString)
                .toList();
            return new McVersionCatalog(versions);
        } catch (Exception e) {
            Cinnamomum.LOGGER.warn("Failed to read bundled version catalog from {}", RESOURCE_PATH, e);
            return new McVersionCatalog(List.of());
        }
    }

    /**
     * 按版本新旧比较 {@code v1} 与 {@code v2}。
     * {@code v1} 更新于 {@code v2} 时返回正数，{@code reverse} 为 {@code true} 时反转结果。
     */
    public int compareMc(String v1, String v2, boolean reverse) {
        if (v1.equals(v2)) {
            return 0;
        }
        Integer idx1 = this.versionIndices.get(v1);
        Integer idx2 = this.versionIndices.get(v2);
        int result;
        if (idx1 != null && idx2 != null) {
            result = Integer.compare(idx2, idx1);
        } else {
            result = VersionRange.compareVersions(v1, v2);
        }
        return reverse ? -result : result;
    }

    public boolean contains(String version) {
        return this.versionIndices.containsKey(version);
    }
}
