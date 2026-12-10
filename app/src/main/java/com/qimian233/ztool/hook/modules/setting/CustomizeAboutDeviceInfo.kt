package com.qimian233.ztool.hook.modules.setting

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Environment
import android.widget.ImageView
import android.widget.TextView
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.io.File
import java.io.FileInputStream
import java.io.IOException

class CustomizeAboutDeviceInfo : AppHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO.name

    override fun getTargetPackages(): Array<String> = arrayOf(TARGET_PACKAGE)
    
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        hookSummaryIfEnabled(
            classLoader,
            CPU_CLASS,
            PreferenceKeys.ABOUT_DEVICE_INFO_CPU_ENABLED.name,
            PreferenceKeys.ABOUT_DEVICE_INFO_CPU.name,
            "CPU"
        )
        hookSummaryIfEnabled(
            classLoader,
            RAM_CLASS,
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED.name,
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM.name,
            "RAM"
        )
        hookSummaryIfEnabled(
            classLoader,
            ROM_CLASS,
            PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED.name,
            PreferenceKeys.ABOUT_DEVICE_INFO_ROM.name,
            "ROM"
        )
        hookSummaryIfEnabled(
            classLoader,
            MODEL_CLASS,
            PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED.name,
            PreferenceKeys.ABOUT_DEVICE_INFO_MODEL.name,
            "model"
        )
        hookSummaryIfEnabled(
            classLoader,
            SOFTWARE_CLASS,
            PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE_ENABLED.name,
            PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE.name,
            "software"
        )
        hookSummaryIfEnabled(
            classLoader,
            ANDROID_VERSION_CLASS,
            PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED.name,
            PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION.name,
            "android_version"
        )
        hookHeaderImageAndText(classLoader)
    }

    private fun hookSummaryIfEnabled(
        classLoader: ClassLoader,
        targetClass: String,
        enabledKey: String,
        valueKey: String,
        fieldName: String
    ) {
        try {
            val m = classLoader.loadClass(targetClass).getDeclaredMethod("getSummary")
            hookWithId(m, "about_device_info_summary_${fieldName.lowercase()}") { chain: XposedInterface.Chain? ->
                val prefEnabled: Boolean = try {
                    remotePreferences
                        .getBoolean(enabledKey, false)
                } catch (_: Throwable) {
                    false
                }
                if (!prefEnabled) {
                    return@hookWithId chain!!.proceed()
                }
                val value = try {
                    remotePreferences
                        .getString(valueKey, "")
                } catch (_: Throwable) {
                    ""
                }
                if (value != null && !value.trim { it <= ' ' }.isEmpty()) {
                    logger.debug("$fieldName summary -> $value")
                    return@hookWithId value
                }
                chain!!.proceed()
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook $fieldName summary", t)
        }
    }

    private fun hookHeaderImageAndText(classLoader: ClassLoader) {
        try {
            val setImageMethod = classLoader
                .loadClass(HEADER_VIEW_CLASS)
                .getDeclaredMethod("setImage", ImageView::class.java)
            hookWithId(setImageMethod, "set_image") { chain: XposedInterface.Chain? ->
                val result = chain!!.proceed()
                val headerEnabled: Boolean = try {
                    remotePreferences
                        .getBoolean(PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_ENABLED.name, false)
                } catch (_: Throwable) {
                    false
                }
                if (!headerEnabled) {
                    return@hookWithId result
                }
                val bitmapResult = decodeHeaderBitmap()
                if (bitmapResult == null) {
                    logger.warn(
                        "Header image file missing: " + Environment.getExternalStorageDirectory()
                            .path + DEVICE_IMAGE_PNG_PATH + " or " + DEVICE_IMAGE_JPG_PATH
                    )
                    return@hookWithId result
                }
                (chain.args[0] as ImageView).setImageBitmap(bitmapResult.first)
                logger.debug("Header image loaded from ${bitmapResult.second}")
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook header image", t)
        }

        try {
            val updateTextMethod = classLoader
                .loadClass(HEADER_VIEW_CLASS)
                .getDeclaredMethod("updateText")
            hookWithId(updateTextMethod, "update_text") { chain: XposedInterface.Chain? ->
                val result = chain!!.proceed()
                val modelEnabled: Boolean = try {
                    remotePreferences
                        .getBoolean(PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED.name, false)
                } catch (_: Throwable) {
                    false
                }
                if (!modelEnabled) {
                    return@hookWithId result
                }
                val model = try {
                    remotePreferences
                        .getString(PreferenceKeys.ABOUT_DEVICE_INFO_MODEL.name, "")
                } catch (_: Throwable) {
                    ""
                }
                if (model != null && !model.trim { it <= ' ' }.isEmpty()) {
                    val tvPadField = chain.thisObject.javaClass.getDeclaredField("tvPad")
                    tvPadField.isAccessible = true
                    val view = tvPadField.get(chain.thisObject)
                    if (view is TextView) {
                        view.text = model
                        logger.debug("Header model text -> $model")
                    }
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook header text", t)
        }
    }

    private fun decodeHeaderBitmap(): Pair<Bitmap, String>? {
        val baseDir = Environment.getExternalStorageDirectory().path
        val candidates = arrayOf(
            baseDir + DEVICE_IMAGE_PNG_PATH,
            baseDir + DEVICE_IMAGE_JPG_PATH
        )
        for (path in candidates) {
            val imageFile = File(path)
            if (!imageFile.exists() || !imageFile.isFile) {
                continue
            }
            try {
                val bitmap = FileInputStream(imageFile).use { inputStream ->
                    BitmapFactory.decodeStream(inputStream)
                }
                if (bitmap != null) {
                    return bitmap to path
                }
            } catch (e: IOException) {
                logger.error("Failed to decode header image: $path", e)
            }
        }
        return null
    }

    companion object {
        private val TARGET_PACKAGE = ScopeKeys.SETTINGS.packageName

        private const val DEVICE_IMAGE_PNG_PATH = "/Download/ZTool/device_info.png"
        private const val DEVICE_IMAGE_JPG_PATH = "/Download/ZTool/device_info.jpg"
        private const val HEADER_VIEW_CLASS =
            "com.lenovo.settings.deviceinfo.aboutphone.PadTopImgPreference"
        private const val CPU_CLASS =
            "com.lenovo.settings.deviceinfo.controller.CpuInfoDisplayPreferenceController"
        private const val RAM_CLASS =
            "com.lenovo.settings.deviceinfo.controller.RamSizePreferenceController"
        private const val ROM_CLASS =
            "com.lenovo.settings.deviceinfo.controller.RomSizePreferenceController"
        private const val MODEL_CLASS =
            "com.android.settings.deviceinfo.hardwareinfo.DeviceModelPreferenceController"
        private const val SOFTWARE_CLASS =
            "com.android.settings.deviceinfo.BuildNumberPreferenceController"
        private const val ANDROID_VERSION_CLASS =
            "com.lenovo.settings.deviceinfo.controller.FirmwareVersionPreferenceController"
    }
}
