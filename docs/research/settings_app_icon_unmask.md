# Settings App Icon Unmask Pipeline

Reverse-engineering notes migrated from `SettingsAppIconUnmaskHook.kt`.

## Host Pipeline

In `com.android.settings`, the app list icon pipeline routes through
`com.android.settingslib.Utils#getBadgedIcon(Context, ApplicationInfo)`, whose Launcher3
icon factory flattens icons into `com.android.launcher3.icons.FastBitmapDrawable`
(applying shape mask and `IconNormalizer` scaling), cropping third-party icon-pack
content a second time.

## Hook Behavior & Known Limitation

- After-hook on `settingslib.Utils#getBadgedIcon(Context, ApplicationInfo)`: when the
  returned drawable is a `FastBitmapDrawable`, replaces it with the target package's raw
  resource icon loaded directly via `PackageManager.getResourcesForApplication(info)` and
  `info.icon`, keeping the original drawable when the raw resource is absent. Results are
  cached per `packageName#uid`.
- Pages calling the `com.android.settings.Utils#getBadgedIcon` overload (such as the App
  Info header) are not covered by this hook.
