# Auto-brightness offset in the SystemUI scope (Android 17 / ZUX OS)

## Evidence boundary

Verified on 2026-12-22 against the connected Android 17 ZUX OS device (`mojito`, SDK 37):
- `com.android.systemui` manifest & `dumpsys package com.android.systemui`
- `/system/framework/framework.jar` (`DisplayManager`, `BrightnessInfo`, `IDisplayManager`)
- `/system/framework/services.jar` (`DisplayManagerService`, `DisplayPowerController`,
  `DisplayBrightnessController`, `DisplayBrightnessStrategySelector`,
  `AutomaticBrightnessStrategy`, `AutomaticBrightnessController`, `BrightnessMappingStrategy`)
- `lgsi_features dump` (`ZuiAutoBrightness = enabled`, `ZuiSliderMapToBrightness = enabled`,
  `LenovoHighBrightness = enabled`)

## Feasibility comparison within `com.android.systemui`

| Candidate route | Permission in SystemUI | Verdict | Key reason |
| --- | --- | --- | --- |
| `DisplayManager.setBrightnessConfigurationForUser/Display` | Missing (`CONFIGURE_DISPLAY_BRIGHTNESS`) | Infeasible | `IDisplayManager` enforces `CONFIGURE_DISPLAY_BRIGHTNESS`; SystemUI only holds `CONTROL_DISPLAY_BRIGHTNESS`. |
| `DisplayManager.setTemporaryAutoBrightnessAdjustment(float)` | Granted (`CONTROL_DISPLAY_BRIGHTNESS`) | Broken / no-op | `AutomaticBrightnessStrategy.accommodateUserBrightnessChanges()` passes `mAutoBrightnessAdjustmentChanged` (not `mAppliedTemporaryAutoBrightnessAdjustment`) to `AutomaticBrightnessController.configure()`, so `setAutoBrightnessAdjustment()` is skipped when only temporary adjustment is set. |
| Closed-loop `DisplayListener` + `DisplayManager.setBrightness(id, B + Δ)` | Granted (`CONTROL_DISPLAY_BRIGHTNESS`) | Unreliable | `setBrightness` in auto mode calls `addUserDataPoint(lux, target)`, activating `ShortTermModel` (5 min screen-off / ±60% lux reset) and shifting the curve. `BrightnessInfo` omits `lux`, `unadjustedBrightness`, `reason`, and `isShortTermModelActive`, so reactive addition risks feedback runaway, double-ramping, and fights manual slider drags, dim, and window overrides. |
| `Settings.System.screen_auto_brightness_adj` (`[-1.0, 1.0]`) | Granted (`WRITE_SETTINGS`, `INTERACT_ACROSS_USERS`) | **Feasible (selected)** | `DisplayPowerController` observes `screen_auto_brightness_adj` directly and rebuilds `PhysicalMappingStrategy`'s spline via `b' = b^(mMaxGamma^(-adj))` (`mMaxGamma = 3.0`). |

## Verified `system_server` pipeline for `screen_auto_brightness_adj`

1. `DisplayPowerController.initialize()` registers `mSettingsObserver` on
   `Settings.System.getUriFor("screen_auto_brightness_adj")` for all users (`-1`).
2. `SettingsObserver.onChange()` -> `DisplayPowerController.handleSettingsChange()` ->
   `AutomaticBrightnessStrategy.updatePendingAutoBrightnessAdjustments()` (clamps to `[-1, 1]`)
   -> `sendUpdatePowerState()`.
3. `AutomaticBrightnessStrategy.processPendingAutoBrightnessAdjustments()` sets
   `mAutoBrightnessAdjustmentChanged = true` when `mPendingAutoBrightnessAdjustment != mAutoBrightnessAdjustment`,
   and `AutomaticBrightnessController.configure()` calls `PhysicalMappingStrategy.setAutoBrightnessAdjustment(adj)`.
4. `PhysicalMappingStrategy.getAdjustedCurve()` transforms every curve point `b_i in [0, 1]` via
   `b'_i = b_i ^ (3 ^ (-adj))` **without setting `mUserLux`**, so `ShortTermModel.clearUserDataPoints()`
   (`if (mUserLux != -1.0f)`) does **not** wipe the adjustment after screen-off timeouts.
5. Behavior across brightness ranges:
   - Near `0%` and `100%`, `0^γ = 0` and `1^γ = 1`, so the shift tapers smoothly to zero.
   - Across mid-range brightness on `mojito` (`15–2000 lux`, slider `23%–72%`), `adj = ±0.20`
     produces a nearly constant `±9%–10%` slider shift and `adj = ±0.40` produces `±16%–20%`.
   - Manual mode (`screen_brightness_mode == 0`), Doze/AOD, dim, window overrides, thermal
     clamping, and HBM remain untouched.

## ZUI-specific caveats handled by `AutoBrightnessOffsetHook`

1. **Boot equality guard (`AutomaticBrightnessStrategy.java:138`)**: on boot,
   `AutomaticBrightnessStrategy` initializes `mAutoBrightnessAdjustment` from
   `Settings.System["screen_auto_brightness_adj"]`, while `PhysicalMappingStrategy` starts at `0.0f`.
   Writing the identical persisted value causes `processPendingAutoBrightnessAdjustments()` to
   return `false`. On activation/preference update, `AutoBrightnessOffsetPolicy.computeWriteValue()`
   nudges an equal value by `±1e-4f` inside `[-1, 1]`.
2. **ZUI `NaN` / `0.05f` stall (`AutomaticBrightnessController.java:373,911-916`)**: when
   `configure()` runs with `adjustmentChanged = true`, ZUI assigns
   `mScreenAutoBrightness = lastUserSetScreenBrightness` (which is `NaN` before any slider drag)
   and calls `updateAutoBrightness(false, true)`, where `Math.abs(NaN - new) >= 0.05f` is false
   and `if (sendUpdate)` is false. `AutoBrightnessOffsetHook` schedules a 60 ms delayed
   `ContentResolver.notifyChange(Settings.System.getUriFor("zui_screen_enhance_enabled"), null)`,
   which triggers `DisplayPowerController.SettingsObserver` -> `mAutomaticBrightnessController.update()`
   (`updateAutoBrightness(true, false)`) without modifying any setting value.
3. **Coexistence with manual slider overrides**: dragging the brightness slider in auto mode calls
   `addUserDataPoint()`, writing a non-zero `screen_auto_brightness_adj`. The hook ignores non-zero
   external values (and applies a 1500 ms grace window after `BrightnessController.onChanged`),
   restoring the configured offset once `ShortTermModel` resets `screen_auto_brightness_adj` back
   to `0.0f` or auto-brightness is toggled back on.
4. **ZUI step quantization (`PhysicalMappingStrategy.java:614-635`)**: when `ZuiAutoBrightness`
   is enabled and `mUserLux == -1.0f`, `getBrightness()` snaps the spline output up to the next
   entry in the 16-level `mBrightness[]` table, so very small offsets (`±5%`) may stay on the
   same quantized step at some lux values while larger offsets step cleanly across levels.
