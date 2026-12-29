<div align="center">

<img src="docs/icon.png" width="256" height="256" alt="桂皮图标">

# 桂皮（Cinnamomum）

**基于 mcpb 子包覆盖的 Minecraft 游戏内模块化资源包与数据包配置器。**

[English](README.md) | 简体中文

</div>

Cinnamomum 会自动识别符合 `mcpb` 规范的目录或 ZIP 压缩包，解析模块依赖、冲突与版本范围约束，通过 `CompositePackResources` 动态组装覆盖层，并在资源包与数据包选择界面提供游戏内模块配置菜单。

## 功能特性

- 同时支持目录形式与 ZIP 压缩包形式的 `mcpb` 资源包与数据包。
- 通过 `CompositePackResources` 按主模块、版本模块与可选模块权重（`weight`）动态解析并叠加覆盖层。
- 支持 `support_version` Minecraft 版本范围校验、`bindings` 依赖模块、`breaks` 双向互斥冲突以及级联取消勾选。
- 支持预设合集（`*.set.config.json`）、搜索筛选、一键重置，并在仅调整模块选项后退出界面时自动重载资源。
- 在资源包与数据包选择列表中为可配置包直接注入模块配置按钮。

## mcpb 配置结构

- 根目录 `config.json`：定义 `pack_name`、`author`、`description`、`version`、`base_path`，以及可选的 `sets_path`、`icon`、`license`、`main_module`、`type`、`suggested_version`、`version_reverse`、有序 `version_modules`、`default_set` 与 `default_modules`。
- 模块目录 `module.config.json`：定义 `module_name`、`description`、`support_version`、`weight`、`breaks` 与 `bindings`。
- 合集文件 `*.set.config.json`：定义 `set_name`、`description` 与 `modules`。

## 客户端配置

客户端配置通过 AnvilLib Config 管理（`cinnamomum`，`ModConfig.Type.CLIENT`）：

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `allowIncompatibleModules` | `false` | 开启后允许选择 `support_version` 与当前 Minecraft 版本不匹配的模块。 |
| `showModuleWeights` | `true` | 在模块配置界面中显示每个可选模块的权重徽章。 |
| `autoReloadOnApply` | `true` | 仅调整已启用资源包的子模块选项后，退出资源包界面时自动触发资源重载。 |

## 环境信息

- Minecraft：`26.1.2`
- NeoForge：`26.1.2.114`
- Java：`25`
- AnvilLib：`2.0.1+snapshot.786`
- Mod ID：`cinnamomum`

## 开发指南

```bash
# 编译、测试并构建
./gradlew build

# 启动客户端
./gradlew runClient

# 启动服务端
./gradlew runServer
```

## 许可证

本项目采用 MIT 许可证发布，详情见 [LICENSE](./LICENSE)。
