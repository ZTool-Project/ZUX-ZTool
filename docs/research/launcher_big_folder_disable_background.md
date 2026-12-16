# ZUI Launcher: Disabling Collapsed Big Folder Background

Verified against `com.zui.launcher` (Android 17 / ZUX OS 18.6+) with JADX. Companion to `launcher_big_folder_external_title.md`, `big_folder_tuning.md`, and `zui_launcher_dock_background.md`.

## 1. Geometry Preservation Invariant

Just as `DisableDockBackground` preserves `ZuiHotseat.getBgRect()` because layout and touch hit-testing depend on it, removing the collapsed big folder background **must not** zero `PreviewBackground`'s geometry fields:

- `PreviewBackground.f32550o` (`previewSize`) / `previewSizeY`
- `PreviewBackground.f32551p` (`basePreviewOffsetX`) / `f32552q` (`basePreviewOffsetY`)

Those fields are consumed by:

- `BigFolderAlignHook` (writes `bgW`, `bgH`, `offsetX`, `offsetY` in `PreviewBackground.setup` and resize transitions)
- `ClippedFolderIconLayoutRule` / `PreviewItemManager` (child icon positions and scale)
- `FolderIcon.shouldIgnoreTouchDown` (click hit-testing via `PreviewBackground.u(...)`)
- `BigFolderExternalTitleHook` (anchors external label below `offsetY + previewSizeY`)
- `FolderAnimationManager.getZuiFolderAnimator` (open/close morph bounds)

## 2. The Five Layers of the Big Folder Background

Every hook in `BigFolderDisableBackgroundHook` gates on `spanX > 1 || spanY > 1` so `1x1` small folders remain untouched.

| Layer | Target | Host behaviour | Hook behaviour |
|---|---|---|---|
| 1 | `PreviewBackground.drawBackground(Canvas, View)` | Calls `o(canvas, view)` for big folders: renders static wallpaper blur bitmap + solid/translucent fill rect (`blur_bigFolderIcon_fill_color`) | Return `null` when `spanX > 1 \|\| spanY > 1` |
| 2 | `PreviewBackground.drawBackgroundStroke(Canvas)` | Draws rounded border stroke (`f32544i`, stroke width `f32546k`) for big folders | Return `null` when `spanX > 1 \|\| spanY > 1` |
| 3 | `BlurUtils.isBigFolderIconDynamicBlurEnable()`, `BlurUtils.isBigFolderIconStaticBlurEnable()`, `FolderIcon.addBlurProvider()` | Registers collapsed `FolderIcon` as a `LauncherBlurAreaProvider` (`SurfaceControl.Transaction.setBlurRegions`, radius 400) or generates static wallpaper blur bitmaps | Return `false` for both `BlurUtils` flags and short-circuit `FolderIcon.addBlurProvider()` (dock `isDockDynamicBlurEnable()` and open-folder `isFolderDynamicBlurEnable()` remain unaffected) |
| 4 | `PreviewBackground.getBgColor()`, `getFolderIconStokeColor()`, `getFolderIconStrokeWidth()`, `Folder.updateFolderAnimBlurParams(...)`, `FolderAnimationManager` bg-color lambda | `getZuiFolderAnimator` starts open morphs from `blur_bigFolderIcon_fill_color` / icon stroke, and `Folder.updateFolderAnimBlurParams` drives `f32305e0` (`LauncherBlurAreaData`) / `StaticBlurView` alpha to `1.0f` during big-folder open/close | Return `Color.TRANSPARENT` / `0f` on `PreviewBackground` getters; in `FolderAnimationManager` lambda zero the alpha of the collapsed endpoint fill/stroke (`openFill & 0x00FFFFFF`); in `Folder.updateFolderAnimBlurParams` clamp `LauncherBlurAreaData.blurAlpha` and `StaticBlurView.alpha` to `<= progressAlpha` |
| 5 | `FolderIcon.setFolderNameTextColor(int)` | Forces `R.attr.folder_text_color` on big folders, ignoring the wallpaper-adaptive `int` color passed by `WorkspaceLayoutManager` / `FolderIcon.setTextColor` | Apply the wallpaper-adaptive color argument directly to `mFolderName` (`TextView.setTextColor`) and invalidate |

## 3. Notes on Host Names and Cooperation

- `PreviewBackground.getFolderIconStokeColor()` is spelled `Stoke` (missing `r`) in the host APK.
- `BigFolderExternalTitleHook` also hooks `FolderIcon.setFolderNameTextColor(int)` with the same wallpaper-adaptive logic; when both are enabled, either order produces the identical `TextView.setTextColor(color)` outcome.
- `LauncherBigFolderBlurGuardHook` guards `FolderIcon.updateBlurAreaData$1`; when `BlurUtils.isBigFolderIconDynamicBlurEnable()` returns `false`, that code path is naturally inactive while the guard remains safe if active.
