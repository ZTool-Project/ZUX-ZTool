# 新 Hook 前端接入指南

> 本文面向**应用侧 Compose 设置页**的配置接入。后端 Hook 实现请阅读 **[add_new_hook_module.md](./add_new_hook_module.md)**；偏好键集中管理请阅读根目录 **[add_new_preference_key_zh-cn.md](../preference_key/add_new_preference_key_zh-cn.md)**。
>
> 偏好键管理已集中化：所有偏好键必须先在 `PreferenceKeys.kt` 中注册，然后通过 `PreferenceKeys.CONSTANT_NAME.name` 引用；作用域包名统一由 `ScopeKeys` 管理，通过 `ScopeKeys.CONSTANT.packageName` 引用。手写键名/包名字符串不再推荐。

本文说明在 ZUX-ZTool 中为新的 Hook 功能接入前端配置项的推荐做法，重点覆盖 SharedPreferences、开关项和其它自定义控件。

## 基本原则

1. 前端不要直接在 Composable 中读写 SharedPreferences。配置读写应放在 `data/**/**Repository.kt`，页面只消费 `UiState` 并调用 ViewModel 方法。
2. Hook 相关配置统一使用 `ModulePreferencesUtils` 写入 `xposed_module_config`。不要为 Hook 开关新增独立 SharedPreferences 文件，除非确实不是 Hook 配置。
3. 新增配置键必须和 Hook 侧读取的键完全一致，包括大小写。已有键不得重命名。
4. 默认值必须前端和 Hook 侧一致。前端显示默认关闭，Hook 侧却默认开启，会造成未打开页面时行为不一致。
5. 修改功能页 UI 后建议运行 `.\gradlew.bat assembleDebug`。新增文档或完成用户指定任务后，按项目要求提交。

## SharedPrefs 处理

应用侧 Hook 配置使用：

```kotlin
private val prefsUtils = ModulePreferencesUtils(context)
```

`ModulePreferencesUtils` 默认读写模块包 `com.qimian233.ztool` 下的 `xposed_module_config`，并提供以下常用方法：

```kotlin
prefsUtils.loadBooleanSetting(KEY, false)
prefsUtils.saveBooleanSetting(KEY, enabled)

prefsUtils.loadStringSetting(KEY, "")
prefsUtils.saveStringSetting(KEY, value)

prefsUtils.loadIntegerSetting(KEY, defaultValue)
prefsUtils.saveIntegerSetting(KEY, value)

prefsUtils.loadFloatSetting(KEY, defaultValue)
prefsUtils.saveFloatSetting(KEY, value)
```

**键名必须通过 `PreferenceKeys` 常量引用**，不再手写字符串字面量。新键需先在 `PreferenceKeys.kt` 中注册（参见 `add_new_preference_key_zh-cn.md`），然后在 Repository 的 `companion object` 中引用：

```kotlin
class ExampleSettingsRepository(
    context: Context
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): ExampleSettingsUiState {
        return ExampleSettingsUiState(
            newHookEnabled = prefsUtils.loadBooleanSetting(KEY_NEW_HOOK_ENABLED, false),
            customLevel = prefsUtils.loadIntegerSetting(KEY_CUSTOM_LEVEL, DEFAULT_LEVEL)
        )
    }

    fun saveNewHookEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_NEW_HOOK_ENABLED, enabled)
    }

    fun saveCustomLevel(level: Int) {
        prefsUtils.saveIntegerSetting(KEY_CUSTOM_LEVEL, level.coerceIn(LEVEL_MIN, LEVEL_MAX))
    }

    companion object {
        const val LEVEL_MIN = 0
        const val LEVEL_MAX = 10
        private const val DEFAULT_LEVEL = 5

        // 使用 PreferenceKeys 常量，不再手写字符串
        private val KEY_NEW_HOOK_ENABLED = PreferenceKeys.NEW_HOOK_ENABLED.name
        private val KEY_CUSTOM_LEVEL = PreferenceKeys.NEW_HOOK_LEVEL.name
    }
}
```

> **注意：** 因为 `PreferenceKeys.CONSTANT.name` 不是编译期常量，`companion object` 中的声明需从 `const val` 改为 `val`。

Hook 侧（Kotlin）读取时使用同一个常量：

```kotlin
val prefs = remotePreferences
val enabled = prefs.getBoolean(PreferenceKeys.NEW_HOOK_ENABLED.name, PreferenceKeys.NEW_HOOK_ENABLED.default)
val level = prefs.getInt(PreferenceKeys.NEW_HOOK_LEVEL.name, PreferenceKeys.NEW_HOOK_LEVEL.default)
```

## 接入一个开关

一个普通 Hook 开关通常需要改四处：Repository、UiState、ViewModel、页面 section。

### 1. Repository

在对应作用域的 Repository 中增加读取和保存方法。例如安全中心功能放在 `data/safecenter/SafeCenterSettingsRepository.kt`，桌面功能放在 `data/launcher/LauncherSettingsRepository.kt`。

```kotlin
fun loadState(): ExampleSettingsUiState {
    return ExampleSettingsUiState(
        newHookEnabled = prefsUtils.loadBooleanSetting(KEY_NEW_HOOK_ENABLED, false)
    )
}

fun saveNewHookEnabled(enabled: Boolean) {
    prefsUtils.saveBooleanSetting(KEY_NEW_HOOK_ENABLED, enabled)
}
```

### 2. UiState

在对应 ViewModel 文件里的 UiState 增加状态字段：

```kotlin
data class ExampleSettingsUiState(
    val newHookEnabled: Boolean = false
)
```

### 3. ViewModel

ViewModel 负责先更新内存状态，再写入 Repository：

```kotlin
fun setNewHookEnabled(enabled: Boolean) {
    _uiState.value = _uiState.value.copy(newHookEnabled = enabled)
    repository.saveNewHookEnabled(enabled)
}
```

### 4. 页面就近 `ScreenCatalog` 与 Compose 渲染

每个可搜索页面都在自身文件顶部维护一个 `internal object XxxCatalog : ScreenCatalog(...)`（并已在 `SearchIndex.catalogs` 中注册）。新增行只需在页面 `XxxCatalog` 中用 `prefRow(...)`（或无偏好键的操作行用 `row(...)`）**声明一次**，然后在下方直接用 `.switchItem(...)` / `.dropdownItem(...)` / `.sliderItem(...)` / `.entryItem(...)` 渲染——**无需再打开 `SearchIndex.kt` 重复登记标题、摘要与 key**：

```kotlin
// 1. 在目标 Screen 文件的 XxxCatalog 中新增一行：
val NEW_HOOK = prefRow(
    pref = PreferenceKeys.NEW_HOOK_ENABLED,
    titleRes = R.string.new_hook_title,
    summaryRes = R.string.new_hook_summary
)

// 2. 在页面 SettingSection 中直接消费该条目（自动绑定 key = id、title 与 summary）：
ExampleCatalog.NEW_HOOK.switchItem(
    checked = state.newHookEnabled,
    onCheckedChange = onNewHookEnabledChanged
)
```

- `prefRow` 默认将 `id` 设为 `pref.name` 并记录 `prefKey = pref`；子项通过 `parent = NEW_HOOK` 自动关联父开关的 `id` 与 `titleRes`。
- 纯装饰/说明行（不参与搜索）可继续使用 `SettingItem.*(..., key = "deco_xxx")`；运行时动态明细行使用 `dyn_` 前缀，二者在 `SearchIndexAudit` 与 `SearchIndexConsistencyTest` 中豁免。
- 若新增了**全新的页面文件**，在该文件中声明 `internal object NewPageCatalog : ScreenCatalog(...)` 并将其加入 `SearchIndex.catalogs` 列表即可。

页面函数参数把事件传进来：

```kotlin
onNewHookEnabledChanged = viewModel::setNewHookEnabled
```

### 移动 / 重命名既有条目

迁移功能入口到另一个页面时，将对应的 `val XXX = prefRow(...)` 从旧页面的 `ScreenCatalog` 移入新页面的 `ScreenCatalog`，并更新渲染处的 `NewCatalog.XXX` 引用；提交前运行
`.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.SearchIndexConsistencyTest"` 验证。

历史教训：OTA 线刷入口从 OTA 屏迁出后索引未跟随，导致"线刷"搜索命中
错误屏幕且无高亮——这正是该测试要拦截的问题。

## 添加其它自定义控件

项目已有 `SettingItem` 模型，优先使用共享组件，避免在业务页面重复写样式。

### 下拉选项

适合模式选择、策略选择、样式选择。使用 `SettingItem.Dropdown` 或现有 `ZToolPopupMenuSettingRow`。

```kotlin
enum class NewHookMode {
    Default,
    Aggressive,
    Compatibility
}
```

Repository 保存为字符串时，应显式转换，避免未来 enum 重命名破坏兼容：

```kotlin
fun saveMode(mode: NewHookMode) {
    prefsUtils.saveStringSetting(KEY_MODE, mode.name)
}

private fun loadMode(): NewHookMode {
    val raw = prefsUtils.loadStringSetting(KEY_MODE, NewHookMode.Default.name)
    return NewHookMode.entries.firstOrNull { it.name == raw } ?: NewHookMode.Default
}
```

页面：

```kotlin
SettingItem.Dropdown(
    label = stringResource(R.string.new_hook_mode_title),
    value = modeLabel(state.mode),
    options = NewHookMode.entries,
    optionLabel = { modeLabel(it) },
    onOptionSelected = onModeChanged
)
```

如果选项有较长说明，或需要和其它控件组合，可参考 `LauncherSettingsActivity.kt` 中 `ForceStopModeRow` 的写法。

### 滑块

适合有限范围的数值配置，例如行列数、尺寸、阈值。数值必须在 Repository 和 ViewModel 中做边界约束。

```kotlin
SettingItem.Slider(
    title = stringResource(R.string.new_hook_level_title),
    summary = stringResource(R.string.new_hook_level_summary),
    value = state.customLevel.toFloat(),
    valueText = state.customLevel.toString(),
    valueRange = 0f..10f,
    steps = 9,
    onValueChange = { onCustomLevelChanged(it.toInt()) }
)
```

Repository：

```kotlin
fun saveCustomLevel(level: Int) {
    prefsUtils.saveIntegerSetting(KEY_CUSTOM_LEVEL, level.coerceIn(LEVEL_MIN, LEVEL_MAX))
}
```

### 文本输入

适合格式字符串、包名、API 地址、白名单等。使用 `SettingItem.TextInput`，并在保存前做必要的 trim、空值处理或格式校验。

```kotlin
SettingItem.TextInput(
    title = stringResource(R.string.new_hook_pattern_title),
    summary = stringResource(R.string.new_hook_pattern_summary),
    label = stringResource(R.string.new_hook_pattern_label),
    value = state.pattern,
    onValueChange = onPatternChanged,
    singleLine = true
)
```

Repository：

```kotlin
fun savePattern(pattern: String) {
    prefsUtils.saveStringSetting(KEY_PATTERN, pattern.trim())
}
```

### 条件显示的子项

当某个开关关闭时，其附属配置通常不要显示，或设置为 `enabled = false`。项目里常见写法是 `buildList`：

```kotlin
val items = buildList {
    add(
        SettingItem.Switch(
            title = stringResource(R.string.new_hook_title),
            checked = state.newHookEnabled,
            onCheckedChange = onNewHookEnabledChanged
        )
    )

    if (state.newHookEnabled) {
        add(
            SettingItem.Slider(
                title = stringResource(R.string.new_hook_level_title),
                value = state.customLevel.toFloat(),
                onValueChange = { onCustomLevelChanged(it.toInt()) },
                valueRange = 0f..10f,
                steps = 9
            )
        )
    }
}
```

### 完全自定义行

当现有模型无法表达复杂交互时使用 `SettingItem.Custom`。例如应用选择器、复合滑块、带按钮的行。自定义行仍应使用 `MaterialTheme` 和项目共享组件，避免写死颜色和重复卡片。

```kotlin
SettingItem.Custom(
    content = {
        CustomHookConfigRow(
            value = state.value,
            onClick = onOpenPicker
        )
    }
)
```

### SDK 版本可用性

`SettingItem` 的交互行支持三个可选参数：

- `minSdkVersion` / `maxSdkVersion`：`Int?`，与 `Build.VERSION.SDK_INT` 比较的闭区间；`null` 表示不限。调用点使用 `Build.VERSION_CODES.*` 常量（如 `VANILLA_ICE_CREAM` 35、`BAKLAVA` 36、`CINNAMON_BUN` 37），不要写营销版本号。
- `unsupportedHint`：不可用时替换 `summary` 的文案；为空时使用 `common_android_version_unsupported_hint`。

当前 SDK 不在区间内时，`ZToolSettingItem` 会强制 `checked = false`、`enabled = false`，用户点击只保留涟漪。`Switch` / `Checkbox` 行若原本为开，会通过原 setter 写入一次 `false`，避免 Hook 继续生效；`SettingItem.Custom` 没有 `enabled` 语义，不能使用该门控。

```kotlin
SettingItem.Switch(
    title = stringResource(R.string.example_title),
    checked = state.example,
    onCheckedChange = onExampleChanged,
    maxSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM,
    unsupportedHint = stringResource(R.string.example_unsupported_hint),
    key = "example_key"
)
```

## 字符串和文案

新增 UI 文案应写入 `app/src/main/res/values` 中的字符串资源文件，考虑 i18n，不要只写一个 strings.xml，页面中使用 `stringResource(R.string.xxx)`。不要在 Composable 中硬编码中文或英文文本，除非是调试临时内容。

推荐命名：

```xml
<string name="new_hook_title">新 Hook 功能</string>
<string name="new_hook_summary">说明该功能影响的系统行为和生效条件。</string>
```

文案应写清楚：

1. 功能影响哪个应用或系统区域。
2. 是否需要重启目标应用、SystemUI 或系统。
3. 是否依赖 Root、LSPosed 作用域或特定 ZUI/ZUX 版本。

## 重启和生效提示

大多数 Hook 配置不会立即影响已加载的目标进程。已有页面通常提供右下角刷新按钮，并通过 Repository 执行 `am force-stop`、`pkill` 或系统重启。

如果新 Hook 属于已有作用域页面，优先复用该页面已有的重启按钮和确认弹窗。不要为每个开关都弹 Toast 或立即重启目标应用，也**不要在 ViewModel 的 setter 中手动调用 `markDirty(...)`**——`ModulePreferencesSyncEngine` 在本地偏好提交生效后会自动根据 `PreferenceScopeRegistry` 更新全局 `DirtyScopeStore`，`ScopeUtils.restartScope()` 重启成功后会自动清除对应非 `Reboot` 作用域的脏标记。

若页面需要接入多作用域（或可能触发整机重启的 `SYSTEM_SERVER`）重启选择弹窗，按统一模式接入：

1. **Repository**：提供 `restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult = ScopeUtils.restartSelectedScopes(scopes, shellExecutor)`（若包含 `SYSTEM_SERVER`，补充 `restartSystem() = ScopeUtils.rebootSystem(shellExecutor)`）。
2. **UiState & ViewModel**：在 UiState 中持有 `val restartState: ScopeRestartUiState = ScopeRestartUiState()`；ViewModel 委托给 `ScopeRestartUiState` 的 `openScopeDialog(availableScopes)`、`dismissScopeDialog()`、`toggleScope(scope)`、`beginAppRestart()` / `finishAppRestart()`、`openSystemDialog()` / `dismissSystemDialog()`。
3. **Route / Screen**：在 Route 中定义一份 `val restartScopes = remember { listOf(...) }`，同时传给 `onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) }` 和 `ZToolRestartScopeDialogs(scopes = restartScopes, state = uiState.restartState, ...)`。`ZToolRestartScopeDialogs` 会自动订阅 `DirtyScopeStore.dirtyScopes` 并高亮「已修改」作用域。
4. **非 SharedPreferences 副作用写盘**：若功能通过写文件（如视频/头图）、刷入 Magisk 模块或写系统 XML 生效而不经过 `ModulePreferencesUtils`，请在对应的 Repository **确认写盘成功后**调用 `DirtyScopeStore.markDirty(...)`。

## 新页面还是加入已有页面

优先把新 Hook 加到对应作用域的现有详情页：

| Hook 作用域                                 | 推荐页面/Repository                                                        |
|------------------------------------------|------------------------------------------------------------------------|
| `com.android.systemui`                   | `SystemUiSettingsRoute`、状态栏、控制中心或锁屏子页面                                 |
| `com.zui.launcher`                       | `LauncherSettingsRoute` / `LauncherSettingsRepository`                 |
| `com.lenovo.safecenter` 或 DocumentsUI 相关 | `SafeCenterSettingsRoute` / `SafeCenterSettingsRepository`             |
| `com.android.settings`                   | `SettingsDetailRoute` / `SettingsDetailRepository`                     |
| `android` 系统框架                           | `FrameworkSettingsRoute` / `FrameworkSettingsRepository`               |
| 安装器                                      | `PackageInstallerSettingsRoute` / `PackageInstallerSettingsRepository` |
| 游戏助手                                     | `GameToolSettingsRoute` / `GameToolSettingsRepository`                 |
| OTA                                      | `OtaSettingsRoute` / `OtaSettingsRepository`                           |

只有当新 Hook 有独立的复杂流程、多个子页面或已有页面无法合理承载时，再考虑新增 Route/Activity。保留 Manifest 中已有 Activity 的启动契约，不要随意改包名或类名。

新增独立页面时，还需在 `FeatureCatalog` 中登记对应的 Features 卡片，见 [注册功能卡片](#注册功能卡片)。

## 注册功能卡片

Features 网格上的每一张卡片都由 `FeatureCatalog`（`app/src/main/java/com/qimian233/ztool/data/features/FeatureCatalog.kt`）统一声明：图标来源、作用域来源、可用性都在这里。`FeaturesRoute` 只负责渲染、过滤与交互，不声明卡片；`ScopeUtils.getScopes()` 直接委托给 catalog。**不要在 `FeaturesRoute` 中新增卡片，也不要在 `ScopeUtils` 中新增作用域分支。**

### 1. 添加 `FeatureDestination` 与路由

在 `data/features/FeatureDestination.kt` 中增加枚举项及其 `route`，然后在 `ZToolNavHost` 中用 `routeWithTarget(...)` 注册 composable，并把该 route 补进 `navigationRouteIndex`。已有 route 字符串是导航契约，不要修改。

### 2. 在 `FeatureCatalog.cards` 中登记卡片

`FeatureCatalog.cards` 的列表顺序就是 Features 网格的显示顺序。两种常见形态：

- **应用卡片**：使用私有辅助函数 `appCard(...)`。`primary` 同时决定 `FeatureIconSource.Package` 和 `FeatureAvailability.RequiresInstalled`，卡片需要的全部作用域写进 `scopes`。
- **跨应用卡片**：显式构造 `FeatureCard`。图标用 `FeatureIconSource.LocalGlyph(R.drawable.ic_feature_xxx)`，可用性用 `FeatureAvailability.AlwaysAvailable`，作用域二选一：
  - `FeatureScopeSource.Fixed(...)`：固定作用域并集，仍参与“是否在作用域内”的门控，并可发起作用域请求；
  - `FeatureScopeSource.UserManaged`：用户在 LSPosed 中自行勾选作用域，不做门控，也不弹作用域请求对话框。

| 场景                     | `icon`                                                    | `availability`                          | `scope`                                          |
|------------------------|-----------------------------------------------------------|-----------------------------------------|--------------------------------------------------|
| 应用卡片（`appCard`）        | `Package(primary.packageName)`                            | `RequiresInstalled(primary.packageName)` | `Fixed(scopes)`                                  |
| 跨应用 · 固定并集            | `LocalGlyph(R.drawable.ic_feature_xxx)`                   | `AlwaysAvailable`                       | `Fixed(listOf(...))`，可门控、可请求                    |
| 跨应用 · 用户自选             | `LocalGlyph(R.drawable.ic_feature_xxx)`                   | `AlwaysAvailable`                       | `UserManaged`，无门控、无请求弹窗                         |
| 系统框架 / 无普通应用图标         | `Package("android")`（仅取图标），或 `LocalGlyph(...)` | `AlwaysAvailable`                       | `Fixed(listOf(SYSTEM_SERVER))`                   |

系统框架形态可直接参考现有 `Framework` 卡片：`Package("android")`（仅取图标）+ `Fixed(listOf(ScopeKeys.SYSTEM_SERVER, ScopeKeys.SYSTEM_UI))` + `AlwaysAvailable`。

```kotlin
appCard(
    destination = FeatureDestination.ExampleApp,
    nameRes = R.string.example_app_name,
    descriptionRes = R.string.example_app_description,
    primary = ScopeKeys.EXAMPLE,
    scopes = listOf(ScopeKeys.EXAMPLE, ScopeKeys.EXAMPLE_PLUGIN)
)

FeatureCard(
    destination = FeatureDestination.ExampleHub,
    nameRes = R.string.example_hub_app_name,
    descriptionRes = R.string.example_hub_app_description,
    icon = FeatureIconSource.LocalGlyph(R.drawable.ic_feature_example_hub),
    scope = FeatureScopeSource.Fixed(listOf(ScopeKeys.SETTINGS, ScopeKeys.SYSTEM_UI)),
    availability = FeatureAvailability.AlwaysAvailable
)
```

### 3. 图标

- 新的跨应用图标放在 `res/drawable/`，48dp 单色 vector，填充/描边颜色写死（例如 `#FF000000`），不要使用 `?attr/...`。
- `CardIcon` 会把 `LocalGlyph` 渲染在 `primaryContainer` 圆角块中，并用 `onPrimaryContainer` 染色，所以图标本身只需提供一个可着色的图形。
- 应用图标继续走 `FeatureIconLoader`（`data/features/FeatureIconLoader.kt`）的旧路径：卡片只声明 `FeatureIconSource.Package`，加载由屏幕级缓存负责。不要为某张卡片单独写图标加载代码。

### 4. `SearchIndex`（功能卡片自动投影，页面行注册 `ScreenCatalog`）

`FeatureCatalog.cards` 会通过 `FeatureCard.toSearchEntry()` **自动投影**进 `SearchIndex.all`，无需手工为卡片编写 `feature_card_*` 搜索条目。只需为新页面在页面文件内声明 `internal object ExampleHubCatalog : ScreenCatalog(...)` 并将其加入 `SearchIndex.catalogs` 列表即可。

### 5. 字符串

优先复用已有的 `*_app_name` / `*_app_description`。任何新的用户可见文案都要同时写入 `res/values/strings.xml` 和 `res/values-en-rUS/strings.xml`。

### 6. 作用域注册

卡片的 `Fixed` 作用域若引入新的目标包，先按 [作用域管理](#作用域管理) 注册：在 `ScopeKeys.kt` 中登记（含 `HowToRestart` 与显示名 `@StringRes labelRes`）、在 `PreferenceKeys.kt` 中用对应作用域 `KeyGroup` 登记偏好键、在 Hook 中引用 `ScopeKeys`，并加入构建期 `scope.list`。

### 7. 重启不属于卡片模型

重启方式仍然来自各 `Scope` 注册的 `Scope.howToRestart`，各偏好键修改后的脏作用域标记来自 `PreferenceScopeRegistry` 与 `DirtyScopeStore`。`FeatureCatalog` 只负责「进入卡片所需的必选 LSPosed 作用域门禁」，不要给 `FeatureCard` 增加重启字段，也不要为了个别子功能把非核心必选作用域强行塞进 `FeatureCatalog`。

### 8. 验证

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.FeatureCatalogTest" --tests "com.qimian233.ztool.SearchIndexConsistencyTest" --tests "com.qimian233.ztool.data.keys.PreferenceScopeRegistryTest"
```

`FeatureCatalogTest` 校验每个 `FeatureDestination` 恰好对应一张卡片、所有 `Package` 图标的包名非空、`RequiresInstalled` 卡片的图标包与可用性包一致，以及 `UserManaged` 卡片不暴露作用域；`PreferenceScopeRegistryTest` 校验 `PreferenceKeys` 100% 自注册覆盖、Hook 双向作用域一致以及 `ScopeKeys` 标签完整；`SearchIndexConsistencyTest` 校验所有 `FeatureDestination` 自动投影、所有 `ScreenCatalog` 已注册且所有条目均在页面渲染。

## 作用域管理

Hook 的作用域包名**统一由 `ScopeKeys` 管理**（`app/src/main/java/com/qimian233/ztool/data/keys/ScopeKeys.kt`），不要在代码中手写包名字符串。

- `PreferenceScopeRegistry`（`data/keys/PreferenceScopeRegistry.kt`）负责「每个偏好键变更后应标脏并提示重启哪些作用域」（纯函数、零 I/O），驱动全局 `DirtyScopeStore`。
- `FeatureCatalog`（`data/features/FeatureCatalog.kt`）声明每个功能卡片的元数据（名称、描述、图标、作用域来源、可用性），其 `scopes()` 仅决定「进入卡片前要求用户在 LSPosed 勾选的核心必选作用域」；`ScopeUtils.getScopes()` 直接委托给它。
- 每个 `Scope` 同时注册了 `HowToRestart`（`AmStop` / `KillAll` / `Reboot`），`ScopeUtils.restartScope()` 据此选择重启命令并在重启成功后自动清除 `DirtyScopeStore` 中的非 `Reboot` 脏标记。
- 后端 Hook 的 `getTargetPackages()` 必须返回 `ScopeKeys.CONSTANT.packageName` 引用（详见 `add_new_hook_module.md`）。

新增 Hook 目标包时按以下顺序处理：

1. 在 `ScopeKeys.kt` 中注册新包名（含推荐重启方式 `HowToRestart` 与中英文名称资源 `labelRes`，`RestartScopeDialog` 直接读取 `scope.labelRes`）。
2. 后端 Hook 中引用 `ScopeKeys.CONSTANT`，并在 `PreferenceKeys.kt` 中用对应作用域 `KeyGroup` 登记偏好键（若该包属于页面核心必选作用域，同步加入 `FeatureCatalog.kt`）。
3. 在构建期资源 `scope.list` 中添加该包名（LSPosed 注入声明）。

> 迁移既有 Hook 的作用域时（例如将某 Hook 从输入法迁移至 `SYSTEM_SERVER`），只需更新 Hook 类的 `getTargetPackages()` / `HookManager.kt` 注册位置、`PreferenceScopeRegistry.kt` 中对应键的 `ScopeRule`，以及相关页面 `Route` 的 `restartScopes` / `FeatureCatalog.kt`，无需翻找 ViewModel 中的各处 setter。

> `module.prop` 等构建期资源文件必须保持硬编码，不引用 `ScopeKeys`。`scope.list` 是构建期声明，与 `ScopeKeys` 相互独立，两个都要维护；用户还需在 LSPosed Manager 中勾选作用域。

## 常见错误

1. 在 Composable 中直接写 `context.getSharedPreferences(...)`：应移动到 Repository。
2. 前端使用 `apply()`，Hook 侧马上读取导致时序不稳定：`ModulePreferencesUtils` 现有保存方法使用 `commit()`，新增保存逻辑应保持一致。
3. 配置键大小写不一致：例如 `CustomGridSize` 和 `custom_grid_size` 是两个不同键。
4. 把 Hook 配置写进主题或应用 UI 偏好：Hook 配置必须使用 `ModulePreferencesUtils`。
5. 只更新 UiState 不保存 Repository，退出页面后丢失配置。
6. 只保存 Repository 不更新 UiState，开关 UI 不跟手。
7. 在页面中直接执行 Root/Shell：应由 Repository 封装，ViewModel 调用。

## 最小接入清单

> 本清单针对页面内的开关/条目；新增 Features 卡片请按 [注册功能卡片](#注册功能卡片) 处理。

新增一个 Hook 前端配置时，按以下顺序处理：

1. 确定配置键、类型、默认值，并和 Hook 侧保持一致。
2. 在 `PreferenceKeys.kt` 中通过对应作用域 `KeyGroup` 一行自注册新偏好键（自动加入类型列表并绑定 `ScopeRule`），并在 Repository（`prefsUtils.load/save(PreferenceKeys.CONSTANT)`）和 Hook 中引用。
3. 在对应 Repository 中加入 `loadState()` 字段读取和保存方法（ViewModel 中不要手写 `markDirty`，仅非 SharedPreferences 写盘操作在 Repository 写盘成功后调用 `DirtyScopeStore.markDirty(...)`）。
4. 在对应 `UiState` 增加字段，并在 ViewModel 中增加 `setXxx(...)` 方法。
5. 在设置页文件顶部的 `XxxCatalog` 中增加 `prefRow(PreferenceKeys.CONSTANT, ...)`，并在下方 `SettingSection` 中用 `XxxCatalog.ROW.switchItem(...)`（或 `dropdownItem` / `sliderItem` / `textInputItem` / `customItem`）渲染。
6. 如果新 Hook 的目标包尚未注册：在 `ScopeKeys.kt` 中注册该包（含 `HowToRestart` 与 `labelRes`），在 Hook 中引用 `ScopeKeys`，并加入构建期 `scope.list`。
7. 在中英文 `strings.xml` 增加标题和说明。
8. 若页面未接入多作用域重启弹窗或新增了受影响作用域，按「重启和生效提示」同步维护 Route 中的 `restartScopes` 与 `ZToolRestartScopeDialogs`。
9. 若本次同时新增/修改了 `HookManager` 中的 Hook 模块，将其 `moduleKey` 登记到 `data/health/HookHealthEvaluator.kt`（普通布尔开关加入 `STANDARD_BOOL_FEATURES`，联动/复合开关新增 `HookFeatureBinding`，无前端开关则加入 `IGNORED_NON_UI_MODULE_KEYS`）。
10. 运行 `.\gradlew.bat assembleDebug` 与 `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.data.keys.PreferenceScopeRegistryTest" --tests "com.qimian233.ztool.SearchIndexConsistencyTest" --tests "com.qimian233.ztool.data.health.HookHealthEvaluatorTest"` 验证。
