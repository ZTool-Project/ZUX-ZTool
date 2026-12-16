package com.qimian233.ztool.hook.modules.ota

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Replaces the stock `/sdcard/ota.zip` check with a system document picker (SAF)
 * and forwards the selected archive URI to tbengine.
 */
class LocalOtaSafPickerHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.OTA_LOCAL_INSTALL_SAF.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.OTA.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val mainActivityClass = try {
            classLoader.loadClass(MAIN_ACTIVITY)
        } catch (t: Throwable) {
            logger.error("Failed to load $MAIN_ACTIVITY", t)
            return
        }

        try {
            val checkLocalMethod = findMethod(mainActivityClass, "checkLocalOtaPackageFile")
            hookWithId(checkLocalMethod, "ota_local_install_saf_picker") { chain ->
                if (!isEnabled()) {
                    return@hookWithId chain.proceed()
                }
                val activity = chain.thisObject as? Activity
                    ?: return@hookWithId chain.proceed()
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(
                        Intent.EXTRA_MIME_TYPES,
                        arrayOf("application/zip", "application/x-zip-compressed")
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                try {
                    activity.startActivityForResult(intent, REQUEST_CODE_LOCAL_OTA_PICKER)
                    logger.info("Launched SAF document picker for local OTA install")
                    null
                } catch (e: ActivityNotFoundException) {
                    logger.warn("Document picker not available; falling back to default check: ${e.message}")
                    chain.proceed()
                } catch (t: Throwable) {
                    logger.error("Failed to launch SAF picker; falling back to default check", t)
                    chain.proceed()
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook checkLocalOtaPackageFile", t)
        }

        try {
            val onActivityResultMethod = findMethod(
                mainActivityClass,
                "onActivityResult",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Intent::class.java
            )
            hookWithId(onActivityResultMethod, "ota_local_install_saf_result") { chain ->
                val result = chain.proceed()
                if (!isEnabled()) {
                    return@hookWithId result
                }
                val requestCode = chain.args[0] as? Int ?: return@hookWithId result
                if (requestCode != REQUEST_CODE_LOCAL_OTA_PICKER) {
                    return@hookWithId result
                }
                val resultCode = chain.args[1] as? Int ?: return@hookWithId result
                val dataIntent = chain.args[2] as? Intent
                val uri = dataIntent?.data
                logger.info(
                    "SAF result: resultCode=$resultCode, uri=$uri, authority=${uri?.authority}, flags=${dataIntent?.flags}"
                )
                if (resultCode != Activity.RESULT_OK) {
                    logger.debug("SAF picker cancelled (resultCode=$resultCode)")
                    return@hookWithId result
                }
                if (uri == null) {
                    logger.warn("SAF picker returned RESULT_OK without a URI")
                    return@hookWithId result
                }
                val activity = chain.thisObject as? Activity ?: return@hookWithId result

                try {
                    activity.grantUriPermission(
                        ScopeKeys.TB_ENGINE.packageName,
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    val callerGranted = activity.checkUriPermission(
                        uri,
                        Process.myPid(),
                        Process.myUid(),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    ) == PackageManager.PERMISSION_GRANTED
                    logger.info("grantUriPermission -> tbengine done (callerHasRead=$callerGranted)")
                    activity.getSharedPreferences(PREF_OTA_PACKAGE_BRIEF, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_PACKAGE_VERIFIED, true)
                        .commit()

                    val installIntent = Intent(LocalOtaSafContract.ACTION_AB_INSTALLING).apply {
                        setPackage(ScopeKeys.TB_ENGINE.packageName)
                        addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                        component = ComponentName(
                            ScopeKeys.TB_ENGINE.packageName,
                            LocalOtaSafContract.TB_ENGINE_NOTIFICATION_RECEIVER
                        )
                        putExtra(LocalOtaSafContract.EXTRA_LOCAL_OTA_URI, uri.toString())
                    }
                    activity.sendOrderedBroadcast(
                        installIntent,
                        LocalOtaSafContract.PERMISSION_UDS_EXPORTED
                    )
                    logger.info("Dispatched SAF local OTA install URI: $uri")
                } catch (t: Throwable) {
                    logger.error("Failed to dispatch SAF local OTA install", t)
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook onActivityResult", t)
        }
        logger.info("LocalOtaSafPickerHook installed (enabled=${isEnabled()})")
    }

    companion object {
        private const val MAIN_ACTIVITY = "com.lenovo.row.ota.core.d.ui.MainActivity"
        private const val REQUEST_CODE_LOCAL_OTA_PICKER = 0x5A4F
        private const val PREF_OTA_PACKAGE_BRIEF = "otaPackageBrief"
        private const val KEY_PACKAGE_VERIFIED = "PackageVerified"
    }
}
