# AGENTS.MD

## Agent Quick Start

- Generate your commit message as `.gitmessage` indicates (English by default).
- No Java. The Android APP part of this repository is Kotlin-only.
- Explicitly assign UTF-8 as the decode format for all project files to handle Chinese characters.
- **Avoid AGENTS.MD bloating**: put detailed workflows and background explanations into referenced guides under `docs/` and keep `AGENTS.MD` under **20 KiB (20,480 bytes)** so system rule injection never truncates it.

## Git And Workflow Rules

- Start by checking `git status --short`. Do not revert unrelated user changes.
- Keep edits scoped to the request.
- Do not commit build outputs, IDE files, Gradle caches, keystores, or unrelated untracked files.
- Completed user-requested tasks **must be committed** unless the user explicitly says not to commit.
- Before committing, review `git diff --check` and the staged diff.
- Use concise commit messages following `.gitmessage`.
- If `git commit` times out on GPG signing, retry once; if it still fails, commit without GPG signing.

## Typical Work Flow

1. Analyze the request. If requirements are ambiguous or missing critical info, ask the user before implementing.
2. Plan the task. If estimated work exceeds 10 steps or 10 files, write an agent-oriented Markdown plan in the repo root.
3. Execute the plan: edit files, run required checks from **Verification**, **commit changes**, and mark items done.
4. Once a root-level plan is fully complete, move it to `docs/archive/<plan_folder>/`.
5. Continue until all tasks are done, required external input cannot be obtained, or critical tools (`gradlew.bat`, `git`, `javap`, `javac`) fail 3 times.

## Project Summary

ZUX-ZTool is a single-module Android project (`:app`, package `com.qimian233.ztool`) for Lenovo ZUX OS/ZUI devices: Jetpack Compose UI, LSPosed/libxposed Hook modules, root/shell utilities, foreground log collection, config backup/restore, and embedded Magisk module assets.

Use English for new agent-facing documentation where practical; existing user-facing strings and legacy Chinese logs may remain Chinese.

## Current Build Facts

- Root project: `ZTool` / module: `:app` (see `gradle/libs.versions.toml` and `app/build.gradle.kts` for versions and dependencies).
- Build variants: `debug` (fast edit loop), `dev` (debuggable + R8, required for LSPosed on-device verification), `release` (distribution).
- Compile check: `.\gradlew.bat assembleDebug` (Windows) or `./gradlew.bat assembleDebug` (WSL2/Git Bash).
- On-device LSPosed check: `.\gradlew.bat assembleDev` (install `app-dev.apk`).
- For Miuix APIs or component behavior, consult the official [Dokka site](https://compose-miuix-ui.github.io/miuix/dokka/index.html) instead of decompiling local dependencies.

## Project Structure — Boundary Rules Only

- Docs live under `docs/` (`hook/`, `preference_key/`, `dex_index/`, `logging/`, `strings/` are active guides; `archive/` is outdated; `research/` holds analysis notes). Prefer active guides over scanning source.
- Reference AARs live under `reference/`; maintenance scripts under `tools/`.
- Keystores (`*.jks`, `*.keystore`) are gitignored — never commit them.
- Single sources of truth:
  - `app/src/main/java/com/qimian233/ztool/data/keys/PreferenceKeys.kt` — `xposed_module_config` keys (self-registering typed list + `ScopeRule`).
  - `app/src/main/java/com/qimian233/ztool/data/keys/ThemePreferenceKeys.kt` — local-only `ztool_ui_theme_preferences` keys.
  - `app/src/main/java/com/qimian233/ztool/data/keys/ScopeKeys.kt` — scope package names, `HowToRestart`, and localized `@StringRes labelRes`.
  - `app/src/main/java/com/qimian233/ztool/data/keys/PreferenceScopeRegistry.kt` — zero-I/O lookup over `ScopeRule` driving `DirtyScopeStore`.
  - `app/src/main/java/com/qimian233/ztool/data/features/FeatureCatalog.kt` — Features-grid cards (projected into `SearchIndex`).
- Layering: `screens/**` and `ui/**` must not do preference I/O, shell/root calls, or raw threads directly; use `data/**/*Repository.kt` and `viewmodel/**` `UiState`.
- Hooks live in `hook/` (entry `hook/HookInit.kt`); per-app modules in `hook/modules/<package>/`.
- Offline DexKit indexing lives in `dexindex/` (pure Kotlin, no libxposed); hook-side reader is `hook/base/DexIndexStore.kt`.
- Foreground services stay in `service/` and must declare an appropriate `foregroundServiceType`.

## Manifest And Xposed Contracts

Keep these stable unless explicitly requested:

- Manifest components (`MainActivity`, `LogCollectorService`, `MediaOutputTileService`, `DexIndexReceiver`) and their intent actions.
- Existing SharedPreferences/config keys used by Hook modules.
- `app/src/main/resources/META-INF/xposed/java_init.list` (`com.qimian233.ztool.hook.HookInit`).
- `app/src/main/resources/META-INF/xposed/module.prop` (keep hardcoded).
- `app/src/main/resources/META-INF/xposed/scope.list` (build-time LSPosed scope; intentionally hardcoded, not driven by `ScopeKeys`).

## Hook Architecture

This project uses **libxposed API 102**, not legacy Rovo89 Xposed. Read these guides before writing Hook code:

- Design patterns & syntax: [docs/hook/libxposed_guide_ztool_ver.md](docs/hook/libxposed_guide_ztool_ver.md)
- Adding a backend Hook module: [docs/hook/add_new_hook_module.md](docs/hook/add_new_hook_module.md)
- Offline DexKit indexing: [docs/dex_index/readme.md](docs/dex_index/readme.md)

Hard rules:

- Annotate every Hook class with `@SuppressLint("PrivateApi")` (plus `DiscouragedPrivateApi`, `SoonBlockedPrivateApi`, `SdkLintPrivateApi`, or `BlockedPrivateApi` when applicable).
- Do not put single-use string literals into `companion object` fields — inline them at their call site.
- Read sub-settings via `readPref(PreferenceKeys.CONSTANT)` or `PreferenceKeys.CONSTANT.name`; never hand-write key strings.
- **DexIndex**: never run DexKit inside `handleLoadPackage`, and never read the index inside `hookWithId` lambdas — resolve in `handleLoadPackage` and capture values.
- **ScopeKeys**: never hardcode target package strings in Hooks, `FeatureCatalog`, or frontend entries; register new packages in `ScopeKeys.kt` and `scope.list` (`android`/`system` are already in scope). Do not edit `ScopeUtils` to register scopes, and do not remove scope entries unless their Hook modules are removed.
- **DirtyScopeStore**: ViewModels must NOT manually call `markDirty`; `ModulePreferencesSyncEngine` tracks preference changes automatically. Only non-SharedPreferences writes (files, Magisk modules, system XML) call `DirtyScopeStore.markDirty(...)` in their Repository after a confirmed write.
- **XML sync**: `utils/ModulePreferencesUtils.kt` treats local `xposed_module_config` as SSOT; manual `adb` edits require `am force-stop` + relaunch to sync.
- **HookHealthEvaluator**: register every `HookManager` module's `moduleKey` in `data/health/HookHealthEvaluator.kt` (`STANDARD_BOOL_FEATURES`, custom `HookFeatureBinding`, or `IGNORED_NON_UI_MODULE_KEYS` if non-UI).

## Frontend Wiring

Read and follow these guides:

- Adding switches, settings, `FeatureCatalog` cards, and `ScreenCatalog` search entries: [docs/hook/add_frontend_item.md](docs/hook/add_frontend_item.md)
- Adding preference keys: [docs/preference_key/add_new_preference_key_zh-cn.md](docs/preference_key/add_new_preference_key_zh-cn.md)

Hard rules:

- Never read/write `SharedPreferences` directly in Composables; use Repository + ViewModel `UiState`.
- Register every key in `PreferenceKeys.kt` via a scoped `KeyGroup` before use; key names and defaults must match Hook reads exactly.
- Register every user-visible setting row and feature entry in its screen's `ScreenCatalog` (registered in `SearchIndex.catalogs`); decorative-only rows use the `deco_` prefix.

## Firstrun Schema Discipline

Full guide: [docs/firstrun_schema.md](docs/firstrun_schema.md)

- Bump the page's `schemaVersion` in `FirstrunPageSchema.kt` when content/semantics change; keep `AGREEMENT.schemaVersion` in sync with `协议版本` in `res/raw/agreement.md`.
- Never persist schema acceptance in `SharedPreferences` / `PreferenceKeys` (stays in `noBackupFilesDir`).
- I/O failures must degrade to a replay, never crash or block the flow.

## UI And Compose Guidance

- Prefer shared components in `app/src/main/java/com/qimian233/ztool/ui/components` and keep business screens style-agnostic.
- Use `ZToolTheme` and `MaterialTheme.colorScheme`; do not hardcode `FontFamily` or mix `MiuixText` outside Miuix-only glue. Keep `ZToolDefaultFontFamily = FontFamily.SansSerif` (see `docs/research/zui_theme_font_compose_bridge.md`).
- Route all icons through `com.qimian233.ztool.ui.icons.ZToolIcons`; never import `androidx.compose.material.icons.*` or `top.yukonga.miuix.kmp.icon.*` in screens, firstrun pages, or shared UI.
- Keep style/theme/dynamic color/AMOLED settings in the theme layer, not feature pages.
- Do not reintroduce XML/View/Fragment navigation or put shell/root, raw threads, preference I/O, or imperative dialogs in Composables.

## Resources And Assets

- String locales: `res/values/` (default, Chinese) and `res/values-en-rUS/` (English); non-strings also use `values-night/`.
- Do not edit `assets/embedding/` unless the task targets Magisk/embedding behavior.

## Code Comments And KDoc Discipline

Applies to every `.kt` file you touch (out of scope: `reference/**`, `assets/embedding/**`). Only clean comments in files you already touch.

- Hard cap: **8 lines per KDoc block** (including `/**` and `*/`). Same rule applies to consecutive `//` / `/* */` blocks.
- State only *what* (plus `@param`/`@return`/`@throws` when non-obvious). Do not explain *how*, host internals, or call chains in code.
- Reverse-engineering findings go to `docs/research/` (leave a one-line `// See docs/research/<name>.md` pointer) — never delete them without migrating.
- Never put reflection targets in KDoc square brackets (`[SomeHostClass]`); use backticks or plain text.
- Only use Chinese in KDoc when quoting host UI text verbatim.
- Delete restating comments and commented-out dead code. Keep comments for magic values/derivations, version branches, timing/race constraints, and counter-intuitive workarounds.

## String Resource Discipline

Out of scope: `reference/**`, `assets/embedding/**`, `tools/*.py`, `docs/changelog/**`, `res/raw/*.md`, and non-UI Repository/Service/shell messages.

- Follow `<ownership-prefix>_<path>_<meaning>_<role>` from [docs/strings/rename_strings_plan.md](docs/strings/rename_strings_plan.md); ask before introducing a new `role` or tier.
- Update both `res/values/strings.xml` and `res/values-en-rUS/strings.xml` with identical `name` attributes in the same change.
- Always number placeholders (`%1$s`, `%2$d`); bare `%s`/`%d` is forbidden. Use `<plurals>` for quantities.
- Use `translatable="false"` only for brand names, technical format strings, and pure symbols.
- Do not add "需要重启…" / "restart required" hints unless requested.
- Cross-process (`ztool_*`) Hook strings: keep hook-side `FALLBACK_*` literals character-for-character identical to `strings.xml`.

## On-Device Builds (LSPosed)

- Use `.\gradlew.bat assembleDebug` only for the local edit/compile loop.
- Use `.\gradlew.bat assembleDev` and install `app-dev.apk` for **any** verification or benchmarking on a device with LSPosed enabled. Never verify update/relaunch behavior with an unminified `debug` APK on an LSPosed device.

## Verification

1. Code/resource/Manifest/Gradle changes: run `.\gradlew.bat assembleDebug` (or `.\gradlew.bat assembleDev` for LSPosed on-device verification). Doc-only or comment/KDoc-only changes require `git diff --check` at minimum.
2. String resource added/renamed/removed: run `python tools/check_unused_strings.py` (confirm 0 missing between `values/` and `values-en-rUS/`, no new UNUSED) and verify any `ztool_*` hook `FALLBACK_*` matches verbatim.
3. Setting row or feature entry added/moved/renamed: run `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.SearchIndexConsistencyTest"`.
4. UI icons added or screen icon imports changed: run `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.ui.icons.ZToolIconsContractTest"`.
5. Preference key, Hook target package, or `ScopeKeys` entry added/changed: run `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.data.keys.PreferenceScopeRegistryTest"`.
6. Hook module added/removed/renamed in `HookManager`, or `HookHealthEvaluator` changed: run `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.data.health.HookHealthEvaluatorTest"`.
7. **Commit your changes** (per `.gitmessage`).

## Common Commands

```powershell
git status --short
.\gradlew.bat assembleDebug
.\gradlew.bat assembleDev
git diff --check
git commit ...
```
