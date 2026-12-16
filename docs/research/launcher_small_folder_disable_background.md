# ZUI Launcher: Disabling Collapsed Small Folder Background

Verified against `com.zui.launcher` (Android 17 / ZUX OS 18.6+) with JADX. Companion to `launcher_big_folder_disable_background.md`.

## 1. Who Sets the Collapsed Small Folder Background Visible

For `1x1` small folders (`spanX <= 1 && spanY <= 1`), background visibility and drawing are controlled by `FolderIcon.f32461i` (`mIconVisible`) and `PreviewBackground`:

1. **Visibility toggle (`FolderIcon.setIconVisible(boolean)` -> `FolderIcon.f32461i`)**:
   - `FolderIcon` initializes `this.f32461i = true`.
   - `Folder$r.onAnimationStart(Animator)` hides it (`mFolderIcon.setIconVisible(false)`) when opening a small folder (`!BigFolderConfig.isBigFolder(Folder.this.mInfo)`).
   - `Folder.closeComplete(boolean)` restores it (`mFolderIcon.setIconVisible(true)`) after the close animation finishes (or immediately on non-animated close), unless `this.V0` is set.
   - `QuickstepBackgroundBlurHelper.prepareToOpenFolder(Folder)` temporarily saves `iconVisible`, calls `setIconVisible(false)` while recording `DragLayer` into `workspaceBlurRenderNode`, and restores `setIconVisible(iconVisible)`.
2. **Draw entry points into `PreviewBackground.drawBackground(Canvas, View)`**:
   - `FolderIcon.dispatchDraw(Canvas)`: draws `f32460h.drawBackground(canvas, this)` when `f32461i` is `true` and `!f32460h.q()`, and also in the hotseat open branch (`container == -101 && folder.getIsOpen() && !f32460h.q()`).
   - `PreviewBackground.drawUnderItem(Canvas)`: delegated to `CellLayout.onDraw` during drag-over accept (`PreviewBackground.animateToAccept`).
   - `FolderAdaptiveIcon.e(...)`: renders `drawShadow`, `drawBackground`, and `drawBackgroundStroke` when `!BigFolderConfig.isBigFolder(...)`.
3. **Small-folder rendering inside `PreviewBackground.drawBackground(Canvas, View)`**:
   - Unlike big folders (which branch into `PreviewBackground.o` static blur and `FolderIcon.addBlurProvider` dynamic blur), small folders draw fill (`getBgColor()` / `f32543h`) and border stroke (`f32544i`, alpha `f32547l`) directly in `PreviewBackground.drawBackground(Canvas, View)`, either via `ShapeDelegate.drawShape` or via `FolderIcon.themeBitmap` and `FolderIcon.borderBitmap`.
   - Small folders also already pass the wallpaper-adaptive `int` color directly to `mFolderName.setTextColor(i10)` in `FolderIcon.setFolderNameTextColor(int)`.

## 2. Geometry Preservation Invariant

`SmallFolderDisableBackgroundHook` gates exclusively on `spanX <= 1 && spanY <= 1` and short-circuits only drawing and collapsed color/stroke getters, leaving `PreviewBackground` geometry fields (`f32550o`, `f32551p`, `f32552q`, `getClipPath()`, `u(...)`, `getSmallFolderPreBgCornerRadius()`) intact for layout, preview icon clipping, touch hit-testing, and open/close morph bounds.

## 3. Open/Close Transition & Post-Close 1-Frame Flash

| Layer | Target | Host behaviour | Hook behaviour |
|---|---|---|---|
| 1 | `PreviewBackground.drawBackground(Canvas, View)`, `drawBackgroundStroke(Canvas)` | Draws fill + stroke on `FolderIcon.dispatchDraw`, `CellLayout.onDraw`, and `FolderAdaptiveIcon.e` | Return `null` when `spanX <= 1 && spanY <= 1` |
| 2 | `PreviewBackground.getBgColor()`, `getFolderIconStokeColor()`, `getFolderIconStrokeWidth()`, `FolderAnimationManager.b(...)` / `n(...)` | `getZuiFolderAnimator` / `getZuiTbFolderAnimator` interpolate `Folder.K` (`GradientDrawable`) between collapsed icon fill/stroke and expanded folder fill/stroke | Return `Color.TRANSPARENT` / `0f` on getters; replace `ArgbEvaluator` with clamping `[0f, 1f]` evaluator and zero alpha on the collapsed endpoint (`openFill & 0x00FFFFFF`, `openStroke & 0x00FFFFFF`) |
| 3 | `Folder.updateFolderAnimBlurParams(...)`, `Launcher.updateStaticWallpaperBlurFolder(StaticBlurView, float)`, `Folder.setState(int)`, `Folder.v0(Canvas)` | On `G0() == true` (Android 17 `QuickstepBackgroundBlurHelper`), `Folder.v0(Canvas)` draws blurred wallpaper + `RenderNode` at 100% alpha with no progress fade, flashing an opaque blur square on open frame 1 and the final close frame before `closeComplete`; on `!G0()`, `Folder.L0()` sets `StaticBlurView.alpha = 1.0f` | Track animation progress alpha per `Folder` in `updateFolderAnimBlurParams`, clear on `STATE_OPEN (2)` / zero on `STATE_CLOSED (0)`, wrap `Folder.v0(Canvas)` in `Canvas.saveLayerAlpha` (skipping at `0`), and clamp `StaticBlurView.alpha` / `LauncherBlurAreaData.blurAlpha` |
