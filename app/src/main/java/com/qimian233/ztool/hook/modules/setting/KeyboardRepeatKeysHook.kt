package com.qimian233.ztool.hook.modules.setting

import android.annotation.SuppressLint
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Exposes `KeyboardRepeatKeysController` as available in Settings. */
@SuppressLint("PrivateApi")
class KeyboardRepeatKeysHook :
    AppHookModule(PreferenceKeys.SETTINGS_KEYBOARD_REPEAT_KEYS, ScopeKeys.SETTINGS) {

    override fun handleLoadPackage(param: PackageLoadedParam) {
        try {
            val controllerClass = param.defaultClassLoader.loadClass(
                "com.android.settings.inputmethod.KeyboardRepeatKeysController"
            )
            val getAvailabilityMethod = findMethod(controllerClass, "getAvailabilityStatus")
            // BasePreferenceController.AVAILABLE = 0 (replaces Lenovo's hardcoded UNSUPPORTED_ON_DEVICE = 3).
            hookWithId(getAvailabilityMethod, "settings_keyboard_repeat_keys_available") { 0 }
            logger.info("Hooked KeyboardRepeatKeysController.getAvailabilityStatus -> AVAILABLE (0)")
        } catch (t: Throwable) {
            logger.error("Failed to hook KeyboardRepeatKeysController.getAvailabilityStatus", t)
        }
    }
}
