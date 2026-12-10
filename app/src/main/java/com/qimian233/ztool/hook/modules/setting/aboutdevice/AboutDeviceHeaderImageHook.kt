package com.qimian233.ztool.hook.modules.setting.aboutdevice

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Environment
import android.widget.ImageView
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/** Overrides the header device illustration on the Settings "About device" page. */
class AboutDeviceHeaderImageHook : AppHookModule() {
    override fun getModuleName(): String = PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_ENABLED.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SETTINGS.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        try {
            val setImageMethod = param.defaultClassLoader
                .loadClass(HEADER_VIEW_CLASS)
                .getDeclaredMethod("setImage", ImageView::class.java)
            hookWithId(setImageMethod, "set_image") { chain ->
                val result = chain.proceed()
                if (!isEnabled()) {
                    return@hookWithId result
                }
                val bitmapResult = decodeHeaderBitmap()
                if (bitmapResult == null) {
                    val baseDir = Environment.getExternalStorageDirectory().path
                    logger.warn(
                        "Header image file missing: $baseDir$DEVICE_IMAGE_PNG_PATH or $baseDir$DEVICE_IMAGE_JPG_PATH"
                    )
                    return@hookWithId result
                }
                (chain.args[0] as? ImageView)?.setImageBitmap(bitmapResult.first)
                logger.debug("Header image loaded from ${bitmapResult.second}")
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook header image", t)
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
        private const val DEVICE_IMAGE_PNG_PATH = "/Download/ZTool/device_info.png"
        private const val DEVICE_IMAGE_JPG_PATH = "/Download/ZTool/device_info.jpg"
        private const val HEADER_VIEW_CLASS =
            "com.lenovo.settings.deviceinfo.aboutphone.PadTopImgPreference"
    }
}
