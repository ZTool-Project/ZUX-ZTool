# Hook Health Self-Check Implementation Plan

Agent-oriented execution checklist for ZTool's Module Health Self-Check feature.

## Frozen Design Decisions

1. **Error capture paradigm**: Base-class initialization-scope error sink (`ModuleLog.error`/`fatal` listener invoked *before* `LEVEL` threshold gating + uncaught `Throwable` catch in `BaseHookModule.safeHandleLoadPackage` / `safeHandleSystemServerStarting` + `hookWithId` installation counter + targeted cleanup of misclassified Hook log levels). **No repo-wide `return -> throw` refactor.**
2. **Partial failure verdict**: Any Hook module emitting `logger.error`/`fatal` (or throwing uncaught `Throwable`) during initialization is marked **Error**, even when `initHookCount > 0` (*partial failure = error*).
3. **Storage identity**: Records are keyed by `(moduleKey, hookClass, processName)` so multi-class sibling hooks sharing one `moduleKey` in the same process (e.g. `WorkDesktopPortrait` / `PcAllAppsPortraitGrid` / `WorkspaceLabelTwoLine` in `com.zui.desktoplauncher`, `ZuiDialogSkinHook` / `PackageInstallerButtonSkinHook` in `com.android.packageinstaller`) never clobber one another when one class clears and a sibling fails.
4. **IPC & boot resilience**: Hook processes report batched outcomes asynchronously to exported `HookHealthProvider` (`content://com.qimian233.ztool.hook_health`) via `ContentProvider.call()`. Do **not** mark ZTool `directBootAware`; instead buffer pending outcomes per `(moduleKey, hookClass)` in memory on the Hook side and retry with bounded backoff across Direct Boot (`USER_LOCKED` -> `USER_UNLOCKED`). Shut down the reporter executor in `HookInit.onHotReloading`.
5. **Counting & UI mapping**:
   - `HookHealthEvaluator` (pure Kotlin/Android, zero `libxposed` dependency) evaluates user-facing Hook features against local SSOT `ModulePreferencesUtils` (`xposed_module_config`) and `HookHealthStore` records filtered to `moduleVersionCode == BuildConfig.VERSION_CODE`.
   - Disabled features never count toward `errorCount` and never tint UI rows red.
   - Multiple processes or sibling classes failing for one feature count as **1** abnormal feature in the summary while listing all per-process/per-class records in the expandable row detail panel.
6. **Home Working Status Card**:
   - Keep Line 1 (`bothActive`) as `R.string.page_home_module_active` (`"模块已激活"`) + `ApiVersionBadge`.
   - Insert Line 2: `R.string.page_home_module_health_summary` (`"总计 %1$d | 启用 %2$d | 异常 %3$d"` / `"Total %1$d | Enabled %2$d | Abnormal %3$d"`), keeping `state.moduleVersion` below it.
   - Add `onModuleStatusClick: () -> Unit = {}` callback parameter through `ModuleStatusCard` -> `HomeCardStack` -> `HomeScreen` (dedicated abnormal-module list page is out of scope for this phase).
7. **Setting-Row Red State & Expandable Detail Panel**:
   - Provide `LocalHookHealthUiState` at root in `MainActivity.kt` and `LocalSettingRowHasError` inside `HighlightableSettingRow`.
   - Tint errored row titles red across `Material3Expressive`, `Miuix`, and `Bios`, and attach a clickable `"运行异常 · 点击查看"` banner below the row inside `HighlightableSettingRow` that expands an inline detail panel (timestamp, process, stage, installed hook count / exception summary, monospace stack trace, clear single / clear all) without interfering with toggling the row's switch.

---

## Execution Steps

- [x] **Step 1 — Audit Hook Inventory, `isEnabled()` Overrides, UI Mapping & Log Levels**
  - Audited all 192 `HookManager` registrations (179 unique `moduleKey`s; 174 match `ScreenCatalog` row IDs 1:1; 5 special mappings: `systemui_charge_watts`, `systemUI_RealWatts`, `qs_round_corner`, `disable_GameAudio_app`, legacy UI-less `clean_global_search`).
  - Audited all 21 `isEnabled()` overrides and all 34 zero-`logger.error` modules + false-positive `logger.error` sites.

- [x] **Step 2 — App-Side Model, Atomic Store & `HookHealthProvider` IPC**
  - Create `app/src/main/java/com/qimian233/ztool/data/health/HookErrorRecord.kt` (record model, `HookRecordKey`, JSON & Bundle codecs, 16 KB stack trace cap, `SCHEMA_VERSION = 1`).
  - Create `app/src/main/java/com/qimian233/ztool/data/health/HookHealthStore.kt` (process-wide singleton backed by `noBackupFilesDir/hook_health_records.json`, `synchronized` lock + atomic temp-file rename, reactive `StateFlow<List<HookErrorRecord>>` filtered to `BuildConfig.VERSION_CODE`, `applyBatch`, `clearRecord`, `clearModule`, `clearAll`).
  - Create `app/src/main/java/com/qimian233/ztool/provider/HookHealthProvider.kt` (`com.qimian233.ztool.hook_health`, `call()` methods `ping`, `report_batch`, `clear_all`; UID allowlist covering `SYSTEM_UID`, `myUid()`, `ScopeKeys.all`, and TTL-cached `XposedServiceBridge.getScope()`; CRUD methods throw `UnsupportedOperationException`).
  - Update `app/src/main/AndroidManifest.xml`: add `android:forceQueryable="true"` on `<application>` and register `HookHealthProvider` with `tools:ignore="ExportedContentProvider"`.

- [x] **Step 3 — Hook-Side Scoped Init Capture & Batched Async Reporter**
  - Update `hook/base/ModuleLog.kt`: add per-instance init-error sink callback invoked in `error()` and `fatal()` before `LEVEL` threshold filtering; trim KDoc to <= 8 lines.
  - Update `hook/base/BaseHookModule.kt`: add scoped `InitCapture` around `safeHandleLoadPackage` and `safeHandleSystemServerStarting`, increment `initHookCount` in `hookWithId`, route uncaught `Throwable` through `logger.error` + capture, and return `HookInitOutcome` (`Skipped`, `Healthy`, `Failed`).
  - Create `hook/base/HookHealthReporter.kt`: batch outcomes per `HookManager` pass, resolve `Context` safely (`ActivityThread.currentApplication()` posted on main looper when needed for apps; `ActivityThread.currentActivityThread().getSystemContext()` for `system_server`), dispatch `ContentResolver.call` on a single daemon `ThreadPoolExecutor(0, 1, 5L, SECONDS)` (`contextClassLoader = null`), retry pending outcomes with bounded backoff (`2s, 6s, 15s, 30s, 60s`) for Direct Boot resilience, and expose `shutdown()`.
  - Wire `HookManager.kt` (`handlePackageLoaded`, `handleSystemServerStarting`, `replayAllHooks`) and `HookInit.kt` (`onHotReloading` -> `HookHealthReporter.shutdown()`).

- [x] **Step 4 — Targeted Hook Log-Level Normalization**
  - Demote non-error ZUXOS fallback log in `NotificationCenterTransparency.kt` (`logger.error` -> `logger.debug`) and runtime skip log in `LocalOtaSafInstallHook.kt` (`logger.error` -> `logger.warn`).
  - Promote blocking init target-missing `logger.warn` / silent `return` branches to `logger.error` across:
    - `systemframework/SplitScreenMandatory.kt`
    - `systemframework/UnlockOvCommonAppListHook.kt`
    - `systemframework/HalfWidthPunctHook.kt`
    - `systemframework/AiInputExpand.kt`
    - `zuiui/ZuiDialogSkinHook.kt`
    - `zuiui/ZuiLoadingIndicatorHook.kt`
    - `zuiui/ZuiSwitchStyleHook.kt`
    - `systemui/statusbar/StatusBarChipsFilterHook.kt`
    - `systemui/statusbar/NativeNotificationIcon.kt`
    - `setting/SettingsAppIconUnmaskHook.kt`
    - `packageinstaller/PackageInstallerV2DarkColorHook.kt`
    - `packageinstaller/PackageInstallerAppDetailsHook.kt`
    - `packageinstaller/PackageInstallerOemDialogHook.kt`
    - `packageinstaller/PackageInstallerButtonSkinHook.kt`
    - `launcher/LauncherFreeformEntryHook.kt`
    - `launcher/LauncherFreeformSwipeTriggerHook.kt`
    - `launcher/LauncherAppIconUnmaskHook.kt`
    - `launcher/LauncherIconPackHook.kt`
    - `launcher/grid/DismissCloudFolderConfirmation.kt`
    - `launcher/dockbar/DisableRecentAppsDisplay.kt`
    - `gametool/CpuFrequencyFix.kt`

- [x] **Step 5 — `HookHealthEvaluator`, Bilingual Strings, Home Status Card & Red Row UI**
  - Add preference-commit revision `StateFlow` notification in `ModulePreferencesUtils.kt` (triggered on both `onCommitted` and `onServiceBind` bootstrap).
  - Create `data/health/HookHealthEvaluator.kt` & `data/health/HookHealthRepository.kt` (feature bindings covering 100% of UI-backed Hook modules + composite `isEnabled` predicates + umbrella multi-row mapping, producing `HookHealthSummary` and `Map<String, List<HookErrorRecord>>` for active UI rows).
  - Add bilingual strings to `res/values/strings.xml` and `res/values-en-rUS/strings.xml` with numbered placeholders.
  - Update `HomeViewModel.kt`, `HomeCards.kt`, `HomeRoute.kt`, and `HomeCardPreviewRoute.kt` for the status card summary line and `onModuleStatusClick` callback.
  - Create `ui/components/HookHealthRowPanel.kt` and wire `SettingHighlight.kt`, `ZToolSettings.kt`, `BiosPalette.kt`, `BiosSettings.kt`, and `MainActivity.kt` for red titles + expandable error details + single/all clear actions across Material3Expressive, Miuix, and BIOS (including `Tier.Narrow` layout safety).

- [x] **Step 6 — Unit Tests, Build Verification, Plan Archival & Commit**
  - Add `HookHealthStoreTest.kt` and `HookHealthEvaluatorTest.kt` (verifying `HookManager` 100% module coverage, versionCode filtering, disabled-switch suppression, multi-process deduplication, sibling-class non-clobbering, and umbrella row mapping).
  - Run `python tools/check_unused_strings.py`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `git diff --check`.
  - Archive `HOOK_HEALTH_CHECK_PLAN.md` -> `docs/archive/hook_health_check/HOOK_HEALTH_CHECK_PLAN.md` and commit (leaving `../../../TODO.md` untouched).
