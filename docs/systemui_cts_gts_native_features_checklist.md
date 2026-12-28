# SystemUI isCTSGTSTest 原生功能 / 界面启用勾选清单

- 分析样本：`com.android.systemui`（`versionName="17"`、`versionCode="37"`、`compileSdkVersion="37"`）
- 目标 Getter：`com.android.systemui.utils.XSystemUtil.isCTSGTSTest()`（读取 `persist.sys.lenovo.is_test_mode`）
- 交叉引用统计：共 **37** 处调用，分布于 **25** 个调用方类（含匿名内部类与 Lambda 合成类）
- 使用说明：在 Hook 中仅针对目标调用方类（如通过栈帧类匹配或 `ThreadLocal` 门控）将 `isCTSGTSTest()` 返回值改为 `true`，可按需启用对应的原生 AOSP 功能/界面，同时避免全局返回 `true` 带来的副作用（例如截屏流程异常或录屏分辨率上限裁剪）。

## 1. 状态栏与系统事件

- [ ] **原生状态栏充电事件动画 / 提示（BatteryEvent）** — 调用方类：`com.android.systemui.statusbar.events.SystemEventCoordinator$batteryStateListener$1`（插电时触发 `SystemStatusAnimationSchedulerImpl.onStatusEvent(BatteryEvent)`）
- [ ] **状态栏电池图标原生深浅色单色着色** — 调用方类：`com.android.systemui.battery.BatteryMeterView`（浅色状态栏下应用 `dark_mode_icon_color_single_tone` 的 `SRC_IN` 滤镜，跳过 ZUI `updateTuningChangedStatus`）
- [ ] **状态栏通知图标使用原生单色自适应图标（Monochrome AdaptiveIcon）** — 调用方类：`com.android.systemui.statusbar.StatusBarIconView`（优先取 `AdaptiveIconDrawable.getMonochrome()`）
- [ ] **状态栏通知图标原生深浅色自动着色** — 调用方类：`com.android.systemui.statusbar.notification.icon.ui.viewbinder.StatusBarIconViewBinder$bindIconColors$$inlined$collectTracingEach$1`（外部类：`com.android.systemui.statusbar.notification.icon.ui.viewbinder.StatusBarIconViewBinder`；绕过灰度判断，强制按状态栏深浅色着色）
- [ ] **状态栏原生“屏幕共享到应用”状态胶囊（Share-to-App Chip）** — 调用方类：`com.android.systemui.statusbar.chips.sharetoapp.ui.viewmodel.ShareToAppChipViewModel$chip$1`（外部类：`com.android.systemui.statusbar.chips.sharetoapp.ui.viewmodel.ShareToAppChipViewModel`；绕过 `config_isSupportScreenShare` 限制）

## 2. 通知栏、通知交互与实况通知

- [x] **通知栏底部折叠栏（NotificationShelf）原生单色/着色图标**（ZTool 已接入：`NativeNotificationIcon`） — 调用方类：`com.android.systemui.statusbar.NotificationShelf`（将 `mShelfIcons.mSetIconNoColor` 设为 `false`）
- [ ] **解锁状态下允许滑动清除常驻通知（Android 14+ 原生 Ongoing 通知可滑除）** — 调用方类：`com.android.systemui.statusbar.notification.collection.NotificationEntry`（仅锁屏态保留常驻不可清除，解锁态允许滑除）
- [ ] **通知长按内联设置界面（Notification Guts）显示原生“清除”按钮（inline_dismiss）** — 调用方类：`com.android.systemui.statusbar.notification.row.NotificationInfo`（显示 `R.id.inline_dismiss`）
- [ ] **通知磁吸滑动原生连续触感反馈（MSDL Magnetic Notification Swipe Haptics）** — 调用方类：`com.android.systemui.statusbar.notification.stack.MagneticNotificationRowManagerImpl`（滑动通知时播放 `MSDLToken.DRAG_INDICATOR_CONTINUOUS` 动态振动）
- [ ] **点击状态栏实况通知胶囊弹出/收起原生 Heads-Up 悬浮通知** — 调用方类：`com.android.systemui.statusbar.notification.collection.coordinator.HeadsUpCoordinator$attach$3$1`（外部类：`com.android.systemui.statusbar.notification.collection.coordinator.HeadsUpCoordinator`；绕过 ZUI DynamicBar L3 全视图展开，走原生悬浮通知切换）

## 3. 快捷设置与控制中心磁贴

- [x] **原生 AOSP 屏幕录制快捷磁贴及录屏界面/工具栏**（ZTool 已接入：`AospScreenRecordHook`） — 调用方类：`com.android.systemui.qs.tiles.ScreenRecordTile`（共 6 处调用，切换磁贴标签、图标、状态与 Android 17 原生录屏流程）
- [ ] **原生 Android“设备控制”快捷磁贴（Device Controls Tile）** — 调用方类：`com.android.systemui.qs.tiles.DeviceControlsTile`（注意：仅 `isAvailable()` 需要返回 `true` 以在国行系统上显示磁贴；`handleClick()` 若同时返回 `true` 且未安装 `com.android.cts.devicecontrolsapp`，会强制跳转 Google Home 的 `GoogleHomePanelActivity` 而非 AOSP `ControlsActivity`，实现时需按方法隔离）
- [ ] **第三方自定义快捷磁贴（TileService）保留原生动态标签与图标** — 调用方类：`com.android.systemui.qs.external.CustomTile`（共 2 处调用；阻止 ZUI 刷新状态时用默认 `serviceInfo` 标签覆盖应用动态设置的 `Tile.setLabel()`）
- [ ] **快捷设置底部安全 / VPN 页脚使用原生图标** — 调用方类：`com.android.systemui.qs.footer.domain.interactor.FooterActionsInteractorImpl$securityButtonConfig$1$1`（外部类：`com.android.systemui.qs.footer.domain.interactor.FooterActionsInteractorImpl`；以 `ic_qs_footer_info` / `stat_sys_vpn_ic` / `stat_sys_branded_vpn` 替换 ZUI 警告图标 `qs_security_footer_warning`）

## 4. 隐私指示器与隐私弹窗

- [ ] **隐私指示器弹窗（PrivacyDialog）点击跳转到原生权限管理页面** — 调用方类：`com.android.systemui.privacy.PrivacyDialogDelegate$clickListener$1`（外部类：`com.android.systemui.privacy.PrivacyDialogDelegate`；使用 `privacyElement.navigationIntent` 替代 ZUI 安全中心 `com.zui.safecenter`）
- [ ] **强制启用原生状态栏/QS 隐私敏感权限指示器（绿点/隐私胶囊）** — 调用方类：`com.android.systemui.qs.PrivacyPermissionSensitiveSwitchObserver`（忽略 ZUI `permission_sensitivi_action_switch` 系统开关）

## 5. 截屏与截屏编辑器

- [ ] **原生 AOSP 截屏执行与预览流程** — 调用方类：`com.android.systemui.screenshot.TakeScreenshotExecutorImpl`（跳过 `handleLenovoScreenRequest` 进入 AOSP `ScreenshotController`；注意 Android 17 上部分 AOSP 截屏辅助类被裁剪为 stub，详见 `docs/research/systemui_screenrecord_and_screenshot_android17.md` 与 `docs/research/zui_cts_gts_flag.md`）
- [ ] **原生截屏编辑入口（ACTION_EDIT / config_screenshotEditor）及操作栏背景分支** — 调用方类：`com.android.systemui.screenshot.ScreenshotView`（共 2 处调用；点击预览编辑时跳过 ZUI `AreaScreenshotView`，拉起标准 `ACTION_EDIT` 编辑器）

## 6. 动态主题与莫奈取色（Monet Theme Overlay）

- [ ] **原生 AOSP Monet 动态取色主题覆盖（绕过 ZUI 开关禁用与壁纸取色 2 秒延迟）** — 调用方类：`com.android.systemui.theme.ThemeOverlayController`（含内部类 `ThemeOverlayController$1`、`ThemeOverlayController$2`、`ThemeOverlayController$3`，共 4 处调用）
- [ ] **Monet `FabricatedOverlay` 强制写入 `_light` / `_dark` 后缀颜色资源** — 调用方类：`com.android.systemui.theme.ThemeOverlayController$$ExternalSyntheticLambda6`（外部类：`com.android.systemui.theme.ThemeOverlayController`；注意 `assignColorsToOverlay(..., false)` 路径下也会附加 `_light`/`_dark` 后缀，可能影响 accent/neutral 色板，需实机确认）

## 7. 锁屏、生物识别与外接显示

- [ ] **外接副屏原生锁屏界面（KeyguardPresentation）** — 调用方类：`com.android.keyguard.KeyguardDisplayManager`（允许在非镜像/普通外接副屏上展示原生锁屏，绕过 ZUI 镜像与 AppStream 限制）
- [ ] **外接副屏锁屏使用原生窗口类型（TYPE_KEYGUARD_DIALOG / 2009）** — 调用方类：`com.android.systemui.dagger.DaggerReferenceGlobalRootComponent$ReferenceSysUIComponentImpl$SwitchingProvider$179`（外部类：`com.android.systemui.dagger.DaggerReferenceGlobalRootComponent`；用于创建 `ConnectedDisplayConstraintLayoutKeyguardPresentation`，替代 ZUI 窗口类型 `2016`；注意匿名类序号 `$179` 可能随 SystemUI 版本变化）
- [ ] **安全锁定设备（Secure Lock Device）模式下启用原生指纹监听** — 调用方类：`com.android.keyguard.KeyguardUpdateMonitor`（当 `mSecureLockDeviceListeningForBiometrics` 为真时允许指纹监听，绕过 ZUI `isFpEnable()`）
- [ ] **禁用外接显示器时 ZUI 自动投屏引导与强制镜像模式（保持外接屏原生行为）** — 调用方类：`com.android.systemui.projection.ProjectionManager`（共 2 处调用；阻止拉起 `ProjectionActivity`/`ProjectionService` 及自动写入 `mirror_built_in_display = 1`）

## 8. 非原生功能增强 / 需规避的调用点（参考）

- `com.android.systemui.screenrecord.ScreenMediaRecorder`（`start()`）：当 `isCTSGTSTest()` 为 `true` 且 `ScreenRecorderUtils.isLimitCaptureScreenSize()` 为真时，会对原生录屏施加联想 CTS/GTS 分辨率上限裁剪。启用原生录屏时**不应**对该调用方返回 `true`。
- 补充（非 `isCTSGTSTest()` 交叉引用）：`com.android.wm.shell.windowdecor.OvWindowDecorationInjector` 直接读取 `SystemProperties.getBoolean("persist.sys.lenovo.is_test_mode", false)`（隐藏自由窗口底部手势条与边框线），未经过 `XSystemUtil.isCTSGTSTest()`，故未计入上述 37 处交叉引用。
