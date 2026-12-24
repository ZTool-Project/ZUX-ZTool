# SystemUI Hook Internals (Clock, Long Press, Volume Slider, Live Wallpaper)

Reverse-engineering notes extracted from hook KDocs.

## `LockScreenClockColorHook`
- ZUI lock screen clock is rendered by `AnimatableClockViewWithDate`.
- `onAttachedToWindow` and a `ContentObserver` read `Settings.System` `lock_screen_clock_color` (`-1` = auto black/white), store it in `mCustomizedColor`, and call `updateColor(int)`.
- `setColors(int)` returns early when `mCustomizedColor != -1`, so replacing the argument of `updateColor(int)` resists wallpaper/theme overwrites.
- Starting from ZUXOS 1.5 (Android 16, SDK >= 36), the system natively exposes this under Settings → Wallpaper & theme style → Lock screen, so the hook is skipped on SDK >= 36.

## `ControlCenterLongPressHook`
- `QSTileViewImpl`: large tiles expose `detailIndicatorView` (opens `DetailAdapter` dialog via `performClick()`); small tiles preserve their captured original `OnLongClickListener`.
- `QSLongPressEffect`: do NOT null the field because `init$1.onClick` dereferences it unconditionally on effect-bearing tiles (WLAN / Bluetooth large tiles). Instead rewind its state machine to `IDLE` after native `DOWN` handling so the posted runnable (which bails unless `state == TIMEOUT_WAIT`) never starts the animator or trailing `qsTile.longClick()`.
- Android 17 uses the same `ToggleSeekBar` class for both brightness and volume bars, so identity is resolved from the host rather than the class.

## `VolumeSliderFidelityHook`
- `zui.widget.SeekBarNps` starts a 150 ms settle `ValueAnimator` (`a(a(x))`) on `ACTION_UP` / `ACTION_CANCEL` *before* calling `listener.onStopTrackingTouch(this)` (`ToggleSliderView$2` → `updateMusicSlider()`).
- When a volume write is dropped (e.g. `SoundDoseHelper.checkSafeMediaVolume_l`), `updateMusicSlider()` snaps the bar back, but the already-started `ValueAnimator.ofInt(getProgress(), target)` overwrites it for 150 ms. Cancelling that animator after `onTouchEvent` lets the real stream level win.

## `DesktopLiveWallpaperHook`
- Hooks `ImageWallpaper.CanvasEngine`: `onSurfaceCreated` provides the `Surface`, `drawFrameOnCanvas` suppresses static bitmap rendering, `MediaCodec` decodes straight to the `Surface` (zero-copy).
- Orientation changes arrive via `CanvasEngine`'s `DisplayListener.onDisplayChanged` (with `onConfigurationChanged` / `onSurfaceChanged` fallbacks).
- Redraw fallback: `onSurfaceRedrawNeeded` → `mLongExecutor` checks `if (!mDrawn)`. Reset `mDrawn = false` and call `drawFrameInternal()` under `mLock` synchronization to clear residual video frames.
