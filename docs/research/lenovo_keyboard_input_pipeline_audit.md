# 联想 ZUX OS 虚拟/物理键盘输入全链路魔改审计报告（对照 AOSP）

**审计基线固件**：`TB522FU_CN_OPEN_USER_Q32800.1_A17_DF_2.5.11.060_ST_261223`（Android 17 / API 37）  
**逆向审计样本**：`/system/lib64/libinputflinger.so`、`/system/lib64/libandroid_servers.so`、`/system/lib64/libinput.so`、`/vendor/bin/hw/vendor.lenovo.hardware.keyboard-service`（IDA Pro 9.2 Hex-Rays 反编译）；`/system/framework/services.jar`、`/system/framework/framework.jar`、`InputDevices.apk`（Jadx 1.5.7 反编译）；以及项目已有调研 [input_connection_system_server_proxy.md](file:///F:/GitHub/ZUX-ZTool/docs/research/input_connection_system_server_proxy.md) 与 [sogou_enter_key_behavior.md](file:///F:/GitHub/ZUX-ZTool/docs/research/sogou_enter_key_behavior.md)。

> [!IMPORTANT]
> **核心结论**：联想在从**键盘硬件扫描 -> Native InputFlinger -> SystemServer 策略拦截 -> 输入法管理与基类 -> 客户端 ViewRootImpl 分发 -> 最终 InputConnection 上屏**的**几乎每一个环节都做了深度定制（魔改）**；同时在多处挂载了 `persist.sys.lenovo.is_test_mode` 与 `Settings.Global["cts_running"]` 开关，在跑 Google CTS/GTS 时自动回退到原生 AOSP 行为以绕过兼容性测试。唯独**底层字符映射表（`.kcm` / `KeyCharacterMap`）、`InputDispatcher` 按键派发主干、以及 `BaseInputConnection` / `QwertyKeyListener` 文本写入基础类保持了纯净 AOSP**。

---

## 一、 全链路对照总览图（物理键盘 + 虚拟键盘双链路）

```mermaid
flowchart TD
    subgraph L1["Stage 1: 硬件驱动与键位扫描层"]
        HW["物理键盘 (Pogo-pin 串口 / USB / BT) 与手写笔"] --> KL["Vendor_17ef_*.kl / *.idc (联想扩展码 500-521, 654-655, 0x0c0390)"]
        HW <--> HAL["vendor.lenovo.hardware.keyboard-service (/dev/ttyHS1 & keyboard_status)"]
    end

    subgraph L2["Stage 2: Native InputFlinger 层 (libinputflinger.so / libandroid_servers.so)"]
        KL --> EH["EventHub (0x17ef 键位定位特判 / device.lenovo_type)"]
        EH --> KIM["KeyboardInputMapper (CapsLock 抑制 / BT 键盘强制类型 2 / 0x0c0390 跨 Mapper 同步 META / KbEnable 反折禁用)"]
        KIM --> IDISP["InputDispatcher (按键主干同 AOSP; 触控特判 LenovoIME 透传手指与 GameService 信任触摸)"]
    end

    subgraph L3["Stage 3: SystemServer 策略与快捷键层 (services.jar)"]
        IDISP --> PWM["PhoneWindowManager -> ZuiPhoneWindowManager -> KeyboardZuiKeyInputPolicy"]
        PWM --> KSC["KeyboardShortcutController & InputGestureManagerDelegate (默认 ESC->BACK 映射 / 20+ Win 组合键 / 反折 520-521 联动软键盘 / AI 输入按键打断)"]
        HAL <--> LKMS["LenovoKeyboardManagerService (lenovokeyboard Binder)"]
    end

    subgraph L4["Stage 4: 应用窗口分发层 (framework.jar - ViewRootImpl)"]
        KSC --> VRI_PRE["ViewRootImpl.deliverInputEvent -> ViewRootImplDelegate"]
        VRI_PRE --> PRE_IME["ViewPreImeInputStage (硬编码微信 MMEditText 跳过裸 Enter Pre-IME, 放行 Ctrl+Enter)"]
        PRE_IME --> ZTW["TextView.onKeyPreIme -> ZuiTextWatcher (微信/QQ/钉钉/微博 Ctrl+Enter BFS 搜寻并点击发送按钮)"]
        PRE_IME --> IME_STAGE["ImeInputStage (转发至当前输入法进程)"]
        IME_STAGE --> POST_IME["ViewPostImeInputStage (未消费按键落入 TextView / QwertyKeyListener - 原生 AOSP)"]
        POST_IME --> VRI_FIN["ViewRootImpl.finishInputEvent -> ZuiInputManager (每个 KeyEvent 同步 Binder 回调 zui_input_manager!)"]
    end

    subgraph L5["Stage 5: 输入法管理与虚拟键盘层 (IMMS / InputMethodService / OEM IME)"]
        IME_STAGE --> IMS["InputMethodService (OvcEditorInfoUtils 注入窗口模式 / MotoInputMethodServiceImpl 桌面悬浮栏 / ZuiNavigationBarController)"]
        IMMS["InputMethodManagerService + ZuiHandWritingService (触控笔悬停静默篡改 default_input_method 切至 HandwritingIme / motoCommitText 直通通道)"] <--> IMS
        IMS --> OEM_IME["搜狗输入法联想版 / Gboard / HandwritingIme (软硬键盘 Enter 策略与中英文标点转换均在 IME 内部完成)"]
    end

    subgraph L6["Stage 6: 最终上屏与后处理层 (IRemoteInputConnection -> TextView)"]
        OEM_IME --> RIC["RemoteInputConnectionImpl.commitText (先执行原生上屏, 再拦截 && 触发 ZuiIMMS AI 续写与 300ms 延迟删改回填)"]
        IMMS -. "motoCommitText (ReadyFor 跨端输入绕过 IME)" .-> RIC
        RIC --> BIC["BaseInputConnection / EditableInputConnection -> Editable / TextView (纯净 AOSP)"]
        BIC --> ED["Editor.sendUpdateSelection -> ZuiInputManager.updateSelection (ROW 版上报选区)"]
    end
```

---

## 二、 分阶段 AOSP vs. 联想魔改深度对照表

| 链路阶段 | AOSP 原生行为 | 联想 ZUX OS 2.5 魔改实现 | 改动等级 |
| :--- | :--- | :--- | :--- |
| **1. 硬件与键位配置**<br/>(`.kl` / `.idc` / HAL) | 标准 Linux `evdev` + `Generic.kl` / `Generic.kcm`；无私有键盘 HAL | 新增 10+ 个 `Vendor_17ef_Product_*.kl/.idc`；定义 `device.lenovo_type = touchpad`、反折键 `654/655`（映射 `520/521`）、私有功能键 `500~516`、自定义 HID `0x0c038d~0x0c039d`；新增 `vendor.lenovo.hardware.keyboard-service` 读写 `/dev/ttyHS1` 与 `soc:lenovo_kb/keyboard_status` | **重度扩展** |
| **2. Native 读取与映射**<br/>(`EventHub` / `InputReader`) | `EventHub` 统一经虚拟键盘反查扫描码；`KeyboardInputMapper` 本地翻转 CapsLock、按标准分类器识别蓝牙键盘 | `libinputflinger.so` 植入 `LgsiFeatures::enabled("ZuiKeyboard")`：① `0x17ef` 设备直接查自身 `KeyLayoutMap`；② `KbDeviceId`/`KbEnable` 支持平板键盘反折时在 Native 层屏蔽设备；③ 拦截 `KEYCODE_CAPS_LOCK (115)` 本地 Meta 翻转以支持禁用 CapsLock；④ 硬编码蓝牙名强制设为 `ALPHABETIC (2)`；⑤ 特判 `usage 0x0c0390` (`META_RIGHT`) 跨 HID 接口全局同步 `MetaState`；⑥ `UncapturedGestureConverter::dispatchLenovoVirtualKey` 触控板手势直接合成虚拟按键 | **深度魔改** |
| **3. Native 事件派发**<br/>(`InputDispatcher`) | 按焦点窗口派发 `KeyEvent`；按窗口层级与遮挡校验派发 `MotionEvent` | **`KeyEvent` 派发主干与 AOSP 一致**（仅在指针按下时加速冲刷待发按键）；触控侧硬编码 `"LenovoIME"` 窗口非触控笔事件直接穿透（`pass through non-stylus touching`）且豁免遮挡校验，硬编码 `"com.zui.game.service"` 加入全局信任触摸白名单 | **按键未改 / 触控魔改** |
| **4. 系统按键拦截与快捷键**<br/>(`IMS` / `PWM` / `ZuiInput`) | `ESC` 为 `KEYCODE_ESCAPE (111)`；系统快捷键由 AOSP `InputGestureManager` 管理 | ① **默认全局调用 `remapModifierKey(111, 4)` 将 `ESC` 强行重映射为 `BACK`**（检测到 `cts_running=1` 时偷偷改回 `111->111`）；② 替换 AOSP 系统快捷键表，接管 20+ 组 `Win+*`、`Alt+Shift`（注入 `204`）、`Ctrl+Shift`（切输入法）、长按 `Ctrl` 3 秒；③ 拦截反折键 `520/521` 动态改写 `keyboard_fold_back` 或 `show_ime_with_hard_keyboard`；④ 任意按键按下自动打断运行中的 AI 输入任务；⑤ 焦点进入 `SPECIAL_TEXT_APPS_LIST`（笔记/WPS/Word 等）切换 Native `SpecialTextAppMode`；⑥ 支持 `csdk_disabled_keycodes` 全局禁用任意键码 | **深度魔改** |
| **5. 输入法管理服务**<br/>(`IMMS` / `ZuiIMMS` / `ZuiHandWriting`) | Android 14+ 原生手写由当前 IME 自行提供 `InkWindow`；无系统级 AI 续写或跨端直通接口 | ① 开启联想随手写时屏蔽第三方 IME 原生手写，由 `ZuiHandWritingService` 在笔悬停/落笔时**静默篡改 `default_input_method` 切至隐藏的 `com.lenovo.penservice/.../HandwritingIme`**，手指触摸时再切回原输入法；② 内置 `ZuiInputMethodManagerService` 绑定 `com.zui.ai.aiservice` 处理流式 AI 写作；③ 新增 `motoCommitText` 允许 `ReadyForCore` 绕过 IME 直接向焦点客户端提交文本；④ 独立维护外接桌面屏默认输入法 `DefaultDesktopIme` | **深度魔改** |
| **6. 输入法进程基类**<br/>(`InputMethodService`) | 标准软键盘窗口显示/隐藏与 `EditorInfo` 传递 | ① `OvcEditorInfoUtils` 在 `EditorInfo.extras` 注入 `ov_ime_target_act_token`（Activity Binder）与 `ov_ime_target_win_mode`（`Freeform`/`SplitScreen`/`Fullscreen`）供定制输入法自动变阵；② 内嵌 `MotoInputMethodServiceImpl` 控制 PC/桌面模式软键盘隐藏与 60% 宽度悬浮拖拽条；③ `ZuiNavigationBarController` 在 PC 模式与手写时隐藏底栏输入法切换键 | **中度魔改** |
| **7. 客户端按键分发**<br/>(`ViewRootImpl` / `TextView`) | `ViewPreImeInputStage` -> `ImeInputStage` -> `ViewPostImeInputStage` -> `finishInputEvent` | ① **`ViewPreImeInputStage` 硬编码微信 `com.tencent.mm.ui.widget.MMEditText`**：非 `Ctrl+Enter` 的裸 `Enter (66)` 直接跳过 `dispatchKeyEventPreIme` 直送输入法；② **`TextView.onKeyPreIme` 挂载 `ZuiTextWatcher`**：对微信/QQ/钉钉/微博的 6 个特定输入框拦截 `Ctrl+Enter`，在视图树中 BFS 查找文字为“发送”的 `TextView` 并调用 `performClick()`；③ **`ViewRootImpl.finishInputEvent` 性能隐患**：每个 `KeyEvent` 结束前都会在主线程向 `zui_input_manager` 发起一次同步 Binder 调用 `processViewKeyEventBeforeFinish` | **深度魔改** |
| **8. 最终文本上屏**<br/>(`RemoteInputConnectionImpl` / `BaseInputConnection` / `.kcm`) | `RemoteInputConnectionImpl` 校验 `sessionId` 后主线程调用 `ic.commitText` 写入 `Editable` | **`BaseInputConnection`、`EditableInputConnection`、`KeyCharacterMap`（`.kcm`）与 `QwertyKeyListener` 零魔改**（无框架层全半角标点转换）；但在 **`RemoteInputConnectionImpl.commitText(CharSequence, int)`（仅限 2 参数重载）** 上屏后挂载了 `AIInput` 检测器：匹配前后 `&&`/`＆＆` 指令后调用 `IMMS.requestAITaskGenerate`，并在收到流式结果时删除指令文本、延迟 300ms（WPS 为 150ms 节流）分块调用 `ic.commitText` 回填 AI 文本 | **上屏入口钩挂 / 底层纯净** |

---

## 三、 各环节关键逆向证据与代码级细节

### 1. 硬件扫描、`.kl`/`.idc` 与 Vendor Keyboard HAL

- **私有 `.idc` 与 `.kl` 扩展**（位于 `/system/usr/keylayout/Vendor_17ef_Product_*.kl` 与 `/system/usr/idc/Vendor_17ef_Product_*.idc`）：
  - `.idc` 新增非 AOSP 属性 `device.lenovo_type = touchpad`，由 `libinputflinger.so` 中的 `EventHub::openDeviceLocked` 解析。
  - `.kl` 与 `libinput.so` / `android.view.KeyEvent` 同步新增大量联想私有键码：
    - `500` (`KEYCODE_VIRTUAL_TOGGLE` / `FULL_SCREEN`)、`501` (`LENOVO_VOLUME_MUTE`)、`502` (`TP_MUTE`)、`503` (`MIC_MUTE`)、`504` (`SPLIT_SCREEN_FOR_ZUI`)、`505` (`SUPER_CONNECT_FOR_ZUI`)、`506` (`PC_MODE_FOR_ZUI`)、`507/508` (`APP1/APP2`)、`509` (`SEARCH_FOR_ZUI`)、`510` (`SETTINGS_FOR_ZUI`)、`511` (`FN_LOCK`)、`512` (`BACK_LIGHT`)、`514` (`TP_UP_MOVE`)、`515` (`SCREEN_LOCK`)、`516` (`FN_Q`)。
    - 磁吸键盘反折状态键：Linux scancode `654` (`KEYBOARD_RESTORE` -> Android `520`)、`655` (`KEYBOARD_REVERSE` -> Android `521`)。
    - 窗口组合虚拟键：`800~803` (`KEYCODE_LANGUAGE_WITH_UP/DOWN/LEFT/RIGHT`)。
- **Vendor Keyboard HAL**（`/vendor/bin/hw/vendor.lenovo.hardware.keyboard-service` + `LenovoKeyboardManagerService`）：
  - 注册 AIDL 服务 `vendor.lenovo.hardware.keyboard.IKeyboard/default`，并在 `system_server` 侧封装为 `lenovokeyboard` (`ILenovoKeyboardService`)。
  - `setKeyboardStatus(target, value, ext)` 将状态格式化为 `"%d-%d-%d"` 写入 `/sys/devices/platform/soc/soc:lenovo_kb/keyboard_status`（控制 FnLock 指示灯、麦克风静音灯、键盘背光等级/RGB 灯效、触控板开关与休眠时间）。
  - `kb_open` / `kb_read_data` / `kb_write_data` / `kb_getfeature` 操作 `/dev/ttyHS*`（Pogo-pin 串口 MCU）或 HID 节点，供固件升级（`ZuiKeyboardUpdate` / `ZuiKeyboardUpdateOlympia`）及特性协商使用。

---

### 2. Native `InputFlinger` 层（`libinputflinger.so` & `libandroid_servers.so`）

通过无头 IDA Pro 9.2 反编译确认，`NativeInputManager` 与 `InputReader` / `KeyboardInputMapper` 存在以下非 AOSP 改动：

1. **磁吸键盘反折底层禁用 (`disableInputDeviceForKb`)**：
   - `NativeInputManager` 新增字段 `KbDeviceId` (`+464`) 与 `KbEnable` (`+468`)（可在 `dumpsys input` 头部直接看到）。
   - `InputDevice::isEnabled()` (`0x3238a4`) 在 `LgsiFeatures::enabled("ZuiKeyboard")` 为真且设备 ID 匹配 `KbDeviceId` 时，将原启用状态与 `KbEnable` 相与，无需断开硬件即可在 `InputReader` 层静默丢弃反折后的误触按键。
2. **`KeyboardInputMapper::processKey` (`0x34a254`) 的四处定制**：
   - **CapsLock 状态翻转抑制**：在 `(updated_1 != updated) & ((keyCode != 115) | !mZuiKeyboard | (capsLockedFlag == 0))` 条件中，当上层通过 `setCapsLockedState(true)` 锁定大写状态（如企业 CSDK 禁用 `115` 键）时，禁止底层自动翻转 `AMETA_CAPS_LOCK_ON`。
   - **蓝牙双模键盘类型强制修正**：AOSP `KeyboardClassifier` 在蓝牙键盘刚连接时可能将其识别为非字母键盘导致无法唤醒或切换大写灯。联想硬编码匹配设备名 `"Lenovo Wireless KB Keyboard"`（蓝牙 `bus=5`）与 `"Lenovo Multi-Device Wireless Keyboard Consumer Control"`（USB `bus=3`），按键时强制调用 `InputDevice::setKeyboardType(..., 2)` (`KEYBOARD_TYPE_ALPHABETIC`)，并在 `InputReader::toggleCapsLockState` (`0x330448`) 中为该蓝牙键盘单独开了大写灯翻转白名单。
   - **跨 HID 接口的 `Win/Meta` 修饰键同步**：联想键盘的自定义 `Win` 键通过 Consumer Control 接口上报 HID Usage `0x0c0390` (`787344`)、映射为 `KEYCODE_META_RIGHT (117)`，而字母键通过标准 Keyboard 接口上报，分属两个不同的 `KeyboardInputMapper` 实例。AOSP 默认不跨 Mapper 合并临时修饰键，联想因此在 `processKey` 中特判 `usage == 787344 && keyCode == 117`，调用 `InputReaderContext` 全局同步 `MetaState` 并改写 `scanCode = 787345`，使 `Win + 字母` 组合键能跨 HID 接口生效。
   - **唤醒专用虚拟设备过滤**：读取 `ro.vendor.config.lgsi.wakup_name`，同名设备的按键在唤醒检查后直接提前 `return`，不向上层生成 `NotifyKeyArgs`。
3. **`EventHub::getKeyCodeForKeyLocation` (`0x2fddb4`)**：
   - 特判 `vendorId == 0x17ef` (`6127`) 时直接使用物理设备自身的 `KeyLayoutMap` 反查扫描码，而非 AOSP 默认的 `Virtual` 键盘映射。
4. **触控板手势转虚拟按键 (`UncapturedGestureConverter::dispatchLenovoVirtualKey`, `0x374ba0`)**：
   - 在 Native 层直接构造相隔 `10ms` 的 `ACTION_DOWN` + `ACTION_UP` `NotifyKeyArgs`（`source = 257`, `flags = FLAG_VIRTUAL_HARD_KEY`）送入输入管道。
5. **特殊文本应用模式 (`setToSpecialTextAppMode` / `setToSpecialAppMode`)**：
   - 焦点切入 `KeyboardConstants.SPECIAL_TEXT_APPS_LIST`（便签、WPS、Word、Google Docs/Sheets、Outlook、Notein；注：源码中 Gmail 被拼错成了 `"om.google.android.gm"`）时置位 `specialTextAppModeEnabled`；焦点切入 Word 时调用 `PointerChoreographer::setToSpecialAppMode(true)`，阻止 `PointerChoreographer` 将触控板事件 `toolType` 改写为 `TOOL_TYPE_MOUSE (3)`。

---

### 3. `system_server` 输入与窗口策略层（`services.jar`）

1. **`ESC -> BACK` 默认强制重映射与 CTS 规避（`InputManagerServiceDelegate`）**：
   - AOSP 中 `InputManagerService.remapModifierKey` 仅用于修饰键重映射，`ESC (111)` 不会被改为 `BACK (4)`。
   - 联想在 `systemRunning()` 及 `clearAllKeyRemappings()` 中，只要 `Settings.System["esc_to_back"] == 0`，就自动执行 `mService.remapModifierKey(111, 4)`，把所有外接键盘的 `ESC` 在 `KeyCharacterMap::applyKeyRemapping` 阶段直接变成 `KEYCODE_BACK`。
   - 同时注册 `XtsContentObserver` 监听 `Settings.Global["cts_running"]`：一旦检测到 CTS 测试启动，立即调用 `remapModifierKey(111, 111)` 恢复原生 `ESC`，测试结束后再改回 `111 -> 4`。
2. **快捷键体系重构（`InputGestureManagerDelegate` + `KeyboardShortcutController`）**：
   - 移除 AOSP 原生 `Meta+H`、`Meta+Enter`、`Meta+Q`，注入 `300~319` 等联想自定义 `KeyGestureType`（`Win+D/P/S/A/M/W/E/I/L/1~8/方向键`、`Win+Backspace -> 注入 ESC(111)`、`Alt+Shift -> 注入 LANGUAGE_SWITCH(204)`、`Ctrl+Shift -> 轮换输入法并反射 Toast$TN 弹 TYPE_APPLICATION_OVERLAY 提示`、长按 `Ctrl` 3 秒弹快捷键面板但跳过 WPS）。
   - **韩版特判**：当 `ro.config.lgsi.countrycode` 为 `KR`/`KRMX` 时，在 `interceptKeyBeforeQueueing` 拦截右 Alt (`58`) 抬起并注入 `KEYCODE_LANGUAGE_SWITCH (204, scanCode=787345)`。
   - **QQ `Ctrl+Enter` 开关拦截**：当系统设置关闭 `keyboard_combo_ctrl_enter` 且前台包名包含 `com.tencent.mobileqq` 时，在 `interceptKeyBeforeQueueing` 直接吞掉 `Ctrl+Enter`。
   - **远程桌面沉浸模式豁免**：前台为 `com.netease.uuremote`（UU 远程）、`com.oray.sunlogin`（向日葵）、`youqu.android.todesk`（ToDesk）且处于沉浸模式时，`shouldSkipSystemKeyHandle` 放行除硬件功能键（`500~515`、亮度、`Fn`）外的所有系统组合键给远端主机。
3. **磁吸键盘反折与虚拟键盘联动（`520` / `521`）**：
   - 收到反折键 `521` (`KEYBOARD_REVERSE`) 时：若当前为定制搜狗输入法（`default_input_method` 含 `sogou.oem`），写入 `Settings.Secure["keyboard_fold_back"] = 1` 由搜狗自行弹出软键盘；若为第三方输入法，则自动把 `Settings.Secure["show_ime_with_hard_keyboard"]` 设为 `1` 并调用 `disableInputDeviceForKb(deviceId, 0)` 禁用物理键盘。展开（`520`）时逆向恢复。

---

### 4. 输入法管理、虚拟键盘基类与 OEM 输入法层

1. **手写笔静默劫持默认输入法（`IMMS` + `ZuiHandWritingService`）**：
   - 开启“随手写”（`pen_set_freewrite_on`）时，`IMMS.isStylusHandwritingAvailableAsUser` 强制对第三方输入法返回不可用，架空了 AOSP 原生 `InkWindow` 手写机制。
   - 当触控笔悬停或点击输入框（`ViewRootImpl` 上报 `setToolType(2)`）时，`ZuiHandWritingService` 将用户当前输入法备份到 `bkime`，并**静默将系统 `default_input_method` 切换为 `com.lenovo.penservice/com.lenovo.pen.handwriting.service.HandwritingIme`**；同时 `IMMS.hideLenovoIMEFromList` 将 `com.lenovo.penservice` 从输入法列表中隐藏。当手指再次触控输入框（`setToolType(1)`）时自动切回原输入法（WPS 与 Outlook 在 `noRestoreList` 中例外）。
2. **`MotoDesktopManager` 跨端输入直通通道（`IMMS.motoCommitText`）**：
   - `IMMS`、`IInputMethodClient`、`InputMethodManager` 与 `RemoteInputConnectionImpl` 新增了非 AOSP 的 `motoCommitText(int displayId, CharSequence text)` 链路，仅供 `SYSTEM_UID` / `com.motorola.mobiledesktop.core`（超级互联 / ReadyFor）调用，**完全绕过当前输入法进程**，由 `system_server` 直接把跨端键盘输入的文本投递进目标 App 的 `RemoteInputConnectionImpl`。
3. **所有输入法进程共享的 `InputMethodService` 基类改动（`framework.jar`）**：
   - **窗口模式注入（`OvcEditorInfoUtils`）**：客户端绑定输入框时向 `EditorInfo.extras` 塞入 `ov_ime_target_act_token`（Activity Binder）并在 `InputMethodService.doStartInput` / `showWindow` 中向 `WindowManager` 查询窗口模式，填入 `ov_ime_target_win_mode`（`Fullscreen` / `Freeform` / `SplitScreen` / `PIP` / `Bubble`），驱动联想定制输入法在小窗/分屏下自动切换悬浮键盘。
   - **桌面模式悬浮框（`MotoInputMethodServiceImpl`）**：在外接桌面屏模式下为输入法窗口包裹 60% 屏幕宽度的可拖拽标题栏，或在开启 `PcIme` 时强制 `onEvaluateInputViewShown` 返回 `false` 抑制软键盘弹出。
   - **导航栏输入法按钮控制（`ZuiNavigationBarController`）**：在 `zui_pc_mode == 1` 或 `handwriting_running == 1` 时清除 `IME_NAV_BUTTON_SWITCH` 标志位。
4. **预装搜狗输入法联想版（`com.sohu.inputmethod.sogou.oem`）**：
   - 详见 [sogou_enter_key_behavior.md](file:///F:/GitHub/ZUX-ZTool/docs/research/sogou_enter_key_behavior.md)：物理键盘 `Enter` 仅在无修饰键（`hasNoModifiers()`）时由搜狗拦截并根据设置决定 `performEditorAction(IME_ACTION_SEND)` 或提交 `'\n'`；带 `Ctrl`/`Shift` 的 `Enter` 搜狗直接返回 `false` 交回宿主 App。中英文模式下的全角标点转换同样在各输入法 APK 内部独立完成，框架层不做任何 ASCII -> 全角字符改写。

---

### 5. 客户端窗口分发与最终上屏层（`framework.jar`）

> [!WARNING]
> 客户端进程（所有 App）中有 **4 处隐蔽的框架级魔改**直接影响按键行为、延迟与文本上屏，开发 Xposed Hook 或排查输入问题时需重点关注：

1. **微信裸回车特判（`ViewRootImpl$ViewPreImeInputStage.processKeyEvent`）**：
   - 在 `android.view.ViewRootImpl` 第 `10186` 行硬编码：
     ```java
     if (event.getKeyCode() == 66 && focusView != null
             && focusView.toString() != null
             && focusView.toString().contains("com.tencent.mm.ui.widget.MMEditText")
             && !event.isCtrlPressed()) {
         return 0; // FORWARD: 跳过 mView.dispatchKeyEventPreIme(event)，强制先交由输入法处理!
     }
     ```
   - 目的：防止微信 `MMEditText` 在 `onKeyPreIme` 阶段抢先消费物理回车键，导致输入法处于拼音候选词（Composing）状态时按回车直接把消息发出去或丢失候选上屏。
2. **社交应用 `Ctrl+Enter` 自动点“发送”（`TextView.onKeyPreIme` -> `zui.widget.ZuiTextWatcher`）**：
   - 每个 `TextView` 构造时都会实例化 `ZuiTextWatcher`。当输入框类名精确匹配以下 6 个类之一：
     - `com.tencent.mm.ui.widget.MMEditText`（微信）
     - `com.tencent.widget.XEditTextEx` / `com.tencent.mobileqq.aio.input.edit.AIOEditText`（QQ）
     - `com.alibaba.android.dingtalkbase.widgets.views.emoji.EmojiconEditText` / `ExpandEditText`（钉钉）
     - `com.sina.weibo.view.EditBlogView`（微博）
   - 且开启了 `keyboard_combo_ctrl_enter` 时，按下 `Ctrl+Enter` 会在 `onKeyPreIme`（早于输入法！）从 `getRootView()` 开始广度优先遍历整个视图树，查找文本等于 `R.string.zui_text_watcher_send_button_text`（“发送”/“Send”）的 `TextView` 并直接调用 `performClick()`。**注意**：`ZuiTextWatcher.onKeyPreIme` 未判断 `event.getAction() == ACTION_DOWN`，因此在 `DOWN` 和 `UP` 两次回调上都会触发 `performClick()`！
3. **每个 `KeyEvent` 结束时的主线程同步 Binder IPC（`ViewRootImpl.finishInputEvent`）**：
   - `ViewRootImpl.finishInputEvent` -> `ViewRootImplDelegate.finishQueuedInputEvent` -> `ZuiInputManager.processViewKeyEventBeforeFinish(KeyEvent)`。
   - 与异步线程池处理的 `MotionEvent` 不同，`KeyEvent` 路径未做键码过滤也未走异步线程，导致**所有 App 每处理完一次按键（含 `DOWN` 与 `UP`），都会在 UI 主线程同步跨进程调用一次 `IZuiInputManager.processViewKeyEventBeforeFinish`**（`system_server` 端实际仅用于手写笔按键 `601~613` 收尾），在高频打字或 `system_server` 锁竞争时可能引入额外主线程尾延迟。
4. **上屏后的 `&&` AI 帮写拦截（`RemoteInputConnectionImpl.commitText`）**：
   - 详见 [input_connection_system_server_proxy.md](file:///F:/GitHub/ZUX-ZTool/docs/research/input_connection_system_server_proxy.md)：`BaseInputConnection`、`EditableInputConnection` 与 `QwertyKeyListener` 完全保持 AOSP 原生实现。
   - 联想唯一修改的上屏类是 `RemoteInputConnectionImpl`：
     - `checkSessionId` 留有后门（或 AOSP 内部通配符）`header.mSessionId == Integer.MIN_VALUE` 直接放行。
     - 在 **2 参数 `commitText(CharSequence, int)`**（不含 `commitTextWithTextAttribute` 与 `replaceText`）执行完 `ic.commitText(text, newCursorPosition)` **之后**，若 `LgsiFeatures.enabled("AIInput")` 为真，会调用 `ic.getTextBeforeCursor` 检查是否输入了成对的 `&&`/`＆＆` 指令；命中后向 `IMMS.requestAITaskGenerate` 发起流式生成，先调用 `deleteSurroundingText(cmd.length() + 4, 0)` 删掉刚刚上屏的指令，再以 **300ms 延迟**（WPS 为 **150ms 攒批节流**）分块回调 `ic.finishComposingText()` + `ic.commitText(chunk, 1)` 将 AI 生成结果写回屏幕。

---

## 四、 实机三大共性输入故障的逆向根因定位（全输入法通用）

基于上述全链路逆向证据（且无需依赖任何特定第三方输入法的内部实现），实机出现的三大高频共性故障均可由**联想 ZUX OS 框架/Native 魔改缺陷**与 **Android 双输入通路（`ImeInputStage -> commitText` vs. `ViewPostImeInputStage` / 软键盘 UI）及远控/投射注入协议的交互**给出完整闭环解释。

```mermaid
flowchart TD
    PEN["触控笔曾悬停或靠近输入框 (pen_set_freewrite_on=1)"] --> HIJACK["ZuiHandWritingService 静默篡改 default_input_method 为 1x1 隐藏 HandwritingIme"]

    HIJACK --> HW_KEY["物理键盘首键按下 (source=257, deviceId > 0)"]
    HW_KEY --> RACE["WindowInputEventReceiver 先调 tryToResetIme() 异步重绑 IMMS, 下一行立刻同步执行 processRawInputEvent"]
    RACE --> BUG1["故障一: 首键落入即将销毁的 HandwritingIme 或会话重绑空窗期 -> 首键被吞"]

    EXT_KB["非联想白名单 BT/USB/uhid 键盘首键按下"] --> CLASSIFY["libinputflinger KeyboardClassifier 1->2 触发 Configuration.keyboard 变更"]
    CLASSIFY --> RESET_IMS["InputMethodService.resetStateForNewConfiguration 重置会话 -> 首键被吞"]

    HIJACK --> REM_INJ["远控 / ADB 投射注入鼠标 (toolType=3) 与按键 (InputDispatcher 强制置 deviceId=-1)"]
    REM_INJ --> DEADLOCK["setToolType 仅认 toolType==1 且 onInputEvent 写死 deviceId > 0 -> restoreIme 永不触发!"]
    DEADLOCK --> BUG2_A["故障二(初态): 永久卡死在无键盘解码且无软键盘的 HandwritingIme -> 完全无法输入文本"]

    SHIFT_LOOP["主控 PC 中文输入法 + 平板中文输入法同时响应 Shift"] --> PHASE1["相位 A (PC=中文, 平板=英文): PC 本地吞键发非 ASCII INJECT_TEXT -> Virtual.kcm 返回 null 丢弃 -> 英文瘫痪"]
    PHASE1 -- "按下 Shift (双端同步翻转)" --> PHASE2["相位 B (PC=英文, 平板=中文): PC 发出 KEYCODE_A..Z -> 平板 IME.onKeyDown 拼成中文经 commitText 上屏"]
    PHASE2 -- "再按 Shift 想切英文 (双端再次同步翻转)" --> PHASE1

    AOSP_IME["AOSP LatinIME"] --> NO_HW_DECODE["LatinIME.onKeyDown 无硬件键解码器 (恒返回 false, 无法走 commitText 通道)"]
    AOSP_IME --> NO_SOFT_UI["onEvaluateInputViewShown 魔改压制 + HandwritingIme/PcIme 封锁 -> 软键盘隐藏且跳过 mInputLogic.startInput"]
    NO_HW_DECODE --> BUG3["故障三: 软硬双路径全断 -> AOSP 输入法在远控/投射下完全失能"]
    NO_SOFT_UI --> BUG3
```

---

### 1. 故障一：键盘首次按键经常被吞掉（全部输入法共性）

逆向定位出 **3 条相互独立的框架/Native 级吞键链路**，均与具体输入法无关：

1. **主因 A-1（联想“随手写”静默劫持输入法 + 首键同步派发与异步重绑竞态）**：
   - **代码证据**：`ZuiInputManagerInternal.processViewMotionEventPreDispatchOwner`（`services.jar`）-> `ZuiHandWritingService.switchToLenovoIme()` / `setToolType()`（`services.jar:381, 1152`）-> `ViewRootImpl$WindowInputEventReceiver.onInputEvent`（`framework.jar:12943-12954`）。
   - **触发机制**：在配对手写笔并开启“随手写”（`pen_set_freewrite_on=1`，出厂默认开启）的平板上，只要手写笔曾悬停过屏幕（`ACTION_HOVER_ENTER`）或靠近输入框，`ZuiHandWritingService` 就会将真实输入法备份至 `Settings.Global["bk_ime"]`，并**静默把 `Settings.Secure["default_input_method"]` 篡改为 `1×1` 透明窗口 `com.lenovo.penservice/com.lenovo.pen.handwriting.service.HandwritingIme`**。
   - **残留条件**：联想将 `HandwritingInitiator.isFingerTouchEditor(MotionEvent)` 硬编码为 `return false`（`ViewRootImpl.java:10302`），且 `ZuiHandWritingService.setToolType(int toolType, boolean shouldRestore)` **仅在 `toolType == 1` (`TOOL_TYPE_FINGER`) 时才调用 `restoreIme()`**（WPS、Outlook 等 `noRestoreList` 应用甚至手指触控也不恢复）。因此用鼠标/触控板点击输入框（`toolType = 3`）或焦点原本停留在输入框时，系统一直挂在无任何键盘解码能力的 `HandwritingIme` 上。
   - **首键被吞瞬间**：当物理键盘按下**第一颗键**（`source = 257` 且 `deviceId > 0`）时：
     ```java
     // ViewRootImpl$WindowInputEventReceiver.onInputEvent (line 12943-12954)
     if ((event instanceof KeyEvent) && event.isFromSource(257) && event.getDeviceId() > 0) {
         ...
         ViewRootImpl.this.mZuiHandWritingManager.setToolType(3, true);
         ViewRootImpl.this.mZuiHandWritingManager.tryToResetIme(); // 写回 Settings.Secure["default_input_method"]
     }
     ViewRootImpl.this.processRawInputEvent(event); // 紧接着下一行立刻同步派发该 KeyEvent!
     ```
     `tryToResetIme()` 修改 `Settings.Secure` 后，`IMMS` 是在 `system_server` 的 `ContentObserver` 线程中**异步**执行解绑 `HandwritingIme` -> 启动并重绑用户输入法 -> 重建 `IInputMethodSession` 与 `RemoteInputConnectionImpl`；而客户端在**下一行就立即同步将首个 `KeyEvent` 送入 `ImeInputStage`**。此时首键要么发给了即将被销毁的 `HandwritingIme`，要么撞上 `mCurSender` 解绑/会话失效窗口，导致**任何输入法下首键必被吞掉**。
2. **主因 A-2（非白名单外接/`uhid` 键盘：Native `KeyboardInputMapper` 首键重分类触发 `Configuration.keyboard` 变更重置会话）**：
   - **代码证据**：`libinputflinger.so` `KeyboardInputMapper::processKey` (`0x34a254`) -> `InputMethodService.onConfigurationChanged` / `resetStateForNewConfiguration()`（`framework.jar:1161-1197`）。
   - **触发机制**：Android `EventHub` 中新接入的非内置键盘初始类型为 `KEYBOARD_TYPE_NON_ALPHABETIC (1)`（对应全局 `Configuration.keyboard = KEYBOARD_NOKEYS (1)`）。联想在 `KeyboardInputMapper::processKey` 中**仅为自家两款硬编码设备名**（`"Lenovo Wireless KB Keyboard"` 与 `"Lenovo Multi-Device Wireless Keyboard Consumer Control"`）开了直设 `ALPHABETIC (2)` 的后门；**所有第三方蓝牙/USB 键盘及 `uhid` 虚拟键盘均不在白名单内**。
   - **首键被吞瞬间**：这类键盘按下**第一颗字母键**时，`KeyboardClassifier` 将其重分类为 `ALPHABETIC (2)` 并上报 `notifyInputDevicesChanged`，触发全局 `Configuration.keyboard` 从 `1` 突变为 `2 (QWERTY)`。所有输入法共享基类 `InputMethodService` 收到 `onConfigurationChanged` 后立即调用 `resetStateForNewConfiguration()`，销毁重建输入法视图并执行 `doStartInput(..., restarting=true)` 重置输入连接（未声明 `android:configChanges="keyboard|keyboardHidden"` 的宿主 Activity 更会直接重建窗口），与正在飞行的首键并发竞态，直接抹掉首键或首个拼音字符。
3. **次因 A-3（鼠标强进 TouchMode 后，首个空格/回车/Tab/方向键因退出 TouchMode 被消费）**：
   - **代码证据**：`ViewRootImpl$EarlyPostImeInputStage.processPointerEvent`（`line 10315`）与 `checkForLeavingTouchModeAndConsume`（`line 11404-11424`）。
   - **触发机制**：联想在 `EarlyPostImeInputStage` 中将鼠标点击转为触摸（`changeMouseEventToTouch`）并在每次点击/滚轮时强制 `ensureTouchMode(true)`。随后若按下的首键为未被输入法提前消费的导航或空白键（`SPACE`、`ENTER`、`TAB`、`DPAD_*`），`checkForLeavingTouchModeAndConsume` 执行 `ensureTouchMode(false)` 将焦点落回可聚焦子视图时返回 `true`（`FINISH_HANDLED`），直接吃掉该按键。

---

### 2. 故障二：远程控制或 ADB 投射时经常无法输入文本，需按多次 `Shift` 才可能利用输入法输入中文，而英文保持瘫痪

本报告核实：**底层字符映射表（`Virtual.kcm` / `Generic.kcm`）、`KeyCharacterMap`、`TextView.doKeyDown` 与 `QwertyKeyListener` 均为纯净 AOSP 零魔改**。之所以在全部输入法上呈现“初态打不出字 -> 连按多次 `Shift` 后唯独中文能利用平板输入法上屏、英文却始终瘫痪”，是由**联想手写劫持对远程事件的死锁过滤**、**联想软键盘全面抑制**以及**双端输入通道/相位非对称机制**三层叠加造成的：

1. **第一层（解释“为什么远程控制或 ADB 投射时经常完全无法输入文本”）：`ZuiHandWritingService` 对远程注入事件的永久死锁（`toolType == 1` 与 `deviceId > 0` 双重过滤缺陷）**：
   - **代码证据**：`InputDispatcher::injectInputEvent`（`libinputflinger.so` @ `0x412488`）+ `ViewRootImpl$WindowInputEventReceiver.onInputEvent`（`framework.jar:12943-12953`）+ `ZuiHandWritingService.setToolType`（`services.jar:381-403`）+ `InputMethodService$SettingsObserver.shouldShowImeWithHardKeyboard`（`framework.jar:917`）。
   - **死锁闭环**：
     - 只要投射前触控笔曾悬停过屏幕，`default_input_method` 就被静默切到了 `1×1` 隐藏的 `HandwritingIme`；且联想在 `InputMethodService$SettingsObserver.shouldShowImeWithHardKeyboard()` 第 `917` 行硬编码了 `if (pkg.contains("com.lenovo.penservice")) return true;`，令 `HandwritingIme` 始终占据显示态却不渲染任何软键盘。
     - **远程鼠标点击无法解锁**：`scrcpy`（默认 SDK 模式）、QtScrcpy、Android Studio 镜像及各类 `injectInputEvent` 远控注入点击时，事件属性为 `source = SOURCE_TOUCHSCREEN (4098)`、`toolType = TOOL_TYPE_MOUSE (3)`。`WindowInputEventReceiver` 第 `12950` 行只检查 `isFromSource(8194) || isFromSource(257)`（漏掉 `4098`），而 `EarlyPostImeInputStage` 传入 `ZuiHandWritingService.setToolType(3, false)` 后，服务端**写死只认 `toolType == 1`（真手指触控）**，绝不调用 `restoreIme()`！
     - **远程键盘按键同样无法解锁**：`InputManagerService.injectInputEvent` 调用 Native `InputDispatcher::injectInputEvent` 时传入 `policyFlags = 0x08000000`（不含无障碍标志 `0x04000000`），Native 层第 `2750` 行**强制将所有注入 `KeyEvent` 的 `deviceId` 覆写为 `-1` (`VIRTUAL_KEYBOARD`)**；而联想在 `WindowInputEventReceiver.onInputEvent` 第 `12943` 行恰恰写死了 **`event.getDeviceId() > 0`**（`-1 > 0` 恒为 `false`）！
     - **后果**：远程鼠标（`toolType=3`）与远程 SDK 键盘（`deviceId=-1`）**两条恢复通道被联想全部焊死**，`tryToResetIme()` 永不触发，系统永久卡死在既无软键盘、又不处理键盘输入的 `HandwritingIme` 上（除非本机用真实手指摸一下屏幕上报 `toolType=1`，或通过 `uhid` 设备 `deviceId > 0` / 系统快捷键 `Ctrl+Shift` 强行切走输入法）。此外，若投射走的是带 `0x1000000` 标志的虚拟显示屏（`MotoDesktopManager.isPcImeSupported`），系统 `ready_for_pc_ime_enabled` 缺省按 `1` 处理，会令客户端 `InputMethodManager.isImeSessionAvailableLocked()` 恒返回 `false`（`InputMethodManager.java:4254, 4470`），直接短路整个 `ImeInputStage`。
2. **第二层（解释“为什么需要按多次 `Shift` 才能利用平板输入法输入中文，而英文保持瘫痪”）：主控端与平板端 `Shift` 反相耦合死锁 + Android 双输入通路的非对称断裂**：
   - 在 Android 框架中，中文上屏与英文上屏走的是**两条完全不同的通路**：
     - **通路 ①（平板输入法中文态）**：`ImeInputStage` -> `InputMethodService.onKeyDown(KEYCODE_A..Z)` 在输入法进程内直接按整数键码 `29..54` 查表拼成拼音，再跨进程调用 **`InputConnection.commitText("中文", 1)`** 直写 `mServedView`（完全不依赖 `ViewPostImeInputStage`、`KeyCharacterMap.getUnicodeChar` 或屏幕软键盘）。
     - **通路 ②（平板输入法英文态 / AOSP 输入法）**：`InputMethodService.onKeyDown` 返回 `false` 放行至 `ViewPostImeInputStage` -> `TextView.onKeyDown` -> `QwertyKeyListener.onKeyDown` 调用 `event.getUnicodeChar()` 写入 ASCII，或退回点击屏幕软键盘。
   - 在远程控制 / ADB 投射下，这两条通路会遭遇以下**两类典型的共性非对称故障**：
     - **机制 B-1（ADB 投射 / `scrcpy` 默认 SDK 混合注入下的“双端 `Shift` 反相死锁”）**：
       - 在 `scrcpy` 默认模式（`--keyboard=sdk`）等投射工具中，**`Shift` 键作为原始 `KEYCODE_SHIFT_LEFT (59)` 直接注入平板，而字母键依赖主控 PC 系统的文本输入事件（`TEXTINPUT` -> `INJECT_TEXT`）**。因此每一次按 `Shift`，都会**同时翻转主控 PC 中文输入法与平板中文输入法的中英状态**！
       - 一旦双端落入**反相态**（例如投射建立时常见的 `PC=中文, 平板=英文`，或因首键被 `HandwritingIme` / `KeyboardClassifier` 吞掉一次状态切换而失步）：
         1. 在 **`(PC=中文, 平板=英文)`** 相位下：主控 PC 输入法在本地拦截 `a..z` 合成汉字后向投射端提交 `INJECT_TEXT("中文")` -> 平板端调用 `KeyCharacterMap.load(-1).getEvents("中文")`（`libinput.so` @ `0x22d07c`），因 `Virtual.kcm` 仅含 ASCII 映射直接返回 `null` 丢弃 -> **无法输入任何字符**。
         2. 按下 **`Shift`** 后：主控 PC 从中文切为**英文**（开始正常向平板发送 ASCII -> `KEYCODE_A..Z`），但**同一次 `Shift` 也被转发给平板**，把平板中文输入法从英文同步翻转成了**中文**，进入 **`(PC=英文, 平板=中文)`** 相位 -> 此时敲击字母键恰好走**通路 ①**，由平板输入法正常拼音候选并通过 `commitText` 输出中文！
         3. 当用户想打英文、**再按一次 `Shift`** 试图把平板输入法切回英文时：主控 PC 输入法又被这一下 `Shift` **同步翻转回中文**，重新退回 **`(PC=中文, 平板=英文)`** 死锁相位，PC 再次吃掉所有字母键发送非 ASCII 字符串被 `Virtual.kcm` 拒收 -> **英文永远保持瘫痪**！
         4. 之所以实操中往往需要“连按**多次** `Shift`”，是因为前几次按键常叠加了第一层 `HandwritingIme` 恢复竞态、`uhid` 首键 `Configuration` 重置、窗口焦点未激活或 `Ctrl+Shift` 组合键状态清理，只有多次按键偶然错开双端相位或跳入 `(PC=英文, 平板=中文)` 时，中文才能恢复上屏。
     - **机制 B-2（部分远控协议使用已废弃的 `ACTION_MULTIPLE` 字符事件注入英文文本）**：
       - 部分远程控制被控端对纯英文字符直接构造 `KeyEvent(ACTION_MULTIPLE, KEYCODE_UNKNOWN=0, characters="abc")` 注入，而对按键流/修饰键另行下发。本报告逆向 `KeyEvent.dispatch`（`KeyEvent.java:1226`）与 `TextView.onKeyMultiple`（`TextView.java:7047`）确认：Android 17 早已彻底移除对 `mCharacters` 字段的消费（`code == 0` 直接 `return false`），导致走**通路 ②（`PostIme`）**的英文文本被 100% 静默丢弃，唯独在输入法内部捕获按键码走**通路 ①（`InputConnection.commitText`）**的中文模式能够上屏。
3. **第三层（软键盘回退通道被联想框架同步封死）**：
   - 在 `InputMethodService.onEvaluateInputViewShown()`（`framework.jar:1428-1454`）中，联想植入了一处明显的**丢弃返回值代码缺陷**：
     ```java
     public boolean onEvaluateInputViewShown() {
         if (this.mSettingsObserver == null) { return false; }
         onEvaluateInputViewShownForMoto(true); // Bug: 返回值被直接丢弃!
         if (this.mMotoIMSI.shouldShowImeWithHardKeyboard()) {
             return true;
         }
         Configuration config = getResources().getConfiguration();
         return config.keyboard == 1 || config.hardKeyboardHidden == 2;
     }
     ```
   - `mMotoIMSI.shouldShowImeWithHardKeyboard()` 仅在检测到设备名精确等于 `"Ready For keyboard"` / `"Smart Connect keyboard"` 或 `Settings.Secure["show_ime_with_hard_keyboard"] == 1` 时才返回 `true`，而联想默认将 `show_ime_with_hard_keyboard` 置为 `0`。只要远控挂载了虚拟 HID 键盘（`uhid`/`uinput`）或平板接着键盘套（`config.keyboard == 2`），所有调用 `super.onEvaluateInputViewShown()` 的输入法软键盘都会被强行隐藏，用户连点按屏幕虚拟键盘输入英文的退路也被切断。

---

### 3. 故障三：AOSP 输入法（`LatinIME`）在远程控制或 ADB 投射时完全失能

将系统内置 `LatinIME.apk` 与上述联想框架魔改对照，AOSP 输入法的**全部三条输入路径在远控/投射场景下同时断裂**，因而表现为 100% 完全失能：

| 输入通路 | 中文输入法（搜狗 / 微信输入法 / Gboard 中文等） | 系统内置 AOSP 输入法（`com.android.inputmethod.latin.LatinIME`） | 远控 / 投射下的最终结果 |
| :--- | :--- | :--- | :--- |
| **1. `ImeInputStage` 硬件键拦截 -> `commitText` 通路** | 中文态下在 `onKeyDown` 内拦截 `KEYCODE_A..Z (29..54)`，在输入法内部完成拼音解码并调用 `InputConnection.commitText` 直写输入框 | `LatinIME.onKeyDown`（`LatinIME.java:1202-1208`）**无任何硬件按键解码器**，仅通知 `EmojiAltPhysicalKeyDetector` 后直接 `return super.onKeyDown(...)`（恒返回 `false`） | 中文输入法在 `(PC=英文, 平板=中文)` 相位下仍能打中文；**`LatinIME` 按多少次 `Shift` 都不会接管任何字母键** |
| **2. 屏幕软键盘虚拟按键 UI 通路** | 部分国内输入法在特定模式下自定义悬浮条或候选栏 | `LatinIME.onEvaluateInputViewShown()` 直接委托 `super.onEvaluateInputViewShown()`；一旦 `isImeSuppressedByHardwareKeyboard()`（`LatinIME.java:593`）为真，**不仅隐藏软键盘，还在 `onStartInputViewInternal`（`731` 行）直接跳过 `mInputLogic.startInput(...)`** | 处于 `HandwritingIme` 劫持态、虚拟 HID 键盘（`keyboard=2` 且 `show_ime_with_hard_keyboard=0`）或 `PcIme` 屏下，**`LatinIME` 软键盘完全不显示且核心输入引擎不启动** |
| **3. `ViewPostImeInputStage` 原生键值落入 `TextView` 通路** | 英文态放行至 `PostIme` 时同样受限于注入源与焦点状态 | **100% 依赖 `PostIme` 收到合法 ASCII `KeyEvent`** | 遭遇 `HandwritingIme` 焦点劫持、主控 PC 中文输入法吞键发非 ASCII `INJECT_TEXT`、或远控发废弃 `ACTION_MULTIPLE` 事件时，**`PostIme` 零输出 -> `LatinIME` 彻底失能** |

---

### 4. 针对 ZTool 模块修复与实机规避的技术切入点

基于本报告定位出的精确类与行号，后续可通过以下 Xposed Hook 或配置策略彻底根治：

1. **解除 `ZuiHandWritingService` 静默劫持死锁与首键竞态（根治故障一 & 故障二初态锁死）**：
   - **作用域 `android`（`services.jar`）**：Hook `com.zui.server.input.handwriting.ZuiHandWritingService.setToolType(int, boolean)`，当 `toolType == 3` (`TOOL_TYPE_MOUSE`) 时同样触发 `restoreIme()`；或直接提供“禁止随手写静默篡改 `default_input_method`（拦截 `switchToLenovoIme`）”功能开关。
   - **作用域全局 / 客户端（`framework.jar`）**：Hook `android.view.ViewRootImpl$WindowInputEventReceiver.onInputEvent`，移除 `event.getDeviceId() > 0` 的错误限制（放行 `deviceId == -1` 的 `VIRTUAL_KEYBOARD` 注入按键触发 `tryToResetIme()`）。
2. **修复 `InputMethodService` 软键盘显示判定（解救 AOSP `LatinIME` 与外接/虚拟键盘软键盘）**：
   - 将 `Settings.Secure["show_ime_with_hard_keyboard"]` 置为 `1`，或 Hook `android.inputmethodservice.InputMethodService.onEvaluateInputViewShown()` 修复第 `1433` 行丢弃 `onEvaluateInputViewShownForMoto` 返回值的缺陷。
3. **消除 ADB 投射双端 `Shift` 反相死锁（使用侧即刻生效方案）**：
   - 使用 `scrcpy` 等投射工具时，显式添加 `--keyboard=uhid`（或 `--raw-key-events`）改走纯内核 HID 扫描码/原始键码直传，不再经由主控 PC 的 `TEXTINPUT -> Virtual.kcm` 文本转换；或者在投射窗口激活期间将主控 PC 切至纯英文键盘布局（`ENG`），即可彻底打破双端 `Shift` 反相耦合，使英文与 AOSP `LatinIME` 恢复正常输入。

