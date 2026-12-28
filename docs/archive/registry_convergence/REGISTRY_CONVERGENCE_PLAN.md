# Registry Convergence Plan

Converges ZTool's scattered duplicate registries (`ScopeKeys` + `RestartScopeDialog`, `PreferenceKeys` typed lists + `PreferenceScopeRegistry`, `ThemePreferenceKeys` typed lists, `FeatureCatalog` + `SearchIndex`, and 39 screen setting-row declarations) into three orthogonal single-declaration layers without changing runtime behavior, persisted key names, or adding new product features.

- [x] Step 1: Merge `@StringRes labelRes` into `Scope` and self-register `ScopeKeys.all`, eliminating the duplicate `when (scope)` table in `RestartScopeDialog.kt`
- [x] Step 2: Introduce `PreferenceKeyRegistry` + `ScopeRule` binding on `PreferenceKey<T>`, migrate all 394 `PreferenceKeys` and 14 `ThemePreferenceKeys` to single-line self-registering declarations, and reduce `PreferenceScopeRegistry.kt` to a pure delegation facade
- [x] Step 3: Add typed `PreferenceKey` load/save helpers on `ModulePreferencesUtils` and optional `BoolKey` / `Scope` constructor wiring + default-aware `isEnabled()` + `readPref(...)` helpers on `BaseHookModule` / `AppHookModule` / `SystemHookModule`
- [x] Step 4: Introduce `ScreenCatalog`, `FeatureCard.toSearchEntry()`, and `@Composable` `SearchEntry` -> `SettingItem` / `HighlightableSettingRow` adapters
- [x] Step 5: Migrate all 39 screens in `SearchIndex.kt` to co-located `ScreenCatalog` objects (binding `PreferenceKey`s directly where applicable) and replace the 2,969-line `SearchIndex.kt` monolith with catalog aggregation
- [x] Step 6: Update contract unit tests (`PreferenceScopeRegistryTest`, `ThemePreferenceKeysTest`, `SearchIndexConsistencyTest`) to validate object-level invariants directly, and update `AGENTS.md` + `docs/preference_key/` + `docs/hook/` guides
- [x] Step 7: Run unit tests + `assembleDebug` + `git diff --check`, archive this plan to `docs/archive/registry_convergence/REGISTRY_CONVERGENCE_PLAN.md`, and commit scoped changes
