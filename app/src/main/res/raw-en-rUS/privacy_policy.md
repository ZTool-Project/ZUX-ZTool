# ZTool Privacy Policy

Policy Version: 1.0

**Last Updated: November 30, 2026**

Welcome to ZTool (hereinafter referred to as "this module"). This module is an open-source tool licensed under Apache 2.0, built on Root permissions and the LSPosed framework to provide system customization and optimization features for Lenovo devices running ZUXOS.

We take the sensitivity of device data and system information seriously. Although this module does not include any remote analytics, telemetry, or advertising services, scenarios such as **application update checks (including third-party `ghproxy` acceleration mirrors), user-initiated external query features, and local diagnostic log exports** still involve network requests or files containing device and system diagnostic information. This Privacy Policy explains how those mechanisms work, what information is involved, and how you control them.

---

## 1. Core Privacy Principles

1.1 **No Developer-Operated Backend Servers**: The ZTool developers do not operate any backend servers to collect user data and **do not collect, upload, analyze, or sell your personal information or usage history**.

1.2 **No Analytics or Ad SDKs**: This module does not integrate any third-party analytics, behavioral tracking, automated crash reporting, or advertising SDKs.

1.3 **Local-First Processing**: Configuration storage, offline DexKit index generation, scope diagnostics, and log recording all run locally on your device. Network requests are only made in the specific scenarios described in Section 2, and diagnostic logs are only exported to a local location chosen by you when you manually initiate an export.

---

## 2. Network Communications and Third-Party Services

### 2.1 Application Update Checks

- **Trigger and Default Behavior**: Automatic update checks are enabled by default and run when the app starts (or when you manually check for updates). You can disable automatic update checks at any time during first-run setup or in Settings.
- **Request Details and Endpoint**: Update checks send an HTTPS GET request to the open-source repository's releases Atom feed at `https://github.com/ZTool-Project/ZUX-ZTool/releases.atom`, with `User-Agent: ZTool-UpdateCheck` and a cache-busting timestamp parameter `?_t=<timestamp>`.
- **Information Involved**: This module does not include your device serial number, IMEI, account credentials, installed app list, or module configuration in update check requests. As with any standard HTTPS request, the destination server (GitHub, Inc.) observes standard network metadata such as your IP address, request timestamp, `User-Agent`, and requested URL, subject to GitHub's privacy policy.
- **Opening Releases**: When you choose to view or download an update, this module delegates to your device's external browser to open the GitHub Releases page; subsequent browsing and downloads are handled by your browser and the target site.

### 2.2 Third-Party `ghproxy` Acceleration Mirrors

To improve reachability in network environments where direct access to GitHub is unreliable, this module supports third-party open-source GitHub proxy services (currently `gh-proxy.com` and `gh-proxy.cc`) to fetch the `releases.atom` feed above.

- **Operating Modes (Including Automatic Fallback)**:
  - When "Use ghproxy for update checks" is enabled (pre-recommended during first-run setup when the app language is Chinese, and toggleable in Settings), this module tries the `ghproxy` mirrors **first** and falls back to direct GitHub access if the mirrors are unreachable.
  - When this option is disabled, this module tries direct GitHub access **first**; **however, if direct requests fail, it automatically falls back to the `ghproxy` mirrors** to keep update checks available.
- **Third-Party Proxy Privacy Notice**: `ghproxy` mirrors are operated by independent third parties, not by the ZTool developers. Whenever a request passes through a `ghproxy` mirror, the proxy operator can observe your IP address, request timestamp, `User-Agent`, and the target GitHub URL under its own privacy and logging policies.
- **Opting Out Completely**: If you do not want the app to initiate any automatic update requests (either directly to GitHub or through `ghproxy`), turn off "Automatic update checks".

### 2.3 Other User-Initiated Network Features

Apart from update checks, the following network-capable features **never run automatically in the background** and only send requests when you explicitly enable them or trigger an action:

- **Lock Screen Auto Owner Info (Quote / Custom API)**: Disabled by default. Only when you enable this feature or tap the API test action does ZTool or the hooked SystemUI module send an HTTP GET request to the default quote endpoint (`https://api.xygeng.cn/one`) or a URL you configured (`User-Agent: ZTool/1.0` or `ZTool-OwnerInfo/2.0`), which exposes standard request metadata such as your IP address and request timestamp to that server.
- **PC Flash Firmware Lookup (9008 Recovery Firmware)**: Runs only when you explicitly trigger a lookup on that screen. It reads via Root or accepts a manually entered device serial number (SN / GSN) and queries Lenovo's server (`https://ptstpd.lenovo.com.cn`) to retrieve the MTM model code and flash firmware package details.
- **OTA Changelog Recovery**: Runs only when you explicitly tap to query or import an online changelog from the server. It reads the device serial number / GSN (`deviceid`), Lenovo LSF identifier (`pid`), OTA model, current firmware version, RAM capacity, country code, and language, queries Lenovo's update server (`https://ota.lenovo.com`), and downloads associated changelog image archives if applicable.
- **External Links**: Tapping links to the GitHub repository, GitHub Issues, CoolApk profiles, or open-source dependencies in the About or Acknowledgements screens launches your external browser via a standard system Intent.

---

## 3. Diagnostic Log Collection and Export

### 3.1 Local Logging and Storage

- **App Runtime Logs (`Log/app/`)**: The built-in foreground log collector (`LogCollectorService`) runs `logcat --pid=<ZTool PID>` to record only ZTool's own process output in app-private storage. App logs are automatically purged when their total size exceeds 10 MB.
- **LSPosed and System Log Sync**: When you trigger "Export logs", if Root access is available, this module attempts to copy LSPosed framework logs from `/data/adb/lspd/log` into app-private storage (`Log/lsposed/`) and captures a system logcat snapshot into `Log/logcat/` (retaining up to the 3 most recent dumps locally).
- **Never Uploaded Automatically**: All log files remain strictly on your device. This module has **no automatic log upload mechanism**.

### 3.2 Contents of Exported Diagnostic Archives (`ZTool_Logs_*.zip`)

When you manually tap "Export logs" in Settings and choose a destination via Android's Storage Access Framework (SAF), this module creates a local `.zip` archive that may contain four categories of data:

1. **System Diagnostic Brief (`system_brief.txt`)**:
   - Generation timestamp, device model, Android version, kernel version, build number (`Build.DISPLAY`), ROM region (such as PRC/ROW), and device uptime;
   - Root provider (such as Magisk / KernelSU / APatch), Xposed/LSPosed framework name, version, and API version;
   - Installed ZTool version name, version code, and build Git commit hash;
   - LSPosed scope diagnostics (Xposed service connection status, declared scope package list, active vs. missing scope packages, extra scope packages, dismissed prompt packages), installed version strings of scoped apps, installed package counts, and locally detected ZUI component package names.
2. **ZTool App Logs (`app/`)**: Runtime debug logs from the ZTool app process (if you previously used features such as firmware lookup, debug output such as query parameters including device SN may appear in these logs).
3. **LSPosed Framework Logs (`lsposed/`)**: Framework and module injection logs copied from `/data/adb/lspd/log`, which may include target app package names and hook execution records.
4. **System-Wide Logcat Snapshots (`logcat/`)**: When Root is available, dumps captured via `logcat -d -b all -v threadtime` across system ring buffers (`main`, `system`, `crash`, `events`, etc.). **Important Notice: System-wide logcat buffers are written by Android and all running apps on your device, and may inadvertently contain sensitive third-party or system information such as package names, window or Intent details, URLs, notification text, account details, or device identifiers.**

### 3.3 Privacy Review Before Sharing Logs

Exporting writes strictly to the local file URI you selected. **Before sending an exported `.zip` archive to developers or posting it on public or semi-public channels such as GitHub Issues or community chat groups, inspect the archive contents—especially `logcat/` dumps, `app/` logs, and `system_brief.txt`—and remove or redact any sensitive details you do not wish to share.**

---

## 4. Local Storage, Configuration Backup, and Permissions

### 4.1 Local Persistence and Backups

- **Settings and Indexes**: Module toggles and preferences are stored locally in `SharedPreferences` and synced to LSPosed `RemotePreferences` for hook modules to read. Theme preferences and offline DexKit indexes (`<package>.json`) are also kept exclusively in app-private storage.
- **Manual Configuration Backup**: You can manually export module and theme settings from Settings into a local JSON file (`ZTool_Config_Backup_*.json`) via SAF. This file is written only to the local location you pick and is never uploaded.
- **Excluded Local State**: First-run agreement/page acknowledgements, ZUI component scan caches, and resolver observation records live in `noBackupFilesDir` and are excluded from in-app configuration exports. The app manifest sets `android:allowBackup="true"` for standard Android local/device migration backup compatibility.

### 4.2 System Permissions and Privileged Capabilities

To provide its features locally, this module uses the following capabilities or requests the following permissions, all processed **on-device only**:

- **Root Access and LSPosed Framework**: Used to read system properties and diagnostics, sync LSPosed logs, capture system logcat snapshots, read/write system settings, and apply hooks to target scopes.
- **Network Access (`INTERNET`)**: Used for update checks (including `ghproxy`), optional lock-screen quote requests, and user-initiated Lenovo firmware or OTA changelog queries.
- **Installed Apps and Usage Stats (`QUERY_ALL_PACKAGES`, `PACKAGE_USAGE_STATS`)**: Used locally to check whether scoped target apps are installed, read their versions for offline DexKit indexing, detect ZUI components, and support freeform window/app rules.
- **System Logs (`READ_LOGS`)**: Used for local diagnostic log collection and export.
- **Overlays, Notifications, and Foreground Services (`SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `RECEIVE_BOOT_COMPLETED`)**: Used locally to display the edge bubble overlay, run the foreground log collector, and restore active services after boot when enabled.
- **Other Local Permissions (`KILL_BACKGROUND_PROCESSES`, `zui.permission.ACCESS_THEME_MANAGER`, and legacy storage permissions on Android 12 and below)**: Used solely to restart scoped processes locally, inspect system theme state, and support legacy storage access.

---

## 5. Your Controls and Data Deletion

You remain in full control of all data handled by this module:

- **Disable Updates or Proxy**: You can turn off "Automatic update checks" or change the "Use ghproxy for update checks" toggle at any time in Settings.
- **Clear Local Logs**: You can delete all stored `app/`, `lsposed/`, and `logcat/` logs inside app-private storage at any time from Settings.
- **Remove Exported Files**: `ZTool_Logs_*.zip` and `ZTool_Config_Backup_*.json` files exported via SAF to shared storage persist independently of the app; you can delete them anytime using your system file manager.
- **Erase All Local App Data**: Clearing app data in Android system settings or uninstalling ZTool deletes all local preferences, offline indexes, and unexported logs from app-private storage.

---

## 6. Open-Source Transparency and Official Distribution

6.1 This module is open-source software licensed under the **Apache 2.0 License**, with full source code published on [GitHub](https://github.com/ZTool-Project/ZUX-ZTool) so anyone can audit its network requests, log handling, and permission usage.

6.2 This Privacy Policy applies only to official builds distributed via the official [GitHub Releases page](https://github.com/ZTool-Project/ZUX-ZTool/releases). Third-party repackaged or modified builds may contain unauthorized data-collection or upload behavior, for which the developers accept no responsibility.

---

## 7. Minors

If you are under 18 years of age, please read this Privacy Policy with your legal guardian and use this module—and handle exported diagnostic files that may contain device information—under your guardian's consent and guidance.

---

## 8. Changes to This Policy

If there are material changes to how this module communicates over the network, structures exported diagnostic logs, or uses permissions, we will update this Privacy Policy with a new version number and "Last Updated" date in official releases and the repository.

---

## 9. Contact

If you have any questions, suggestions, or privacy concerns regarding this Privacy Policy or this module's data handling, please contact the developers via [GitHub Issues](https://github.com/ZTool-Project/ZUX-ZTool/issues).
