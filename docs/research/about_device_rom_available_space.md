# About Device ROM Available Space Reflection

Findings from decompiling ZUI Settings (`com.android.settings`) via Jadx:

- `com.lenovo.settings.deviceinfo.controller.RomSizePreferenceController` extends `BasePreferenceController`, which extends `com.android.settingslib.core.AbstractPreferenceController` (declaring `protected final Context mContext`).
- `RomSizePreferenceController.getSummary()` formats the storage summary as:
  `CrrSpec.get(this.mContext).getAvailSD().toString() + "/" + getTotalMemSizeInfo()`.
- `CrrSpec.get(Context)` returns `CrrSpec_V1_7_1(context)`, whose `getAvailSD()` calls `new RomFilter().getAvailSD(this.mContext)` and wraps the result with `R.string.rom_info_avail_no_unit` (which adds the localized `"可用 "` / `"可用空间："` prefix).
- `com.lenovo.settings.deviceinfo.crr.RomFilter` provides a public no-arg constructor and `public String getAvailSD(Context context)`, returning only the formatted available space string (e.g., `"123 GB"`) without any label prefix.
- Reflecting `RomFilter.getAvailSD(Context)` directly lets both the Settings hook and the ZTool frontend preview obtain ZUI's exact formatted free-space string without re-implementing `StatFs`/`Formatter` or automatically prepending `"可用空间："`.
