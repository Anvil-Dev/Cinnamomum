package dev.anvilcraft.resource.cinnamomum.pack;

import com.mojang.serialization.Codec;
import dev.anvilcraft.lib.v2.codec.CodecUtil;

import java.util.List;
import java.util.Optional;

/**
 * 单个 mcpb 包的用户模块选择持久化数据结构。
 */
public record PackSelectionState(
    int schemaVersion,
    Optional<String> activeSet,
    List<String> selectedModules
) {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    public static final Codec<PackSelectionState> CODEC = CodecUtil.create(
        Codec.INT.optionalFieldOf("schema_version", CURRENT_SCHEMA_VERSION).forGetter(PackSelectionState::schemaVersion),
        Codec.STRING.optionalFieldOf("active_set").forGetter(PackSelectionState::activeSet),
        Codec.STRING.listOf().optionalFieldOf("selected_modules", List.of()).forGetter(PackSelectionState::selectedModules),
        PackSelectionState::new
    );
}
