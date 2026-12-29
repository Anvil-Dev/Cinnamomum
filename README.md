<div align="center">

<img src="docs/icon.png" width="256" height="256" alt="Cinnamomum icon">

# Cinnamomum

**An in-game modular resource and data pack configurator powered by mcpb sub-pack overlays.**

English | [简体中文](README.zh_CN.md)

</div>

Cinnamomum discovers directory and ZIP packs structured as `mcpb` projects, evaluates module dependencies and version constraints, dynamically composes active overlays via `CompositePackResources`, and provides an in-game configuration screen directly inside the resource pack and data pack selection lists.

## Features

- Supports both directory-based and ZIP-packaged `mcpb` resource packs and data packs.
- Resolves overlay layers dynamically through `CompositePackResources` using main module, version modules, and selected optional modules ordered by `weight`.
- Enforces `support_version` Minecraft version range matching, `bindings` required dependencies, bidirectional `breaks` conflicts, and cascade deselection.
- Supports preset module sets (`*.set.config.json`), search filtering, reset, and automatic resource reload when closing the pack screen.
- Adds a configuration button entry directly onto configurable packs in the resource pack and data pack selection UI.

## mcpb Pack Structure

- Root `config.json`: Defines `pack_name`, `author`, `description`, `version`, `base_path`, optional `sets_path`, `icon`, `license`, `main_module`, `type`, `suggested_version`, `version_reverse`, ordered `version_modules`, `default_set`, and `default_modules`.
- Module `module.config.json`: Defines `module_name`, `description`, `support_version`, `weight`, `breaks`, and `bindings`.
- Preset `*.set.config.json`: Defines `set_name`, `description`, and `modules`.

## Client Configuration

Client configuration is managed via AnvilLib Config (`cinnamomum`, `ModConfig.Type.CLIENT`):

| Option | Default | Description |
| --- | --- | --- |
| `allowIncompatibleModules` | `false` | Allow selecting modules whose `support_version` does not match the current Minecraft version. |
| `showModuleWeights` | `true` | Show module weight badges in the pack configuration screen. |
| `autoReloadOnApply` | `true` | Automatically reload resource packs when closing the pack screen after editing module selections. |

## Environment

- Minecraft: `26.1.2`
- NeoForge: `26.1.2.114`
- Java: `25`
- AnvilLib: `2.0.1+snapshot.786`
- Mod ID: `cinnamomum`

## Development

```bash
# Compile, test, and build
./gradlew build

# Run client
./gradlew runClient

# Run dedicated server
./gradlew runServer
```

## License

This project is licensed under the MIT License. See [LICENSE](./LICENSE) for details.
