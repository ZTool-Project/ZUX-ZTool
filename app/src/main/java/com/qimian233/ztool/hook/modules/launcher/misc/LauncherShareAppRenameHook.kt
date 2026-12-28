package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Renames shared launcher app packages to `<appName>_<versionName>.<ext>` via FileProvider. */
@SuppressLint("PrivateApi")
class LauncherShareAppRenameHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_SHARE_APP_RENAME.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun isEnabled(): Boolean {
        if (!super.isEnabled()) {
            return false
        }
        return try {
            remotePreferences.getBoolean(
                PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT.name,
                PreferenceKeys.LAUNCHER_SHARE_APP_SHORTCUT.default
            )
        } catch (_: Throwable) {
            false
        }
    }

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        LauncherShareVirtualProvider.ensureInstalled(
            param.defaultClassLoader,
            ::hookWithId,
            logger
        )
        LauncherSharePipeline.nameResolver = { context, request, extension ->
            if (!isEnabled()) {
                null
            } else {
                val rawAppName = runCatching {
                    request.appInfo.loadLabel(context.packageManager).toString()
                }.getOrNull()
                val packageInfo = loadPackageInfo(context, request.packageName, request.user)
                val rawVersionName = packageInfo?.versionName
                val versionCode = packageInfo?.let { info ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        info.longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        info.versionCode.toLong()
                    }
                }
                resolveShareFileName(rawAppName, rawVersionName, versionCode, extension)
            }
        }
        logger.info("LauncherShareAppRenameHook installed")
    }

    private fun loadPackageInfo(
        context: Context,
        packageName: String,
        user: UserHandle
    ): PackageInfo? {
        if (user != Process.myUserHandle()) {
            val userContext = runCatching {
                val method = Context::class.java.getMethod(
                    "createContextAsUser",
                    UserHandle::class.java,
                    Int::class.javaPrimitiveType
                )
                method.invoke(context, user, 0) as? Context
            }.getOrNull()
            if (userContext != null) {
                runCatching {
                    userContext.packageManager.getPackageInfo(packageName, 0)
                }.getOrNull()?.let { return it }
            }
        }
        return runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
        }.getOrNull()
    }
}
