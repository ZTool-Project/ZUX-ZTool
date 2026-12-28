# About Device RAM & Expansion Reflection

Findings from decompiling ZUI Settings (`com.android.settings`) via Jadx:

- `com.lenovo.settings.deviceinfo.controller.RamSizePreferenceController` extends `BasePreferenceController` (which inherits `protected final Context mContext` from `AbstractPreferenceController`).
- `RamSizePreferenceController.getSummary()` reads:
  - `persist.sys.zram_wb_list` (`MemoryExpandFragment.PROPERTY_MEMORY_EXPANSION_LIST`)
  - `persist.sys.zram_wb_enabled` (`MemoryExpandFragment.PROPERTY_MEMORY_EXPANSION_ENABLED`, `"true"` when active)
  - `persist.sys.zram_wb_size` (`MemoryExpandFragment.PROPERTY_MEMORY_EXPANSION_SIZE`, default `"0"`, values like `"4G"`, `"8G"`)
- When both `zram_wb_list` is non-empty and `zram_wb_enabled == "true"`, it formats the summary via:
  `mContext.getString(R.string.memory_expansion_ram_summary, baseRam, rawSize.replace("G", "") + " " + mContext.getString(R.string.gigabyteShort))`
  Otherwise it returns `baseRam` directly without the expansion suffix.
- Live exact memory values (`${available}`, `${used}`, `${total}`) read `ActivityManager.getMemoryInfo(MemoryInfo)` using `MemoryInfo.totalMem` and `MemoryInfo.availMem`, dividing by `1073741824.0` (`%.1f GB`), matching `RecentTaskMemoryViewHook` prior to `guessRamSize`.
