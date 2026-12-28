# Android 17 ZUXOS SystemUI Screen Recording and Screenshot Research

Reverse-engineering notes from ZUXOS SystemUI (`com.android.systemui`, `versionName 17`, `versionCode 37`, `minSdk`/`targetSdk 37`), inspected via JADX MCP on 2026-12-02.

## 1. AOSP Screen Recording Infrastructure Status

Unlike the screenshot pipeline—where AOSP helper classes such as `ScrollCaptureExecutor`, `DefaultScreenshotActionsProvider`, and `LenovoActionExecutor` are empty stubs—**AOSP screen recording infrastructure is largely intact and registered in `AndroidManifest.xml`**:

- **Legacy AOSP pipeline (`com.android.systemui.screenrecord.*`)**:
  - `RecordingController`, `ScreenRecordLegacyUxControllerImpl`, `ScreenRecordPermissionDialogDelegate`, `ScreenRecordPermissionContentManager`, `RecordingService`, `ScreenMediaRecorder`, `ScreenInternalAudioRecorder`, and `ScreenRecordingMuxer` retain full implementations.
  - `ScreenMediaRecorder.start()` even retains a Lenovo CTS/GTS resolution cap branch (`XSystemUtil.isCTSGTSTest() && ScreenRecorderUtils.isLimitCaptureScreenSize(...)`).
- **Android 17 AOSP ScreenCapture / recording pipeline (`com.android.systemui.screenrecord.service.*` + `com.android.systemui.screencapture.*`)**:
  - 233 classes under `screencapture` remain intact, including `ScreenRecordingService` (with AIDL `IScreenRecordingService` / `IScreenRecordingServiceCallback`), `ScreenRecordingServiceRepository`, `ScreenRecordingServiceInteractor`, `ScreenRecordingServiceNotificationInteractor`, `ScreenRecordingCoreStartable`, `ScreenCaptureCoreStartable` (bound into Dagger's `CoreStartable` map), `ScreenCaptureRecordFeaturesInteractor`, `SmallScreenPostRecordingActivity`, `DirectoryPickerActivity`, and `ShareScreenActivity`.
- **Stock gating (`com.android.systemui.qs.tiles.ScreenRecordTile`)**:
  - `handleClick()`, `handleUpdateState()`, and `getTileLabel()` select the AOSP path only when `XSystemUtil.isCTSGTSTest() || !mContext.getResources().getBoolean(R.bool.config_enable_feature_zui_screenrecord)`.
  - Under CTS/GTS or with the flag disabled, `ScreenCaptureRecordFeaturesInteractor.getShouldShowNewRecordingToolbar()` always evaluates to `true` (`isSmallScreenRecordingEnabled() || isLargeScreenScreencaptureEnabled()`), routing to the new Android 17 `ScreenCaptureUiInteractor` + `ScreenRecordingService` pipeline rather than legacy `RecordingService`.
  - Under normal ZUXOS, SystemUI starts `com.zui.screenrecorder.ScreenRecorderService` in the dedicated `com.zui.screenrecorder` process (`ScreenMediaRecorderFast` / `ScreenMediaRecorderOrigin` + `FloatView`).

## 2. Projecting Screen Recording Status to Live Notifications (DynamicBar)

### Current ZUI State and Control Surface

- `com.zui.screenrecorder.ScreenRecorderService` runs in process `com.zui.screenrecorder` under package `com.android.systemui`.
- In `onCreate()`, it posts only a silent low-importance foreground notification (`NotificationChannel("SCREEN_RECORDER", "name", 2)`, notification ID `10002`, `setGroupSummary(true)`), and renders all controls in floating window `FloatView` (`ZUIScreenRecordStatusbarFloatingPanel`, window type `2020`).
- Recording state is mirrored across processes via `Settings.System` key `"screenrecordstate"`:
  - `2`: floating panel ready (idle)
  - `1`: actively recording
  - `0`: stopping / saving
  - `-1`: stopped / service destroyed
- `ScreenRecordTile` in the main SystemUI process already observes `"screenrecordstate"` via `ContentObserver`.
- Recording can be stopped from the main process by sending broadcast `"control_center_stopVideoCapture"` with package `"com.android.systemui"`, handled by `com.zui.screenrecorder.policy.NotificationPanelMonitorReceiver`.

### Feasible DynamicBar Integration Pathways

See also [systemui_dynamic_bar_chips.md](systemui_dynamic_bar_chips.md) for the DynamicBar L2/L3 chip pipeline.

| Pathway | Mechanism | Advantages | Blockers / Hook Workarounds |
| --- | --- | --- | --- |
| **1. ZUXOS Customization Chip** | Push into `CustomizationChipInteractor` / `CustomizationChipRepository` and optional `DynamicBarL3Window.getOrCreateCustomizationL3(...)` (same pattern as `FlashlightChipProvider` and `ChargingChipProvider`) | Enters `ChipBundle.customization`, so it is **not** filtered out on large-screen devices; `onClick` can expand an L3 card or send `control_center_stopVideoCapture` | `CustomizationChipViewModel$chipsFlow$1` only supports `Content.Text` / `Content.IconOnly` and `AccentThemed` / `SolidBlack` styles; elapsed timer text requires periodic updates to `message` |
| **2. AOSP ScreenRecord Chip** | Drive `ScreenRecordChipViewModel` (`OngoingActivityChipModel.Active(key = "ScreenRecord")`) | Native `ColorsModel.Red`, recording icon, and auto-ticking `Content.Timer` (`Chronometer.Running`) | Requires bypassing two guards:<br>1. `OngoingActivityChipsViewModel` selects `incomingChipBundle$1` and hardcodes `Inactive(3)` for `screenRecord` whenever `ScreenCaptureRecordFeaturesInteractor.isLargeScreenScreencaptureEnabled()` (`R.bool.config_enableLargeScreenScreencapture`) is `true`;<br>2. `ScreenRecordChipInteractor` only observes AOSP `ScreenRecordRepositoryImpl` (`RecordingController`), so `"screenrecordstate"` must be mirrored into `RecordingController.updateState(true/false)` and chip click rerouted to `control_center_stopVideoCapture` |
| **3. Promoted Ongoing Notification** | Promote `ScreenRecorderService`'s foreground notification for `StatusBarNotificationChipsInteractor` / `ActiveNotificationsInteractor.promotedOngoingNotifications` | Unified notification shade + DynamicBar L2/L3 + AOD surface | `ActiveNotificationsInteractor` requires `ActiveNotificationModel.promotedContent != null` (framework `FLAG_PROMOTED_ONGOING`). `com.android.systemui`'s Manifest does **not** declare `android.permission.POST_PROMOTED_NOTIFICATIONS`, and the stock notification uses importance `2` + `setGroupSummary(true)`, so framework (`system_server`) changes would likely be required as well |

## 3. Minimum Crop Size in the Immediate Post-Screenshot Editor

- **Primary immediate editor**: Tapping the screenshot preview (`ScreenshotView.lambda$setChipIntents$22` -> `jumpEditWithMemoryBitmap()`) or editing from long screenshot (`QuickScreenshotOverlay`) opens `com.android.systemui.screenshot.AreaScreenshotView` (`R.layout.lenovo_screenshot_edit`), backed by `com.android.systemui.screenshot.edit.EditImageView`.
- **Hard drag lower bound (`168.0f` px)**:
  - In `EditImageView$MoveAdapter.onScroll(...)`:
    ```java
    float[] fArrCohesion = DrawClip$Anchor.cohesion(rectF, 1.0f);
    float[] fArrCohesion2 = DrawClip$Anchor.cohesion(rectF2, 168.0f);
    float[] fArrCohesion3 = DrawClip$Anchor.cohesion(rectF2, 0.0f);
    ```
  - `com.android.systemui.screenshot.edit.DrawClip$Anchor.cohesion(RectF, float)` returns `{left + offset, right - offset, top + offset, bottom - offset}`, clamping `DrawClipWindow.mFrame` so both width and height remain **>= `168.0f` px** in view coordinates (hardcoded literal, not backed by a `dimen` resource or `density` scaling).
  - After 1200 ms without touch (`EditImageView.run()`), `EditUtils.fitCenter()` animates the cropped region back to fill the viewport, allowing smaller crops across subsequent drags. `EditImageView.getSavedBitmap()` itself only checks `Math.round(rectF.width()) > 0 && Math.round(rectF.height()) > 0`.
- **Pinch-zoom soft damping**: `EditImage.onScale()` halves scale deltas when `Math.min(mClipFrame.width(), mClipFrame.height()) <= 500.0f` or `Math.max(...) >= 10000.0f`.
- **Other crop views in SystemUI (for disambiguation)**:
  - **Pre-capture region screenshot (`AreaClip`)**: `com.android.systemui.screenshot.areaclip.XIMGEditView.minSize`, initialized in `TakeScreenshotExecutorImpl` from `R.dimen.screen_shot_edit_drag_min_size` and enforced in `XIMGEditView.reCalculationClipSize()`.
  - **Moto legacy quick-screenshot editor fallback**: `com.motorola.android.systemui.quickscreenshot.screenshotedit.cropwindow.edge.Edge.adjustCoordinate()`, hardcoded to `width >= rect.width() / 3.0f` and `height >= rect.height() / 6.0f` (unused when `AreaScreenshotView` handles editing).
  - **AOSP `LongScreenshotActivity` crop view**: `com.android.systemui.screenshot.scroll.CropView.getAllowedValues()`, clamped by `mCropTouchMargin` (`24.0f * density`).

## 4. Deleting a Screenshot After Share Detection

### Existing Silent Deletion Primitives

SystemUI's `:screenshot` process holds media write permissions and already performs silent deletions without confirmation prompts:
- `com.android.systemui.screenshot.ImageExporter.delete(Executor, Uri)` (used by `AreaScreenshotView`).
- `com.android.systemui.screenshot.DeleteScreenshotReceiver` (`context.getContentResolver().delete(uri, null, null)`).
- `com.motorola.android.systemui.quickscreenshot.DeleteImageInBackgroundTask`.

### Share Entry Points and Detection Hooks

- **Chooser shares (floating preview + immediate editor)**:
  - Floating preview share (`ScreenshotView.lambda$setChipIntents$17`) and immediate editor share (`AreaScreenshotView.onClick(R.id.btn_confirm_share)` -> `startExport(PendingAction.SHARE)` -> `doShare(result.uri)`) both construct the chooser via `LegacyActionIntentCreator.createShare(Uri, String)` and launch it via `ActionIntentExecutor.launchIntentAsync(...)`.
  - Stock `LegacyActionIntentCreator.createShare` calls 2-argument `Intent.createChooser(intent, null)`, which provides no selection callback.
  - Hooking `createShare` to call 3-argument `Intent.createChooser(intent, null, intentSender)` with a broadcast `PendingIntent` carrying the target `Uri` fires only when the user picks a target app (`Intent.EXTRA_CHOSEN_COMPONENT`), and does not fire if the chooser is dismissed.
- **Drag-and-drop share (`ScreenshotView.startDragShare()`)**:
  - `DragShareManager$$ExternalSyntheticLambda0.onDrag()` receives `DragEvent.ACTION_DRAG_ENDED` (`action == 4`); `dragEvent.getResult() && !dragShareManager.dragCancel` indicates the drop was accepted by a target app.
- **Boundary**: Only shares initiated from SystemUI's screenshot overlay or editor are observable here; picking a screenshot later inside a gallery or third-party app does not pass through SystemUI.

### Timing Race and Implementation Notes

- **Do not delete the `MediaStore` URI immediately inside `EXTRA_CHOSEN_COMPONENT`**: that callback fires as soon as the user taps a target app icon in the chooser, before the receiving app finishes reading the `content://` stream (many apps read lazily after recipient selection).
- **Recommended mitigation (temp-file proxy)**: SystemUI already configures `FileProvider` (`context.getPackageName() + ".fileprovider"`, used by `AreaScreenshotView` for privacy mosaic AI calls) and `ActionIntentExecutor` already sets `FLAG_GRANT_READ_URI_PERMISSION`. Copying the image to `cacheDir`, sharing the `FileProvider` URI, deleting the `MediaStore` entry immediately upon `EXTRA_CHOSEN_COMPONENT`, and cleaning up `cacheDir` on a delayed/next-capture cycle keeps the gallery clean immediately without breaking target-app reads. An alternative is deferring `MediaStore` deletion via a delay or `TaskStackListener` after leaving the target app.
- **Dual-URI case in `AreaScreenshotView`**: `PendingAction.SHARE` exports a **new** JPEG URI via `ImageExporter.export()`. Both the newly exported `result.uri` and the original `AreaScreenshotView.mImageUri` (if not already deleted via `mDeleteOriginalWhenUriReady`) must be tracked if deleting after edit-and-share.
