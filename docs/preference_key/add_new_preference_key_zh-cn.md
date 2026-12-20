# 偏好键管理系统

本文档说明 ZUX-ZTool 当前的偏好键（Preference Key）集中管理架构，以及如何在不同场景下添加新的偏好键。

## 架构概览

所有 Hook 和应用设置共用同一个 SharedPreferences 文件 `xposed_module_config`。偏好键的**名称**、**数据类型**、**默认值**现在统一在单一可信源中定义：

```text
app/src/main/java/com/qimian233/ztool/data/keys/PreferenceKeyTypes.kt       ← 共享类型化键原语与自注册基类 PreferenceKeyRegistry
app/src/main/java/com/qimian233/ztool/data/keys/PreferenceKeys.kt           ← xposed_module_config 所有键及其重启 ScopeRule 的单一可信源
app/src/main/java/com/qimian233/ztool/data/keys/ThemePreferenceKeys.kt      ← ztool_ui_theme_preferences 本地主题键的权威定义
app/src/main/java/com/qimian233/ztool/data/keys/PreferenceScopeRegistry.kt  ← 读取键上 ScopeRule 的纯函数门面
app/src/main/java/com/qimian233/ztool/utils/ModulePreferencesUtils.kt       ← 应用侧读写工具（支持直接传类型化键 load/save）
app/src/main/java/com/qimian233/ztool/utils/DirtyScopeStore.kt              ← 全局脏作用域状态存储
```

### 数据类

`PreferenceKeyTypes.kt` 中定义了 `PreferenceKey<T>` 及其五种类型化键：

| 类型      | Kotlin 类                   | 示例                                                 |
|---------|----------------------------|----------------------------------------------------|
| Boolean | `BoolKey(name, default)`   | `BoolKey("disable_force_stop", false)`             |
| Int     | `IntKey(name, default)`    | `IntKey("CustomLauncherRow", 4)`                   |
| Long    | `LongKey(name, default)`   | `LongKey("manual_seed_color", 0xFF1D5FA8L)`        |
| Float   | `FloatKey(name, default)`  | `FloatKey("Custom_StatusBarClockTextSize", 16.0f)` |
| String  | `StringKey(name, default)` | `StringKey("ForceStopWhiteList", "")`              |

应用 UI 主题设置存放在独立的本地文件 `ztool_ui_theme_preferences`（不同步到 LSPosed `RemotePreferences`，不参与作用域标脏），其键定义在独立的 `ThemePreferenceKeys.kt` 中，由 `ThemePreferencesRepository` 与 `PreferenceEditorRepository` 共同消费。

每个键同时作为 `PreferenceKeys` object 的 `val` 常量暴露，在 Kotlin 中通过 `PreferenceKeys.CONSTANT_NAME.name` 访问。

### 自动类型推断

`ModulePreferencesUtils.writeConfigToSharedPrefs()` 在备份/恢复时，会遍历 `PreferenceKeys` 中的列表（`booleanKeys`、`intKeys`、`floatKeys`）来推断每个键的正确数据类型。**只要在 `PreferenceKeys.kt` 的对应列表中注册了新键，备份/恢复就能自动正确处理，无需额外代码。**

---

## 添加新偏好键的流程

### 步骤 1：在 `PreferenceKeys.kt` 中用对应作用域 `KeyGroup` 一行自注册

`PreferenceKeys` 继承自 `PreferenceKeyRegistry`，通过文件顶部的 `KeyGroup`（如 `systemUi`、`launcher`、`systemServer`、`userManaged`、`appLocal` 等）**一行同时完成常量声明、默认值绑定、分类型列表收集与重启 `ScopeRule` 登记**——无需再手工维护底部分类型列表，也无需再单独编辑 `PreferenceScopeRegistry.kt`：

```kotlin
// Boolean 键（Hook 主开关 / 子功能开关）
val NEW_FEATURE_ENABLED = systemUi.bool("new_feature_enabled", false)

// Int / Float / String 键
val NEW_FEATURE_LEVEL = systemUi.int("new_feature_level", 5)
val NEW_FEATURE_SCALE = systemUi.float("new_feature_scale", 1.0f)
val NEW_FEATURE_PATTERN = systemUi.string("new_feature_pattern", "")
```

| `KeyGroup` / `ScopeRule` 类型 | 适用场景 | 示例 |
|---|---|---|
| 单作用域 `fixedScope(ScopeKeys.X)`（如 `systemUi`、`launcher`） | 固定影响单个作用域（最常见） | `systemUi.bool("...", false)` |
| 多作用域 `fixedScope(A, B)`（如 `launcherAndSystemUi`） | 固定影响多个作用域 | `launcherAndSystemUi.bool("...", false)` |
| `scopeGroup(ScopeRule.BySdk(...))` | 仅随 Android SDK 版本变化 | `workModePortrait.bool("...", false)` |
| `scopeGroup(ScopeRule.Conditional(...))` | 随内存前后快照 `PreferenceChange` 动态变化（严禁 I/O） | `shadeWallpaperZoom.bool("...", false)` |
| `userManaged`（`ScopeRule.UserManaged`） | 用户在 LSPosed 中自选作用域的跨应用 Hook | `userManaged.bool("zui_dialog_skin", false)` |
| `appLocal`（`ScopeRule.None`） | 应用自身设置或内部状态标记，无需重启作用域 | `appLocal.bool("auto_check_update", true)` |

修改后请运行契约单测确认 100% 自注册覆盖、Hook 双向作用域一致及 `ScopeKeys` 标签完整：

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.data.keys.PreferenceScopeRegistryTest"
```

---

### 步骤 2：在 Repository 中使用

优先使用 `ModulePreferencesUtils` 的类型化 `load(key)` / `save(key, value)` 重载，自动复用 `PreferenceKeys` 中登记的键名与默认值，避免在 `companion object` 中重复声明 `KEY_*` 和默认字面量：

```kotlin
import com.qimian233.ztool.data.keys.PreferenceKeys

class ExampleSettingsRepository(context: Context) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): ExampleSettingsUiState = ExampleSettingsUiState(
        newHookEnabled = prefsUtils.load(PreferenceKeys.NEW_FEATURE_ENABLED),
        customLevel = prefsUtils.load(PreferenceKeys.NEW_FEATURE_LEVEL)
    )

    fun saveNewHookEnabled(enabled: Boolean) {
        prefsUtils.save(PreferenceKeys.NEW_FEATURE_ENABLED, enabled)
    }

    fun saveCustomLevel(level: Int) {
        prefsUtils.save(PreferenceKeys.NEW_FEATURE_LEVEL, level.coerceIn(LEVEL_MIN, LEVEL_MAX))
    }

    companion object {
        const val LEVEL_MIN = 0
        const val LEVEL_MAX = 10
    }
}
```

---

### 步骤 3：在 Kotlin Hook 中使用

新 Hook 可直接将主开关 `BoolKey` 与目标 `Scope` 传入 `AppHookModule`（或 `SystemHookModule`）构造器，并使用基类提供的 `readPref(...)` 读取子配置：

```kotlin
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

class NewFeatureHook : AppHookModule(
    PreferenceKeys.NEW_FEATURE_ENABLED,
    ScopeKeys.SYSTEM_UI
) {
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        val subFeatureEnabled = readPref(PreferenceKeys.SUB_FEATURE_ENABLED)
        val level = readPref(PreferenceKeys.NEW_FEATURE_LEVEL)
        val scale = readPref(PreferenceKeys.NEW_FEATURE_SCALE)
        val pattern = readPref(PreferenceKeys.NEW_FEATURE_PATTERN)
        // ... Hook 逻辑 ...
    }
}
```

**要点：**
- `getModuleName()` 返回的字符串同时也是 `xposed_module_config` 中的 Boolean 键，由 `BaseHookModule.isEnabled()` 自动读取
- 如果 Hook 没有子功能开关（仅由模块名控制启用/禁用），则 Hook 中无需额外读取偏好键
- 子功能键使用 `PreferenceKeys.CONSTANT_NAME.name` 获取键名字符串，用 `PreferenceKeys.CONSTANT_NAME.default` 获取默认值

---

## 关键规则

1. **所有 `xposed_module_config` 中的键必须先在 `PreferenceKeys.kt` 中通过对应作用域 `KeyGroup` 自注册**，再在 Repository 和 Hook 中使用；`PreferenceScopeRegistryTest` 会在单元测试阶段拦截裸调 `*Key(...)` 构造器或与 Hook 声明不一致的键。
2. **键名不得重命名**。已存在的键名必须保持不变，以免破坏用户配置。
3. **默认值必须一致**：`PreferenceKeys` 中定义的默认值应与 Repository 和 Hook 中使用的默认值完全一致。
4. **类型必须匹配**：Boolean 键加入 `booleanKeys` 列表，Int 键加入 `intKeys` 列表，以此类推。类型不匹配会导致备份/恢复时数据损坏。
5. **不要手写键名字符串**。始终使用 `PreferenceKeys.CONSTANT_NAME.name` 引用，确保拼写和大小写完全一致。
6. **`PreferenceKeys` 中的 `val` 常量命名**使用 `SCREAMING_SNAKE_CASE`，与 `BoolKey` 的 `name` 参数（通常为 `snake_case` 或 `PascalCase` 的历史命名）区分开。

---

## 文件清单

| 文件                                | 作用                                                     |
|-----------------------------------|--------------------------------------------------------|
| `data/keys/PreferenceKeyTypes.kt`       | 共享 `PreferenceKey<T>` 及各类型键数据类                                    |
| `data/keys/PreferenceKeys.kt`           | `xposed_module_config` 所有键的单一可信源，按类型分列表                        |
| `data/keys/ThemePreferenceKeys.kt`      | `ztool_ui_theme_preferences` 本地主题键的单一可信源                           |
| `data/keys/PreferenceScopeRegistry.kt`  | 所有键到重启 `ScopeRule` 的集中映射（零 I/O）                          |
| `utils/ModulePreferencesUtils.kt`       | 应用侧 SharedPreferences 读写工具                               |
| `utils/DirtyScopeStore.kt`              | 进程级全局脏作用域状态存储，由写入引擎自动标脏并由 `ScopeUtils` 清脏         |
| `data/**/*Repository.kt`                | 各功能模块的 Repository，通过 `PreferenceKeys.CONST.name` 引用键   |
| `hook/modules/**/`                      | Hook 实现，Kotlin Hook 通过 `PreferenceKeys.CONST.name` 读取键 |
| `test/.../PreferenceScopeRegistryTest.kt` | 校验键覆盖率、Hook 双向作用域一致性和弹窗标签完整性                       |
