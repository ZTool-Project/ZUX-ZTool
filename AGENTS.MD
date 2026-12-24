# AGENTS.MD

## Agent Quick Start

- Generate your commit message as `.gitmessage` indicates.
- No Java. The Android APP part of this repository is Kotlin-only.
- Explicitly assign UTF-8 as the decode format for all project files to handle Chinese characters.

## Project Summary

ZUX-ZTool is a single-module Android project (`:app`, package `com.qimian233.ztool`) for Lenovo ZUX OS/ZUI devices. It combines a Jetpack Compose app UI, LSPosed/libxposed Hook modules, root/shell utilities, foreground log collection, configuration backup/restore, and embedded Magisk module assets.

Use English for new agent-facing documentation where practical. Existing user-facing strings and legacy Chinese logs may remain Chinese.

## Current Build Facts

- Root project name: `ZTool`
- Android module: `:app`
- Android Gradle Plugin: `9.4.1`
- Kotlin: `2.3.21`
- Compose BOM: `2025.10.00`
- Miuix: `top.yukonga.miuix.kmp:miuix-ui-android:0.9.3`
- `compileSdk` / `targetSdk`: `37`
- `minSdk`: `27`
- Java/Kotlin JVM target: `11`
- Xposed API: libxposed API 102
- Hidden API bypass: `org.lsposed.hiddenapibypass:hiddenapibypass:4.3`
- DexKit: `org.luckypray:dexkit:2.3.0`
- Build variants: `debug` (fast edit loop), `dev` (debuggable + R8, for on-device verification), `release` (distribution)
- Main verification command: `.\gradlew.bat assembleDebug` (Windows PowerShell or CMD) or `./gradlew.bat assembleDebug` (WSL2 and Git Bash)
- On-device install command: `.\gradlew.bat assembleDev` — required when the target device runs LSPosed, see "On-Device Builds"

For any Miuix API or component behavior, consult the official [Dokka site](https://compose-miuix-ui.github.io/miuix/dokka/index.html) instead of decompiling or reading locally downloaded dependencies:

## Project Structure — Boundary Rules Only

Do not rely on a memorized file tree; explore the repository directly when needed. The durable structural rules are:

- All project documentation lives under `docs/` (`hook/`, `preference_key/`, `dex_index/`, `logging/`, `strings/` are active guides; `archive/` holds outdated docs; `research/` holds analysis notes). The active guides referenced below are the canonical reading list — prefer them over scanning source.
- Reference AARs are under `reference/` and maintenance scripts are under `tools/`.
- Keystore/signing files (`*.jks`, `*.keystore`) are gitignored and intentionally not stored in the repository — never commit them.
- Single sources of truth in code:
  - `app/src/main/java/com/qimian233/ztool/data/keys/PreferenceKeys.kt` — every key in `xposed_module_config`, self-registering its typed list membership and restart `ScopeRule` in one declaration.
  - `app/src/main/java/com/qimian233/ztool/data/keys/ThemePreferenceKeys.kt` — every key in `ztool_ui_theme_preferences` (local-only app UI theme config, sharing `PreferenceKeyTypes.kt` / `PreferenceKeyRegistry`).
  - `app/src/main/java/com/qimian233/ztool/data/keys/ScopeKeys.kt` — every scope package name, preferred restart method, and localized `@StringRes labelRes`.
  - `app/src/main/java/com/qimian233/ztool/data/keys/PreferenceScopeRegistry.kt` — pure-Kotlin, zero-I/O lookup facade over the `ScopeRule` bound on each `PreferenceKeys` entry, driving `DirtyScopeStore`.
  - `app/src/main/java/com/qimian233/ztool/data/features/FeatureCatalog.kt` — every Features-grid card's icon source, scope source, and availability (projected automatically into `SearchIndex`).
- Layering: screens (`screens/**`) and shared UI (`ui/**`) must not do preference I/O, shell/root operations, or raw threads directly; persistence lives in `data/**/*Repository.kt`, values flow through `viewmodel/**` UiStates.
- Hook entry point and infrastructure live in `hook/` (entry: `hook/HookInit.kt`, registered in `app/src/main/resources/META-INF/xposed/java_init.list`); per-app Hook modules live in `hook/modules/<package>/`.
- App-side offline DexKit indexing lives in `dexindex/` (pure Kotlin, no libxposed dependency); the hook-side reader is `hook/base/DexIndexStore.kt`.
- Foreground services live in `service/`. Currently: `LogCollectorService` (foreground, `specialUse`, not exported) and `MediaOutputTileService`. New services must declare an appropriate `foregroundServiceType` and stay in `service/`.

## Manifest And Xposed Contracts

Keep these stable unless the task explicitly targets them:

- Existing Manifest component declarations (`MainActivity`, `LogCollectorService`, `MediaOutputTileService`, `DexIndexReceiver`) and their intent actions.
- Existing SharedPreferences/config keys used by Hook modules.
- `app/src/main/resources/META-INF/xposed/java_init.list` — Hook entry class (`com.qimian233.ztool.hook.HookInit`).
- `app/src/main/resources/META-INF/xposed/module.prop` — module metadata (e.g. `minApiVersion`, `staticScope`); keep hardcoded.
- `app/src/main/resources/META-INF/xposed/scope.list` — the LSPosed injection scope declaration (build-time; package names are intentionally hardcoded there, NOT driven by `ScopeKeys`).

Hook scope packages include Android framework/system apps and ZUI/third-party apps such as `android`, `com.android.systemui`, `com.android.settings`, `com.zui.launcher`, `com.lenovo.ota`, `com.sohu.inputmethod.sogou*`, and others; see `ScopeKeys.kt` for the authoritative list.

## Hook Architecture

Core files (all Kotlin):

- `hook/HookInit.kt`: Xposed entry point.
- `hook/base/BaseHookModule.kt`: base class; `AppHookModule` for app hooks, `SystemHookModule` for system-framework hooks.
- `hook/base/HookManager.kt`: registration and dispatch for Hook modules.
- `hook/base/DexIndexStore.kt`: hook-side offline DexKit index reader (only index class allowed to touch libxposed).
- `utils/ModulePreferencesUtils.kt`: app-side SharedPreferences read/write; treats local `xposed_module_config` as the SSOT with write-through and `onServiceBind` diff sync to LSPosed `RemotePreferences`, and uses `PreferenceKeys` list-based matching for backup/restore type inference (note: manual `adb` edits to the local XML require `am force-stop` + relaunch to sync).

**libxposed Hook design patterns**: This project uses the libxposed API, NOT the legacy Rovo89 Xposed API — the two are almost entirely different syntactically. An agent unfamiliar with Hook development here should read the [guide](docs/hook/libxposed_guide_ztool_ver.md) instead of scanning hook sources; it defines the project's canonical Hook patterns (base-class choice, required method trio, ClassLoader acquisition, `findField`/`findMethod`, `hookWithId` with per-scope unique IDs, Chain SAM syntax, remote preferences reads, and the DexKit offline-index anti-obfuscation rule):

### Adding A Hook

0. If you are not yet familiar with this project's libxposed Hook patterns, read `docs/hook/libxposed_guide_ztool_ver.md` first before writing any Hook code.
1. Create a Hook class extending `AppHookModule(PreferenceKeys.CONSTANT, ScopeKeys.TARGET)` (or `SystemHookModule(PreferenceKeys.CONSTANT)` for system framework), in **Kotlin**. Annotate every Hook class with `@SuppressLint("PrivateApi")` (and add `DiscouragedPrivateApi`, `SoonBlockedPrivateApi`, `SdkLintPrivateApi`, or `BlockedPrivateApi` whenever those hidden-API checks apply). Do not put single-use string literals into `companion object` fields — inline them at their call site. Legacy overrides of `getModuleName()` / `getTargetPackages()` remain supported when custom logic is needed.
2. Implement `handleLoadPackage(...)` (or `handleSystemServerStarting(...)` for system-framework hooks). Register any new target package in `ScopeKeys.kt` first (see "Scope Management") and add it to `scope.list`. Passing `PreferenceKeys.TEST_HOOK` always enables a test hook without a frontend switch.
3. Read Hook sub-settings via `readPref(PreferenceKeys.CONSTANT_NAME)` (or `remotePreferences.getXxx(PreferenceKeys.CONSTANT_NAME.name, PreferenceKeys.CONSTANT_NAME.default)`). Do not hand-write key strings.
4. Register the Hook class in the per-scope registration method of `hook/base/HookManager.kt` that matches `getTargetPackages()` (`registerSystemUIModules()`, `registerLauncherModules()`, ...); `registerAllModules()` calls them all.
5. If the Hook needs a user-facing toggle, add the frontend state according to `docs/hook/add_frontend_item.md`. New backend module guide: `docs/hook/add_new_hook_module.md`.

### Offline DexKit Index (DexIndex)

DexKit lookups must NOT run inside `handleLoadPackage` (they break LSPosed hot reload — replay re-creates the bridge for the same APK and the native state conflicts). Instead, use the offline index pipeline:

- App side (`com.qimian233.ztool.dexindex`, pure Kotlin, **no libxposed dependency**): one `DexIndexer` per scope package (see `DexIndexRegistry`); `DexIndexManager` runs them after install/update (triggered by `DexIndexReceiver`), on app start when the target APK fingerprint changed, or via the Settings manual refresh entry. Results are written atomically to `<scopePackage>.json` in the module's private `filesDir` root (Remote Files cannot address subdirectories).
- Hook side (`hook/base/DexIndexStore.kt`): reads the JSON via `XposedInterface.openRemoteFile(...)` (Remote Files — the LSPosed daemon reads the module's private `filesDir` with privileges, no chmod needed). Any failure returns null and the hook falls back to hardcoded names.
- Never read the index inside hook lambdas (`hookWithId` callbacks) — resolve values in `handleLoadPackage` and capture them.
- Constants: `DexIndexConstants.kt`. Full guide: `docs/dex_index/readme.md`.

### Scope Management

**`ScopeKeys` is the single source of truth for scope package names in code.** Every place that manages scope packages — Hook `getTargetPackages()` implementations, `FeatureCatalog` card scope declarations, and frontend feature entries — must reference `ScopeKeys.CONSTANT.packageName` and never hardcode package name strings. `ScopeUtils.getScopes()` / `getScopePackages()` are consumers that delegate to the catalog; they are not declaration points. The `HowToRestart` registered on each `Scope` drives the unified restart logic in `ScopeUtils.restartScope()`.

When adding a Hook that targets a package:

1. Register the package in `ScopeKeys.kt` (with its preferred `HowToRestart` and localized `@StringRes labelRes`) before using it anywhere; `RestartScopeDialog.kt` reads `scope.labelRes` directly.
2. Reference `ScopeKeys.CONSTANT` in the Hook (`AppHookModule(PreferenceKeys.KEY, ScopeKeys.CONSTANT)` or `getTargetPackages()`), declare its preference keys through the matching scoped `KeyGroup` in `PreferenceKeys.kt`, and add the scope to the relevant `FeatureCatalog` card's `FeatureScopeSource.Fixed` scopes if the package belongs to a frontend feature's required in-scope gate. `ScopeUtils` delegates to the catalog — do not edit it.
3. Add the package to the build-time `scope.list` resource.

Dirty-scope tracking is centralized and automatic: `ModulePreferencesSyncEngine` resolves `PreferenceScopeRegistry` on committed effective preference changes and updates the process-wide `DirtyScopeStore`, while `ScopeUtils.restartScope()` clears succeeded non-`Reboot` scopes. ViewModels must NOT manually call `markDirty`; only non-SharedPreferences side-effect writes (files, Magisk modules, system XML) call `DirtyScopeStore.markDirty(...)` in their Repository after a confirmed write.

Other scope rules:

- **`android` and `system` (system framework) are already in scope** — no change needed for system-framework hooks.
- **Always verify scope coverage after adding a new Hook module.** If a target package is missing from scope, the Hook will silently never execute.
- Do NOT remove scope entries unless their corresponding Hook modules are also removed.
- The scope is a build-time declaration; users must also configure it in LSPosed Manager.

## Frontend Wiring

When adding a Hook switch or other Hook-facing setting in the app UI, read and follow:

```text
docs/hook/add_frontend_item.md
```

**For preference key management**, all keys are centrally defined in `PreferenceKeys.kt`. When adding a new key, read:

```text
docs/preference_key/add_new_preference_key_zh-cn.md
```

The durable rules are:

- Do not read or write SharedPreferences directly from Composables.
- Put persistence in the appropriate `data/**/**Repository.kt`.
- Expose values through `UiState` and mutate them through the matching `ViewModel`.
- Hook-related settings must use `ModulePreferencesUtils` and the shared `xposed_module_config` preference file.
- **Preference keys must be registered in `PreferenceKeys.kt` via a scoped `KeyGroup` (`systemUi.bool(...)`, `userManaged.bool(...)`, `appLocal.bool(...)`, etc.)** before use in Repository or Hook code — a single line registers the constant, typed list membership, and `ScopeRule`. Reference keys via typed `ModulePreferencesUtils.load(key)` / `save(key, value)` or `PreferenceKeys.CONSTANT_NAME.name` — never write key strings by hand. `PreferenceScopeRegistryTest` enforces 100% key coverage, Hook target consistency, and `ScopeKeys` label coverage.
- Preference keys and default values must match the Hook-side reads exactly.
- Use existing shared setting components and `SearchEntry` rendering helpers (`spec.switchItem(...)`, `spec.dropdownItem(...)`, `spec.sliderItem(...)`, `spec.entryItem(...)`, etc.) where applicable.

**Features-grid cards** are registered in `FeatureCatalog.kt`; follow the `注册功能卡片` section of `docs/hook/add_frontend_item.md`. `FeaturesRoute`, `ScopeUtils`, and `SearchIndex` feature-card entries are consumers of `FeatureCatalog`, not separate registration points.

**Search index maintenance**: every user-visible setting row and feature entry must be
searchable. Each screen co-locates an `internal object XxxCatalog : ScreenCatalog(...)`
(registered in `SearchIndex.catalogs`), declares rows once via `prefRow(PreferenceKeys.X, ...)`
or `row(...)`, and renders them via `XxxCatalog.ROW.switchItem(...)` (or `key = XxxCatalog.ROW.id`).
Decorative-only rows use the `deco_` key prefix. `SearchIndexConsistencyTest` enforces catalog
registration, row rendering coverage, and raw-key hygiene at test time; details in `docs/hook/add_frontend_item.md`.

## Firstrun Schema Discipline

The first-run (OOBE) flow is schema-driven. Every flow page registers an `order` and a
`schemaVersion` in `app/src/main/java/com/qimian233/ztool/data/home/FirstrunPageSchema.kt`;
per-page acceptance lives in `FirstrunSchemaRepository` (`noBackupFilesDir`). Maintain
this as a standing discipline whenever the Firstrun flow is touched:

- **Bump the page's `schemaVersion`** whenever its content or semantics change in a way
  users must see again (agreement text, verify question, permission list, ...). The next
  launch replays the flow from Splash, limited to stale pages, and re-records them.
  Keep `AGREEMENT.schemaVersion` in sync with `协议版本` in `res/raw/agreement.md`.
- **Adding a page** means: a registry entry (its `order` decides the flow position), a
  `FirstrunPage` value with its `toFirstrunPage()` mapping and `AnimatedContent` branch
  in `ui/firstrun/FirstrunAgreementRoute.kt`, and strings in both `values/` and `values-en*/`.
- **Never persist schema acceptance in SharedPreferences / `PreferenceKeys`**: it must
  stay out of adb backup and the in-app config export, so a restored backup can never
  silently skip pages the user never saw.
- The acceptance store is bookkeeping, not a gate: I/O failures degrade to a replay,
  never to a crash or a blocked flow.

## UI And Compose Guidance

The current UI direction is Compose-first. For Compose migration-specific work, also read:

```text
docs/archive/compose_refactor/agents.md
```

General UI rules:

- Prefer shared components in `app/src/main/java/com/qimian233/ztool/ui/components`.
- Keep business screens style-agnostic; route Material/Miuix differences through theme and shared component adapters.
- Use `ZToolTheme` and `MaterialTheme.colorScheme` for normal app colors.
- `ZToolTheme` bridges `ZToolDefaultFontFamily` and `MaterialTheme.typography` <-> `MiuixTheme.textStyles` for both styles; business screens should continue using `MaterialTheme.typography.*` / `material3.Text`, and avoid hardcoding any `FontFamily` or mixing `MiuixText` outside Miuix-only glue components. `ZToolDefaultFontFamily` must remain `FontFamily.SansSerif` (not `FontFamily.Default`) so ZUI theme fonts apply; see `docs/research/zui_theme_font_compose_bridge.md`.
- All UI icons must go through `com.qimian233.ztool.ui.icons.ZToolIcons`. Screens, firstrun pages, and shared UI components must not import or reference `androidx.compose.material.icons.*` or `top.yukonga.miuix.kmp.icon.*` directly; register new icons in `ZToolIcons` instead (with a Miuix pairing when an idiomatic HyperOS glyph exists). `ZToolIconsContractTest` enforces this at test time.
- Keep frontend style, theme mode, dynamic color, manual seed color, and AMOLED behavior in the theme settings layer, not in feature pages.
- Do not reintroduce XML navigation, View-based screen scaffolding, old adapters, or Fragment navigation for new work.
- Do not put shell/root operations, raw threads, preference I/O, or imperative dialogs directly in Composables. Use Repository/ViewModel/state.

## Resources And Assets

- `res/values/` (default, Chinese) + `res/values-en-rUS/` (English) are the two string locales; non-string resources also use `values-night/`.
- `res/drawable/`, `res/mipmap-*`: icons; `res/raw/`: demo video and user agreement; `res/xml/`: backup/extraction/locale config.
- `assets/embedding/` + `assets/embedding/zuxos_embedding/`: embedded Magisk module config, scripts, sepolicy rules, installer metadata.

Do not edit embedded module assets unless the task is specifically about Magisk/embedding behavior.

## Code Comments And KDoc Discipline

Commenting discipline is a standing requirement for every `.kt` file you touch. Out of
scope: `reference/**`, `assets/embedding/**`.

- **A KDoc block is a label, not an essay.** It may say *what* a class or function does
  (one sentence) plus optional `@param` / `@return` / `@throws` for non-obvious inputs,
  units, ranges, and failure behavior. It must never explain *how* the code works, why
  the host platform behaves that way, call chains, or framework semantics.
- **Hard cap: 8 lines per KDoc block**, including the `/**` and `*/` lines. If the
  content does not fit, it does not belong in code — move it to `docs/research/` and
  leave a one-line pointer (`// See docs/research/<name>.md`).
- **Allowed and required when applicable:** magic values and their derivation (e.g. a
  measured ratio), version branches, timing/race constraints, and counter-intuitive
  workarounds. Everything else follows "the code explains itself".
- **Reverse-engineering findings go to `docs/research/`, never into KDoc.** Deleting
  this knowledge from code without migrating it is not acceptable.
- **Never list reflection targets in KDoc square brackets.** `[SomeHostClass]` is parsed
  as a link to a symbol this project does not own. Use plain text or backticks.
- **Chinese is allowed in KDoc only when quoting host UI text verbatim** (a ZUI menu
  path, a Chinese format token). Everything else is English.
- **`//` and `/* */` obey the same rules** and get no exemption for being consecutive
  lines. Restating comments ("check whether X is enabled" above `isXEnabled()`) are
  deleted on sight; commented-out dead code is deleted, not kept.
- **Only clean comments in files you already touch.** No repo-wide comment sweeps and no
  opening untouched files just to tidy them.
- Private/internal members carry KDoc only when they hold a magic value worth
  explaining.

## String Resource Discipline

Out of scope: `reference/**`, `assets/embedding/**`, `tools/*.py`, `docs/changelog/**`,
`res/raw/*.md`. Non-UI user-visible text (Repository / Service /
shell-command messages) is **not** covered by this round — do not expand a string change
into the data layer.

- **Naming follows `docs/strings/rename_strings_plan.md` exactly** —
  `<ownership-prefix>_<path>_<meaning>_<role>` with its closed role set. Recognize an
  existing compliant name before inventing a new one; a new `role` or tier needs user
  approval first.
- **Every new or edited user-visible string is written to both**
  `res/values/strings.xml` (default, Chinese) and `res/values-en-rUS/strings.xml`,
  with the identical `name` attribute, in the same change.
- **Placeholders are always numbered** (`%1$s`, `%2$d`); a bare `%s`/`%d` is forbidden.
  Quantity-dependent text uses `<plurals>`.
- **`translatable="false"` is only for brand names, technical format strings, and pure
  symbols.** Translatable prose never uses it.
- **Do not write "需要重启…" / "restart required" hints into strings** unless the user
  asks for them; scope-restart behavior is baseline knowledge for Xposed module users.
- **Cross-process (Hook-side) strings:** `strings.xml` is the single source of truth.
  Hook code stores only the resource name (`STRING_*` constants); its `FALLBACK_*`
  literal must match the resource character-for-character and must be updated in the
  same commit as the resource. Fallbacks may never diverge.

## On-Device Builds (LSPosed)

LSPosed 2.2.x re-obfuscates the whole dex set of a module APK whenever that APK is
replaced (`ObfuscationManager.obfuscateDex` in `lspd`), holding a lock that blocks every
process specialization in the meantime. On the ZUI/Android 17 test device the debug APK
carries 73.8 MB of dex (20 files), which pushes the stall past AMS `PROC_START_TIMEOUT`
(10 s): the relaunched app shows a black screen and is then killed, which reads as a
crash. The `dev` variant R8-minifies to 18.2 MB of dex and keeps the worst-case stall at
about 5 s.

Rules:

- Use `.\gradlew.bat assembleDebug` for the edit/compile loop (about 5 s incremental).
- Use `.\gradlew.bat assembleDev` and install `app-dev.apk` for anything verified on a
  device that has LSPosed enabled. Incremental cost is about 26 s, and the variant keeps
  `LeakCanary` and Compose `ui-tooling` so it stays close to debug behaviour.
- Never benchmark or verify update/relaunch behaviour with an unminified `debug` APK on
  an LSPosed device; the timeout masks real results.
- Worst case is installing the module APK and starting any app within the next few
  seconds. Check the gap between `D Zygote: Forked child process <pid>` and
  `I Zygote: Process <pid> created for <pkg>`: under 1 s is healthy, near 10 s means the
  process will be killed.

## Verification

Follow the steps below:

1. If the code changes, run `.\gradlew.bat assembleDebug` after code changes that touch:
    - Compose UI, themes, shared components, or navigation.
    - ViewModels/Repositories used by UI.
    - Hook classes, Hook registration, or Hook preference wiring.
    - Manifest, resources, Gradle files, or embedded assets.

    For documentation-only changes, a build is usually unnecessary; verify with `git diff --check` at minimum. Comment/KDoc-only edits inside `.kt` files do not require a build either.

    If the artifact is meant to be installed on a device that runs LSPosed, use
    `.\gradlew.bat assembleDev` and install `app-dev.apk` instead of the debug APK
    (see "On-Device Builds").
2. If a string resource was added, renamed, or removed, run
   `python tools/check_unused_strings.py` and confirm the report shows `values/` and
   `values-en-rUS/` in sync (0 missing) and no new UNUSED entries. When the string is a
   `ztool_*` cross-process contract, diff the hook-side `FALLBACK_*` literal against the
   resource text in the same review.
3. If a setting row or feature entry was added, moved, or renamed, run
   `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.SearchIndexConsistencyTest"`.
4. If UI icons were added or screen icon imports changed, run
   `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.ui.icons.ZToolIconsContractTest"`.
5. If a preference key, Hook target package, or `ScopeKeys` entry was added or changed, run
   `.\gradlew.bat testDebugUnitTest --tests "com.qimian233.ztool.data.keys.PreferenceScopeRegistryTest"`.
6. Commit your changes.

Not automated yet (no CI gate — decided later): the KDoc line cap, the `Text("...")`
hardcoded-literal check, and the hook-fallback sync check are currently review-time
disciplines.

## Git And Workflow Rules

- Start by checking `git status --short`.
- The working tree may contain user changes. Do not revert unrelated changes.
- Keep edits scoped to the request.
- Do not commit build outputs, IDE files, Gradle caches, keystore, or unrelated untracked files.
- Completed user-requested tasks must be committed unless the user explicitly says not to commit.
- Before committing, review `git diff --check` and the staged diff.
- Use concise commit messages that describe the actual scoped change.
- If Git commit times out with GPG signature, retry it for once. If the commit still fails, commit without GPG signing.

## Common Commands

```powershell
git status --short
.\gradlew.bat assembleDebug
.\gradlew.bat assembleDev
git diff --check
git commit ...
```

## Typical Work Flow

1. User assigns a task
2. Analyze user's demand. If you receive an ambiguous demand with too little information, provide a question list for the user to submit missing information.
3. Make a plan for the task. If the plan consists of more than 10 steps or more than 10 files are estimated to be added, modified and removed, write the plan into a Markdown file under the root directory with AGENT-oriented format
4. Conduct the plan:
    - Work with files
    - Do necessary verifications noted in the Verification chapter
    - *Commit changes*
    - Mark the corresponding todo item in your list or the Markdown file written in step 3 as completed
    - Once the plan is marked as all finished, move it to `docs/archive/<plan_folder>`, for example, `docs/archive/stylus` or `docs/archive/compose_refactor`.
5. Continue until at least one of the following condition is/are satisfied. Notify the user with the current situation after encountering these situations:
    - The work is done, no todo item left unchecked.
    - Some step requires additional information and these information cannot be fetched via Internet, build cache and user input.
    - Unable to access critical tools: gradlew.bat, git, javap, javac for 3 times.
