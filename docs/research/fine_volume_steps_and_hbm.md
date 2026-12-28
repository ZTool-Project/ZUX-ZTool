# Fine Volume Steps and HBM Thermal Limit Internals

Reverse-engineering notes extracted from hook KDocs.

## `FineVolumeSteps` (`system_server`) & `FineVolumeStepsSliderHook` (`SystemUI`)
- `android.media.AudioService.VolumeStreamState` derives its index range from static `MAX_STREAM_VOLUME[stream] * 10` in its constructor and propagates it to `audioserver` via `AudioSystem.initStreamVolume()` inside `updateIndexFactors()`.
- Raising the array element before `createStreamStates()` runs covers the in-memory range, native range, `AudioManager.getStreamMaxVolume()`, and client sliders.
- Persisted `volume_music*` `Settings.System` values are rescaled once from the stock scale, guarded by a `Settings.Global` marker.
- In SystemUI, `ToggleSliderView` hardcodes `mMediaVolumeSlider.setMax(150000)` (15 steps × 10000 raw units per step) in its constructor. Surrounding conversions are step-count-agnostic:
  - `setVolumeProgress(v)` → `progress = v * 10000`
  - `getVolumeProgressReal$1()` → `level = ceil(progress / 10000)`
  - seek listener → `setStreamVolume(3, ceil(progress / 10000))`
- Re-asserting `max = getStreamMaxVolume(3) * 10000` realigns the chain.

## `DisableHbmThermalLimit` (`system_server`)
- `ZuiDisplayService` (`services.jar`) turns off HBM when the `hbm` temperature sensor (`type==SKIN`, `name=="hbm"`) reaches `quitTemperature` (checked in `setHbmBrightness` / `setHbmLux`).
- Pinning `ZuiDisplayService.pullTemperatureLocked()` to return `0` prevents the thermal reduction from triggering.
