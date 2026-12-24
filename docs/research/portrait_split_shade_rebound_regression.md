# Portrait Split Shade Pull-Down Rebound Regression (Android 17 / ZUI 18.5)

## Symptom

Enabling `PortraitSplitShadeHook` causes the portrait control center pull-down animation to regress from ZUI's spring-rebound style to the non-spring AOSP over-expansion style.

## Culprit Sub-Hook

The `Resources.getBoolean(Int)` sub-hook overriding `com.android.systemui:bool/config_use_split_notification_shade` (`0x7f0500b9`, default `false` in portrait and `true` in `sw600dp-land`) to `true`.

The other sub-hooks (`ToggleSliderView.refreshSeekBar`, `NotificationStackScrollLayout` top padding / clip path alignment, `EmptyShadeIconView` alignment, and `Resources.getInteger` for `quick_settings_num_columns` / `quick_qs_panel_max_tiles`) do not interact with the pull-down rebound pipeline.

## Consumers of `config_use_split_notification_shade` (`0x7f0500b9`)

Exhaustive DEX audit of `ZuiSystemUI.apk` (both symbol references and raw resource ID `2131034297`) shows only two direct readers:

1. `com.android.systemui.statusbar.policy.SplitShadeStateControllerImpl.shouldUseSplitNotificationShade(Resources)` (19 call sites across 11 classes):
   - `NotificationPanelViewController` (`mSplitShadeEnabled`, `mSingleSplitShadeTouchHelper.mSplitShadeEnabled`)
   - `QuickSettingsControllerImpl` (`mSplitShadeEnabled`, `QS.setInSplitShade`)
   - `NotificationsQSContainerController` (`splitShadeEnabled`)
   - `NotificationStackScrollLayout` (`mShouldUseSplitNotificationShade`, `mAmbientState.mUseSplitShade`)
   - `LargeScreenShadeInterpolatorImpl` (`inSplitShade`)
   - `LockscreenShadeTransitionController` / `AbstractLockscreenShadeTransitionController` (`useSplitShadeLegacy`, `useSplitShade`)
   - `QSPanelControllerBase`, `KeyguardMediaController`, `MediaHierarchyManager`, `SharedNotificationContainerInteractor`, `SharedNotificationContainerBinder`, `RemoteInputQuickSettingsDisabler`
2. `com.android.systemui.shade.data.repository.ShadeConfigRepository$special$$inlined$map$1` (`legacyUseSplitShade` -> `ShadeModeInteractorImpl`, `ShadeInteractorLegacyImpl`, `KeyguardInteractor`, `NotificationShadeDepthController`).

## Root Cause Mechanism

On Android 17 (ZUI 18.5), ZUI's pull-down animation is driven by `QsReboundFeature.animEnable()` (`config_enable_feature_zui_qs_rebound_animation` = `true`), `ZuiNotificationPanelViewController`, and `ZuiNotificationsQuickSettingsContainer`:

1. Once `mShadeExpandedFraction >= 0.24f`, `QuickSettingsControllerImpl.updateExpansion()` starts `mZuiPullDownMotionAnimator` (`ValueAnimator`, `0 -> totalDurationMillis`).
2. At `mZuiElapsedTimeMillis >= 180ms`, `ZuiNotificationsQuickSettingsContainer.applyZuiPullDownMotion()` starts `mZuiOverallReboundAnimation` (`SpringAnimation`, `stiffness = 200f`, `dampingRatio = 0.8f`, peak `12dp`) on:
   - `mZuiQsReboundTarget = zuiCreateReboundTarget(mQSContainer)` — `R.id.quick_settings_container` (`res/layout/qs_panel.xml` root), the exact same `View` instance as `QSImpl.mRootView`.
   - `mZuiNotificationReboundTarget = (rows.isEmpty() || zuiIsNotificationOverExpanding(mStackScroller)) ? null : zuiCreateReboundTarget(mStackScroller)` — skipped/yielded whenever `AmbientState.mOverExpansion > 0f`.
3. On every spring frame (`ZuiNotificationsQuickSettingsContainer$$ExternalSyntheticLambda1`), `zuiApplyReboundTarget()` checks:
   ```java
   Math.abs(view.getTranslationY() - zuiReboundTarget.mZuiLastTranslationY) > 1.0E-4f
   ```
   If any external code writes `mQSContainer.setTranslationY(...)`, `zuiApplyReboundTarget()` returns `null`; with both targets `null`, `zuiReleaseOverallRebound()` immediately cancels `mZuiOverallReboundAnimation`.

When `config_use_split_notification_shade` is forced `true` in portrait, two paths clobber `mQSContainer.translationY`:

1. **Primary (`NotificationPanelViewController.setOverExpansion(float)`)**:
   - Every desktop fling-open runs `flingToHeight`'s `ValueAnimator` (`mOverExpansion: 0 -> 8..40px`, `panel_overshoot_amount = 16dp`) followed by a 400ms AOSP `FAST_OUT_SLOW_IN` spring-back (`mOverExpansion -> 0`).
   - When `mSplitShadeEnabled == false` (native portrait), `setOverExpansion(f)` does not touch QS at all (`QsFrameTranslateImpl` is a no-op), so `mZuiQsReboundTarget` runs cleanly.
   - When `mSplitShadeEnabled == true`, `setOverExpansion(f)` calls `qs.setOverScrollAmount((int) f)` -> `QSImpl.mRootView.setTranslationY((int) f)` on every frame, immediately tripping the `> 1e-4f` guard and cancelling `mZuiOverallReboundAnimation`.
2. **Secondary (`QSImpl.setQsExpansion` + `NotificationPanelViewController.getMaxPanelTransitionDistance`)**:
   - In split shade, `getMaxPanelTransitionDistance()` drops from `getMaxPanelHeight()` (`~3840px`) to `mSplitShadeFullTransitionDistance` (`400dp = 1000px`), so `mExpandedFraction` crosses `0.24f` much earlier and `elapsed = 180ms` frequently fires while drag or fling updates are still calling `QSImpl.setQsExpansion(...)`.
   - When `QSImpl.mOverScrolling == false`, `QSImpl.setQsExpansion` unconditionally writes `mRootView.setTranslationY(0.0f)` on desktop, which also trips the `> 1e-4f` guard and aborts `mZuiQsReboundTarget`.

## Fix

In `PortraitSplitShadeHook` (only active when `com.android.systemui.shade.QsReboundFeature` exists and `animEnable()` is `true`, in portrait unlocked desktop shade `mBarState == 0`):

1. Suppress `QSImpl.setOverScrollAmount(int)` while inside `NotificationPanelViewController.setOverExpansion(float)` (unless resetting an already-active `mOverScrolling` back to `0`), preserving `mNotificationsScrim` and `NotificationStackScrollLayout` over-expansion while keeping `mQSContainer.translationY` untouched.
2. In `QSImpl.setQsExpansion(...)`, temporarily set `mOverScrolling = true` around `chain.proceed()` while `ZuiNotificationsQuickSettingsContainer.mZuiOverallReboundAnimation` is running (`mRunning == true`) with a non-null `mZuiQsReboundTarget`, preventing `setQsExpansion` from resetting `mRootView.translationY` mid-rebound.
