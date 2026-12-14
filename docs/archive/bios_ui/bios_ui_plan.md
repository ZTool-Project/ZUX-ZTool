# ZTool BIOS Easter Egg UI ("CMOS Setup (1998)") Plan

Target specification: `c:\Users\USER\Downloads\ZTool BIOS 彩蛋 UI 实现检查单.md`
Baseline branch: `dev` (HEAD `d54cc805`, compatible with `d601f0a7`)

## Stage Checklist

- [x] **Stage 0: Baseline Verification & Reference Screenshots**
  - Confirmed all 11 glue-layer files and signatures (`FrontendStyle`, `ZToolThemeSettings`, `ThemePreferencesRepository`, `ZToolTheme`, `ZToolTypography`, `ZToolSettingsModel`, `ZToolSettings`, `ZToolScaffold`, `ZToolDialog`, `ZToolButtons`, `ZToolSurfaces`, `ThemeSettingsContent`).
  - Installed `dev` APK on `HA2FDACM` and archived 4 baseline screenshots (long-summary switch page, dropdown page, slider page, theme settings page).
- [x] **Stage 1: FrontendStyle.Bios, Persistence Fallback & Hidden Unlock**
  - Append `FrontendStyle.Bios` (preserving existing enum order/names).
  - Harden `ThemePreferencesRepository.getEnum` + add unit test for unknown/downgrade fallback.
  - Add independent easter-egg unlock pref (`ztool_easter_egg_preferences` / `bios_style_unlocked`), hidden 7-tap version unlock on `SettingsAboutRoute`, and gated `"CMOS Setup (1998)"` option in `ThemeSettingsContent` (never shown in `FirstrunThemePage`).
- [x] **Stage 2: Theme Layer (CGA Palette, OFL Pixel Fonts & Typography)**
  - Add `BlockZone.ttf` (SIL OFL 1.1) + subsetted `Fusion Pixel 12px Monospaced (zh_hans)` (`ztool_bios_pixel_cjk.ttf`, SIL OFL 1.1) and credit both in `SettingsAcknowledgementsRoute`.
  - Add `BiosPalette.kt` (`#0000AA` blue, `#FFFFFF` white, `#FFFF55` yellow, `#AA0000` red, `#AAAAAA` light gray), `ZToolTheme` `isBiosStyle` branch (`useExpressiveMotion = false`, `useMiuixScaffold = false`, floating bar disabled), and `ZToolTypography` integer-size/3:2 line-height pixel typography + `CustomFallbackBuilder` glyph chain.
- [x] **Stage 3: BIOS Settings List Renderer (`BiosSettings.kt` & `ZToolSettingsModel.kt`)**
  - Add `BiosBorder.kt` (double-line border + `╡ Title ╞` header) and `BiosHelpBar.kt` (shared `BiosHelpState` for item summary + key legend).
  - Implement `BiosSettingItem` covering `Switch`, `Checkbox`, `Dropdown`, `Slider` (block bar + `[-]`/`[+]`), `TextInput`, `Entry`, `Action`, `ColorPreview`, and `Custom` (double-bordered inset), preserving SDK-gate enforcement and narrow-tier stacking.
  - Adapt `HighlightableSettingRow` (`SettingHighlight.kt`) to crisp red/yellow stepped blink in `Bios` mode.
- [x] **Stage 4: Framework Chrome (`ZToolScaffold.kt`, Top Bar, Nav Bar/Rail & Square FABs)**
  - `ZToolScaffold` Bios layout: `#0000AA` full-screen, unified bottom `BiosHelpBar`, square FAB slot above help bar.
  - `ZToolTopAppBar` Bios header (`[ESC]` back trigger + centered yellow title), text-only `ZToolNavigationBar` / `ZToolNavigationRail` with red highlight bar, and square double-bordered FAB / `ZToolFabPopupMenu`.
- [x] **Stage 5: Dialogs, Buttons & Surfaces (`ZToolDialog.kt`, `ZToolButtons.kt`, `ZToolSurfaces.kt`)**
  - `ZToolDialog` & `ZToolDialogSurface`: silver-gray (`#AAAAAA`) or red double-line box, high-contrast dialog `ColorScheme`, `[ OK ]` / `[ Cancel ]` square buttons, `LocalIsPlatformDialog` support.
  - `ZToolButton` / `ZToolTextButton` / `ZToolIconToggleButton` / `ZToolCheckbox`: zero-radius zero-shadow bordered square controls.
  - `ZToolPageSurface`, `ZToolCard`, `ZToolLinearProgressIndicator` (block bar), `ZToolCircularProgressIndicator` (ASCII spinner).
- [x] **Stage 6: POST Self-Test Animation & BIOS Exit Parody**
  - `BiosPostOverlay`: black-screen Award Modular BIOS v4.51PG parody with animated RAM count-up, device/LSPosed detection, tap-to-skip, `rememberSaveable` session-once guard.
  - `BiosExitConfirmDialog`: red CMOS exit confirmation (`Save & Exit Setup` / `Exit Without Saving`) in `ThemeSettingsContent` when leaving `Bios` (pure parody, no rollback).
- [x] **Stage 7: Non-Settings Pages, Search Overlay, Narrow Window & TalkBack**
  - Adapt `ZToolSearchField` & `FeatureSearchBar` (`BiosFeatureSearchBar` with rectangular `SearchOverlay` cutouts).
  - Adapt `HomeCards.kt`, `FeatureCardItem.kt`, `SettingsAboutRoute.kt`, `ThemePreviewCard.kt`, `LauncherIconPreviewCard.kt`, and `ZToolColorPickerDialog.kt` for crisp zero-radius BIOS presentation.
  - Audit emoji fallback, 360dp narrow stacking, and TalkBack semantics.
- [x] **Stage 8: On-Device ADB Verification & Archival**
  - Installed `app-dev.apk` on `HA2FDACM`, verified hidden 7-tap unlock (`ztool_easter_egg_preferences`), `FirstrunThemePage` exclusion, POST self-test overlay + memory count-up, all 9 `SettingItem` subtypes + persistence across `am force-stop`, SDK-unsupported gray-out, `FeatureSearchBar` / `SearchOverlay` + highlight jump, `360dp` narrow + tablet screenshots, compact double-bordered FABs (`03fed70f`), red CMOS exit confirmation dialog, and clean restore to `Miuix`.
  - Archived this plan to `docs/archive/bios_ui/bios_ui_plan.md`.
