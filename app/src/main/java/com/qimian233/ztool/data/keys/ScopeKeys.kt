package com.qimian233.ztool.data.keys

import androidx.annotation.StringRes
import com.qimian233.ztool.R

/** Target package metadata combining package name, restart policy, and display label. */
data class Scope(
    val packageName: String,
    val howToRestart: HowToRestart,
    @param:StringRes val labelRes: Int
)

enum class HowToRestart {
    KillAll,
    AmStop,
    Reboot
}

/** Single source of truth for hook target package names, restart policies, and labels. */
object ScopeKeys {

    private val _all = ArrayList<Scope>(24)
    private val _byPackage = LinkedHashMap<String, Scope>(24)

    private fun register(
        packageName: String,
        howToRestart: HowToRestart,
        @StringRes labelRes: Int
    ): Scope {
        require(!_byPackage.containsKey(packageName)) {
            "Duplicate Scope packageName registered: $packageName"
        }
        return Scope(packageName, howToRestart, labelRes).also {
            _all.add(it)
            _byPackage[packageName] = it
        }
    }

    val SETTINGS = register("com.android.settings", HowToRestart.AmStop, R.string.settings_app_name)
    val PERMISSION_CONTROLLER = register(
        "com.android.permissioncontroller",
        HowToRestart.AmStop,
        R.string.common_restart_scope_permission_controller_name
    )
    val ZUI_SAFE_CENTER = register("com.zui.safecenter", HowToRestart.AmStop, R.string.safe_center_app_name)
    val OTA = register("com.lenovo.ota", HowToRestart.AmStop, R.string.system_update_app_name)
    val TB_ENGINE = register("com.lenovo.tbengine", HowToRestart.KillAll, R.string.tb_engine_app_name)
    val LENOVO_SAFE_CENTER = register(
        "com.lenovo.safecenter",
        HowToRestart.AmStop,
        R.string.common_restart_scope_lenovo_safe_center_name
    )
    val DOCUMENTS_UI = register(
        "com.android.documentsui",
        HowToRestart.AmStop,
        R.string.common_restart_scope_documents_ui_name
    )
    val SYSTEM_SERVER = register("system", HowToRestart.Reboot, R.string.system_framework_app_name)
    val GAME_SERVICE = register("com.zui.game.service", HowToRestart.AmStop, R.string.game_tool_app_name)
    val PACKAGE_INSTALLER = register(
        "com.android.packageinstaller",
        HowToRestart.AmStop,
        R.string.package_installer_app_name
    )
    val SYSTEM_UI = register("com.android.systemui", HowToRestart.KillAll, R.string.system_ui_app_name)
    val WALLPAPER_SETTINGS = register(
        "com.zui.wallpapersetting",
        HowToRestart.AmStop,
        R.string.common_restart_scope_wallpaper_settings_name
    )
    val LAUNCHER = register("com.zui.launcher", HowToRestart.AmStop, R.string.launcher_app_name)
    val DESKTOP_LAUNCHER = register(
        "com.zui.desktoplauncher",
        HowToRestart.AmStop,
        R.string.common_restart_scope_desktop_launcher_name
    )
    val MOBILE_DESKTOP = register(
        "com.motorola.mobiledesktop",
        HowToRestart.AmStop,
        R.string.mobile_desktop_app_name
    )
    val ZUI_PERFORMANCE = register("com.zui.pp", HowToRestart.KillAll, R.string.zui_pp_app_name)
    val SOGOU_OEM_IME = register(
        "com.sohu.inputmethod.sogou.oem",
        HowToRestart.KillAll,
        R.string.sogou_ime_app_name
    )
    val LENOVO_DEVICE_SERVICE = register(
        "com.lenovo.lsf.device",
        HowToRestart.AmStop,
        R.string.device_service_app_name
    )
    val TAB_PUSHOUT = register(
        "com.tblenovo.tabpushout",
        HowToRestart.AmStop,
        R.string.common_restart_scope_tab_pushout_name
    )
    val FREEFORM_SIDEBAR = register(
        "com.zui.freeform.sidebar",
        HowToRestart.KillAll,
        R.string.freeform_sidebar_app_name
    )
    val ZUI_RESOLVER = register("com.zui.resolver", HowToRestart.AmStop, R.string.resolver_app_name)
    val PEN_SERVICE = register(
        "com.lenovo.penservice",
        HowToRestart.KillAll,
        R.string.common_restart_scope_pen_service_name
    )

    /** Every registered [Scope] in declaration order. */
    val all: List<Scope>
        get() = _all

    /** Looks up a registered [Scope] by [packageName], or null if unregistered. */
    fun findByPackage(packageName: String): Scope? = _byPackage[packageName]
}
