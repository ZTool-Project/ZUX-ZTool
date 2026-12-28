# Universal Keyboard Navigation & Two-Stage Text Editing Plan

Goal: Implement cross-style hardware keyboard / D-pad navigation and two-stage text editing across `Material3Expressive`, `Miuix`, and `Bios` without regressing touch interaction.

## Stage Checklist

- [x] **Stage 1: Universal Keyboard Navigation & Two-Stage Editing Infrastructure**
  - Create `app/src/main/java/com/qimian233/ztool/ui/components/ZToolKeyboardNavigation.kt`:
    - `LocalInputModeManager` keyboard-mode detection (`isKeyboardInputMode`) and style-aware focus visibility policy (`shouldShowKeyboardFocusHighlight`, `shouldShowModernFocusRing`).
    - Zero-layout-shift inset focus border (`Modifier.ztoolExplicitFocusRing`, `Modifier.ztoolFocusIndicator`).
    - Child focus suppression (`Modifier.ztoolDisableChildFocus`) to eliminate multi-stop focus traps on composite rows.
    - Universal row-level slider stepping (`Modifier.ztoolKeyboardSliderRow`, `resolveSliderKeyStepDirection`, `computeSteppedSliderValue`).
    - Touch-first + keyboard two-stage text editing container (`ZToolTwoStageTextEditBox`, `resolveTextEditKeyDisposition`) supporting 1-tap touch focus, arrow-key browse skip, `Enter` to edit, `Esc` / single-line `Enter` / `Ctrl+Enter` to exit back to browse focus, and optional `↓` exit into search results.
    - Root bubble-up `Key.Escape` -> `OnBackPressedDispatcher` (`Modifier.ztoolEscapeToBack`) and circular menu index helper (`cycleMenuHighlightIndex`).
  - Add `app/src/test/java/com/qimian233/ztool/ui/components/ZToolKeyboardNavigationTest.kt` and verify unit tests pass.
- [x] **Stage 2: Settings Rows, Two-Stage Text Inputs, Sliders & Popup Menus (All 3 Styles)**
  - `ZToolSettings.kt`: Add keyboard focus rings + child-focus consolidation to `ZListItem`, `ZToolSelectableListItem`, `ZToolSwitchRow`, `ZToolCheckboxRow`, `ZToolCheckbox`, `ZToolPopupMenuSettingRow`, `ZToolPopupDialogField`, `ZToolMiuixPopupMenuField` (`↑↓`/`Enter`/`Esc`), and `ZToolMaterialPopupMenuField`.
  - `ZToolSettingsModel.kt`: Wire `ZToolSliderRow` onto `ztoolKeyboardSliderRow` + disable inner slider focus; wire `ZToolOutlinedTextField`, `ZToolTextInputRow`, and `ZToolArgbColorTextFieldRow` onto `ZToolTwoStageTextEditBox`.
  - `BiosSettings.kt`: Wire `BiosKeyValueRow`, `BiosColorPreviewRow`, `BiosSliderRow`, `BiosTextInputRow`, `BiosOptionDialog` (auto-focus selected item + `↑↓`/`Enter`/`Esc`), and `BiosSquareActionButton` onto the shared keyboard primitives + automatic `BiosHelpState` updates on focus.
- [x] **Stage 3: Scaffolds, Top/Bottom/Rail Navigation, Buttons, Dialogs, Feature Cards & Search**
  - `ZToolScaffold.kt` & `MainActivity.kt`: Attach `ztoolEscapeToBack()`, `focusGroup()`, and keyboard focus indicators to `BiosTopNavigationBar`, `ZToolNavigationBar`, `ZToolNavigationRail`, `FloatingBottomBar`, and BIOS `[ ESC ]` top-bar back trigger.
  - `ZToolButtons.kt` & `ZToolDialog.kt`: Add keyboard focus highlights across all button/FAB variants and `Key.Escape` dismissal on `ZToolDialog`.
  - `FeatureCardItem.kt`, `FeatureSearchBar.kt`, `ZToolSearchField.kt`: Add grid card focus highlights and two-stage search input + `↓`-into-results keyboard navigation across all 3 styles.
- [x] **Stage 4: Verification & Plan Archival**
  - Verified `.\gradlew.bat assembleDebug`, UI/navigation/contract unit tests (`ZToolKeyboardNavigationTest`, `SearchIndexConsistencyTest`, `ZToolIconsContractTest`, `PreferenceScopeRegistryTest`), and `git diff --check`.
  - Archived this plan to `docs/archive/keyboard_navigation/keyboard_navigation_plan.md`.
