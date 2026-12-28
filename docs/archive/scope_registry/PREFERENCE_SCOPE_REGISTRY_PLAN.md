# PreferenceScopeRegistry & Global DirtyScopeStore Plan

- [x] Step 1: Complete `PreferenceKeys.kt` missing typed list entries and add `allKeyNames` / `defaultValueOf` helpers
- [x] Step 2: Create pure-Kotlin `PreferenceScopeRegistry.kt` mapping all 334 `PreferenceKeys` to `ScopeRule`
- [x] Step 3: Create `DirtyScopeStore.kt` and wire committed preference notifications + `ScopeUtils.restartScope` clearing
- [x] Step 4: Move non-SharedPreferences side-effect `markDirty` calls into `AnimationWallpaperSettingsRepository`, `CustomizeAboutDeviceInfoRepository`, and `SettingsDetailRepository`
- [x] Step 5: Refactor `ScopeRestartUiState` and `ZToolRestartScopeDialogs` to consume `DirtyScopeStore` and support `PACKAGE_INSTALLER` label
- [x] Step 6: Remove manual `markDirty` from all 11 ViewModels and converge `FreeformHub` + `ResolverMenu` onto `ScopeRestartUiState` & `ZToolRestartScopeDialogs`
- [x] Step 7: Add/update unit and contract tests (`PreferenceScopeRegistryTest`, `ScopeRestartUiStateTest`, `ModulePreferencesSyncEngineTest`)
- [x] Step 8: Run `testDebugUnitTest` & `assembleDebug`, archive plan to `docs/archive/scope_registry/`, and commit
