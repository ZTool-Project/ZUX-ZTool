# ZUI OTA, Policy, and LSF Device Hook Internals

Reverse-engineering notes extracted from hook KDocs.

## `com.zui.ota` (`BlockOtaInstallDialog`)
OTA dialog chain:
1. `InstallConfirmDialog` — positive = reboot (preserved), negative = shows `NightConfrimDialog`.
2. `NightConfrimDialog` — positive = enables night auto-install (silent reboot later), negative = dismiss + finish.
Hooking `NightConfrimDialog.show()` to dismiss immediately prevents night auto-install while preserving manual reboot.

## `com.zui.pp` (`BlockGamePolicyUpdate`, `BlockPowerPolicySync`)
- `WhatsNewBroadcastReceiver` receives `android.action.targetcomponent.performance.dataupdate` from `com.lenovo.tbengine`, pulls `gamepolicy.zip` from a `ContentProvider`, unpacks it, and overwrites `PerformanceConfig` / `GamePolicyConfig` by version number. Swallowing `onReceive` keeps built-in policies under `system/etc`.
- `PolicySyncCmp.checkPolicySync` loads cached cloud policy (`policy_sync_cmp_data`) into `mCloudPolicy` and applies it via `PolicyParser`; `syncFromCloud` pulls new versions via `XUICloudApi`. Swallowing both keeps local bundled policies; `initWhiteList` is unaffected.

## `com.lenovo.lsf.device` & `com.tblenovo.tabpushout`
- `action_report_install_list` enumerates all installed packages (including system apps) via `PackageManager` and uploads the list. Hook `PackageManager#getInstalledPackages` / `getInstalledApplications` to return empty lists in `lsf.device`; single-package `getPackageInfo` remains untouched.
- Obfuscated installer (`x.b` / `"InstallManager"`) uses `PackageInstaller.Session#commit` on API 28+ and hidden `PackageManager#installPackage` / `installByPackageInstaller` on API < 28 (via `ApplicationPackageManager`). All matching calls inside `lsf.device` are push-driven silent installs.
- `com.tblenovo.tabpushout` registers with `https://sdac.lenovo.com/DSS/api/Activation/Regist` (device IDs, Wi-Fi APs, coarse region), lifting the 3-day push deferral (`lsf_start_time`) in `lsf.device`. `UpgradeReceiver` re-arms `com.lenovo.lsf.sdac.ALARM` every 15 minutes until registration succeeds. Both entry points are non-obfuscated `BroadcastReceiver`s.
