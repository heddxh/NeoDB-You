# NeoDB You - Agent Instructions

[NeoDB](https://neodb.net/) 的原生 Android 客户端，管理书籍、电影、游戏等文化产品的收藏和评价。

技术栈：Kotlin 2.4 / Jetpack Compose + Material 3 Expressive / Navigation 3 / Hilt / Ktorfit + Ktor /
Coil 3 / Coroutines & Flow / DataStore。单模块项目（只有 `:app`，无根 `build.gradle.kts`），依赖统一在
`gradle/libs.versions.toml`，需要 JDK 21。

## 构建与验证

构建、SDK 管理、设备交互、Compose 预览和 Android 文档查询，加载官方
skill：`.agents/skills/android-cli/SKILL.md`。这里只补充项目特有事项。

简单更改或 UI 迭代不需要全量打包；需要验证时按以下**最快闭环**选择命令（本地已有依赖缓存时一律加
`--offline`，避免沙盒断网重试和 AboutLibraries 远端请求耗时；在新建 Git worktree 中若缺少
`local.properties`，先用 `android info sdk` 获取路径并写入 `sdk.dir=<path>`）：

| 改动类型 | 首选验证方式 |
| :--- | :--- |
| `strings.xml` / XML 资源 | `./gradlew :app:processDebugResources --offline` |
| Kotlin / Hilt (KSP) / Ktorfit / Schema | `./gradlew :app:compileDebugKotlin --offline` |
| Compose 组件与页面布局 | `compose-preview` sidecar（优先查组件树 JSON，按需看 PNG） |
| 导航、转场或系统级交互 | `android run` 部署 + `android layout` 检查 UI 树 |

- 设备验证前在本机 runner 运行 `adb devices -l`。有可用真机就必须用真机，除非用户明确指定模拟器；
- 在 Orb 中默认不执行设备验证，如果明确要求，仅当本地runner存在时尝试。
- Debug applicationId 后缀为 `.debug`，可与正式版共存；Release 无 `keystore.properties` 时产出
  未签名 APK。
- 项目**没有任何测试**（无 `src/test`、`src/androidTest`），不要找测试命令。
- Ktlint **未接入 Gradle**：格式规则全在 `.editorconfig`（含 compose-rules 配置），`./gradlew lint`
  不检查格式。

## orb 环境

- 初始化保存在 Amp 项目 `yuzu/NeoDB-You` 的 Pre-setup Script，不另设 `.agents/setup`。
- 查看云端初始化脚本：`amp projects get yuzu/NeoDB-You --json | jq -r '.preSetupScript'`。
- 本机保留现有 `local.properties` 和签名配置；截图、预览和报告放在 `.amp/in/artifacts/`。

## 必须遵守的约定

- 格式以 `.editorconfig` 为准，另遵守 [compose-rules](https://mrmans0n.github.io/compose-rules/)
  。无通配符导入，行宽 100，缩进 4 空格。
- **不要修复纯格式类的 lint/IDE 诊断**（换行位置、链式调用格式等）：按上述风格正常书写即可，
  剩下的格式问题由我自己处理，不要为此做专门修复编辑。
- ViewModel 状态用 `MutableStateFlow`（不用 `MutableState`），并使用 Kotlin explicit backing fields：
  `val uiState: StateFlow<T>` 声明 + `field = MutableStateFlow(...)`。
- 导航：路由定义在 `util/AppNavigator.kt`（`sealed interface AppDestination`），跳转用
  `LocalNavigator.current goto <destination>`。
- `EntryType`、`ShelfType` 枚举值用小写命名（如 `book`），因为直接拼进 API 路径。
- 数据流向：`data/schema/`（`@Serializable` API 响应）→ Repository（返回 `Flow`，用 `.log()` 扩展记日志）→
  `ui/model/`（UI 层模型）。
- Compose 页面与预览：页面外层保留 `hiltViewModel()`，主体 UI 抽为无状态 `XxxContent(uiState, ...)`；
  编写 `@Preview` 时统一用 `PreviewContainer` 包裹（内置主题、`LocalNavigator` 与 Coil 离线占位图）。

## i18n

- 所有用户可见字符串放入 `res/values/strings.xml`；**添加或修改字符串后，完成时告诉我**。
- 英语（默认）和简体中文可自行添加；其他语言由社区维护，**不要提供翻译**。

## 依赖

- 添加新依赖前**必须征得我的同意**，使用 Version Catalog 格式写入 `libs.versions.toml`。

## Git

- `main` 保持稳定可发布；non-trivial 更改（多文件、新功能、重构）先从 `main` 创建分支：`feature/xxx`、
  `fix/xxx`、`refactor/xxx`、`chore/xxx`。
- Conventional Commits，原子提交：重构与功能分开，schema 更改单独提交，UI 与业务逻辑分开；strings.xml
  可随相关代码一起提交。
- 完成后等待我确认，再合并到 `main`。

## 其他

- OAuth 回调通过 deep link `day.vitayuzu.neodb://auth` 进入 `OauthActivity`（scheme 来自 manifest
  placeholder，等于 applicationId）。
- 发布前需手动递增 `app/build.gradle.kts` 中的 `versionCode`。
