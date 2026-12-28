package com.qimian233.ztool.data.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.utils.DirtyScopeStore
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.utils.ScopeUtils
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

class CustomizeAboutDeviceInfoRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val appContext: Context = context.applicationContext
    private val prefsUtils = ModulePreferencesUtils(appContext)

    fun loadState(): CustomizeAboutDeviceInfoState {
        return CustomizeAboutDeviceInfoState(
            modelEnabled = prefsUtils.loadBooleanSetting(KEY_MODEL_ENABLED, false),
            cpuEnabled = prefsUtils.loadBooleanSetting(KEY_CPU_ENABLED, false),
            ramEnabled = prefsUtils.loadBooleanSetting(KEY_RAM_ENABLED, false),
            ramExpansionI18nEnabled =
                prefsUtils.loadBooleanSetting(KEY_RAM_EXPANSION_I18N, false),
            ramExpansionAutoEnabled =
                prefsUtils.loadBooleanSetting(KEY_RAM_EXPANSION_AUTO, false),
            romEnabled = prefsUtils.loadBooleanSetting(KEY_ROM_ENABLED, false),
            softwareEnabled = prefsUtils.loadBooleanSetting(KEY_SOFTWARE_ENABLED, false),
            androidVersionEnabled = prefsUtils.loadBooleanSetting(KEY_ANDROID_VERSION_ENABLED, false),
            headerEnabled = prefsUtils.loadBooleanSetting(KEY_HEADER_ENABLED, false),
            headerAutoFrameEnabled = prefsUtils.loadBooleanSetting(KEY_HEADER_AUTO_FRAME, false),
            headerExtractDeviceFrameEnabled =
                prefsUtils.loadBooleanSetting(KEY_HEADER_EXTRACT_DEVICE_FRAME, false),
            headerFrameFitMode = HeaderFrameFitMode.fromPrefValue(
                prefsUtils.loadStringSetting(
                    KEY_HEADER_FRAME_FIT_MODE,
                    HeaderFrameFitMode.PROPORTIONAL.prefValue
                )
            ),
            model = prefsUtils.loadStringSetting(KEY_MODEL, ""),
            cpu = prefsUtils.loadStringSetting(KEY_CPU, ""),
            ram = prefsUtils.loadStringSetting(KEY_RAM, ""),
            ramExpansion = prefsUtils.loadStringSetting(KEY_RAM_EXPANSION, ""),
            rom = prefsUtils.loadStringSetting(KEY_ROM, ""),
            software = prefsUtils.loadStringSetting(KEY_SOFTWARE, ""),
            androidVersion = prefsUtils.loadStringSetting(KEY_ANDROID_VERSION, ""),
        )
    }

    fun setModelEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_MODEL_ENABLED, enabled)
    fun setCpuEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_CPU_ENABLED, enabled)
    fun setRamEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RAM_ENABLED, enabled)
    fun setRamExpansionI18nEnabled(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_RAM_EXPANSION_I18N, enabled)
    fun setRamExpansionAutoEnabled(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_RAM_EXPANSION_AUTO, enabled)
    fun setRomEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_ROM_ENABLED, enabled)
    fun setSoftwareEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_SOFTWARE_ENABLED, enabled)
    fun setAndroidVersionEnabled(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_ANDROID_VERSION_ENABLED, enabled)
    fun setHeaderEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_HEADER_ENABLED, enabled)
    fun setHeaderAutoFrameEnabled(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_HEADER_AUTO_FRAME, enabled)

    fun setHeaderExtractDeviceFrameEnabled(enabled: Boolean) =
        prefsUtils.saveBooleanSetting(KEY_HEADER_EXTRACT_DEVICE_FRAME, enabled)

    fun setHeaderFrameFitMode(mode: HeaderFrameFitMode) =
        prefsUtils.saveStringSetting(KEY_HEADER_FRAME_FIT_MODE, mode.prefValue)

    fun setModel(value: String) = prefsUtils.saveStringSetting(KEY_MODEL, value)
    fun setCpu(value: String) = prefsUtils.saveStringSetting(KEY_CPU, value)
    fun setRam(value: String) = prefsUtils.saveStringSetting(KEY_RAM, value)
    fun setRamExpansion(value: String) = prefsUtils.saveStringSetting(KEY_RAM_EXPANSION, value)
    fun setRom(value: String) = prefsUtils.saveStringSetting(KEY_ROM, value)
    fun setSoftware(value: String) = prefsUtils.saveStringSetting(KEY_SOFTWARE, value)
    fun setAndroidVersion(value: String) = prefsUtils.saveStringSetting(KEY_ANDROID_VERSION, value)

    fun restartScopes(scopes: Collection<Scope>): ScopeUtils.RestartResult =
        ScopeUtils.restartSelectedScopes(scopes, shellExecutor)

    fun saveDeviceHeaderImage(uri: Uri): Boolean {
        val targetDir = File(appContext.filesDir, "device_info")
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return false
        }
        val tempFile = File(targetDir, "device_info_tmp")
        val state = loadState()
        val sourceBitmap = decodeUserBitmap(uri, downsample = state.headerAutoFrameEnabled)
            ?: return false

        var frameBitmap: Bitmap? = null
        var framedBitmap: Bitmap? = null
        try {
            if (state.headerAutoFrameEnabled) {
                frameBitmap = AboutDeviceHeaderFrameProcessor.resolveFrameBitmap(
                    context = appContext,
                    extractFromDevice = state.headerExtractDeviceFrameEnabled
                )
                if (frameBitmap != null) {
                    framedBitmap = AboutDeviceHeaderFrameProcessor.compositeWithFrame(
                        source = sourceBitmap,
                        frame = frameBitmap,
                        fitMode = state.headerFrameFitMode
                    )
                }
            }

            val outputBitmap = framedBitmap ?: sourceBitmap
            val usePng = framedBitmap != null
            val compressFormat = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val quality = if (usePng) 100 else 95

            FileOutputStream(tempFile).use { output ->
                if (!outputBitmap.compress(compressFormat, quality, output)) {
                    return false
                }
            }

            val targetPath = if (usePng) TARGET_PNG_IMAGE_PATH else TARGET_JPG_IMAGE_PATH
            val stalePath = if (usePng) TARGET_JPG_IMAGE_PATH else TARGET_PNG_IMAGE_PATH
            val shellResult = shellExecutor.executeRootCommand(
                "mkdir -p \"$TARGET_DIR_PATH\" && cp \"${tempFile.absolutePath}\" \"$targetPath\" && chmod 644 \"$targetPath\" && rm -f \"$stalePath\"",
                10
            )
            if (shellResult.isSuccess) {
                DirtyScopeStore.markDirty(ScopeKeys.SETTINGS)
            }
            return shellResult.isSuccess
        } finally {
            framedBitmap?.recycle()
            frameBitmap?.recycle()
            sourceBitmap.recycle()
            tempFile.delete()
        }
    }

    fun loadRealDeviceInfo(): AboutDeviceRealInfo {
        return AboutDeviceRealInfoResolver.fromContext(appContext, shellExecutor).resolve()
    }

    fun loadHeaderPreviewBitmap(headerEnabled: Boolean): Bitmap? {
        if (headerEnabled) {
            decodeImageWithRootFallback(
                paths = listOf(TARGET_PNG_IMAGE_PATH, TARGET_JPG_IMAGE_PATH)
            )?.let { return it }
        }
        val (drawableName, candidatePaths) = AboutDeviceRealInfoResolver
            .fromContext(appContext, shellExecutor)
            .resolveDefaultHeaderImageCandidates()
        if (drawableName != null) {
            decodeSettingsDrawable(drawableName)?.let { return it }
        }
        val orderedPaths = (candidatePaths + DEFAULT_DEVICE_IMAGE_PATH).distinct()
        return decodeImageWithRootFallback(paths = orderedPaths)
    }

    private fun decodeSettingsDrawable(drawableName: String): Bitmap? {
        val settingsPkg = ScopeKeys.SETTINGS.packageName
        return runCatching {
            val res = appContext.packageManager.getResourcesForApplication(settingsPkg)
            val resId = res.getIdentifier(drawableName, "drawable", settingsPkg)
            if (resId == 0) return@runCatching null
            BitmapFactory.decodeResource(res, resId)
        }.getOrNull()
    }

    private fun decodeImageWithRootFallback(paths: List<String>): Bitmap? {
        if (paths.isEmpty()) return null
        for (path in paths) {
            val file = File(path)
            if (file.isFile && file.canRead()) {
                decodeBoundedFile(file, MAX_PREVIEW_DIM)?.let { return it }
            }
        }
        val cacheDir = File(appContext.cacheDir, "device_info")
        if (!cacheDir.exists() && !cacheDir.mkdirs()) return null
        val tmpFile = File(cacheDir, "header_preview_tmp")
        val tmpPath = tmpFile.absolutePath
        val checks = paths.mapIndexed { index, path ->
            val keyword = if (index == 0) "if" else "elif"
            """$keyword [ -f "$path" ]; then cp "$path" "$tmpPath" && chmod 644 "$tmpPath""""
        }.joinToString("; ")
        val command = """$checks; else rm -f "$tmpPath"; exit 1; fi"""
        return try {
            val result = shellExecutor.executeRootCommand(command, 10)
            if (result.isSuccess && tmpFile.isFile) {
                decodeBoundedFile(tmpFile, MAX_PREVIEW_DIM)
            } else {
                null
            }
        } finally {
            tmpFile.delete()
        }
    }

    private fun decodeBoundedFile(file: File, maxTargetDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            val options = BitmapFactory.Options().apply {
                inSampleSize = if (maxDim > maxTargetDim) {
                    computeSampleSize(maxDim, maxTargetDim)
                } else {
                    1
                }
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeUserBitmap(uri: Uri, downsample: Boolean): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    if (downsample) {
                        val maxDim = max(info.size.width, info.size.height)
                        if (maxDim > MAX_FRAMED_SOURCE_DIM) {
                            decoder.setTargetSampleSize(computeSampleSize(maxDim, MAX_FRAMED_SOURCE_DIM))
                        }
                    }
                }
            } else {
                val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return null
                if (!downsample) {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val maxDim = max(bounds.outWidth, bounds.outHeight)
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = if (maxDim > MAX_FRAMED_SOURCE_DIM) {
                            computeSampleSize(maxDim, MAX_FRAMED_SOURCE_DIM)
                        } else {
                            1
                        }
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun computeSampleSize(maxDim: Int, targetMax: Int): Int {
        var sample = 1
        while (maxDim / (sample * 2) >= targetMax) {
            sample *= 2
        }
        return sample
    }

    companion object {
        private const val MAX_FRAMED_SOURCE_DIM = 2048
        private const val MAX_PREVIEW_DIM = 960
        private const val DEFAULT_DEVICE_IMAGE_PATH = "/etc/deviceinfo/device_image.png"
        private val TARGET_DIR_PATH =
            Environment.getExternalStorageDirectory().path + "/Download/ZTool"
        private val TARGET_JPG_IMAGE_PATH = "$TARGET_DIR_PATH/device_info.jpg"
        private val TARGET_PNG_IMAGE_PATH = "$TARGET_DIR_PATH/device_info.png"
        private val KEY_MODEL_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED.name
        private val KEY_CPU_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_CPU_ENABLED.name
        private val KEY_RAM_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED.name
        private val KEY_RAM_EXPANSION_I18N =
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_I18N.name
        private val KEY_RAM_EXPANSION_AUTO =
            PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION_AUTO.name
        private val KEY_ROM_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED.name
        private val KEY_SOFTWARE_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE_ENABLED.name
        private val KEY_ANDROID_VERSION_ENABLED =
            PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED.name
        private val KEY_HEADER_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_ENABLED.name
        private val KEY_HEADER_AUTO_FRAME = PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_AUTO_FRAME.name
        private val KEY_HEADER_EXTRACT_DEVICE_FRAME =
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_EXTRACT_DEVICE_FRAME.name
        private val KEY_HEADER_FRAME_FIT_MODE =
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_FRAME_FIT_MODE.name
        private val KEY_MODEL = PreferenceKeys.ABOUT_DEVICE_INFO_MODEL.name
        private val KEY_CPU = PreferenceKeys.ABOUT_DEVICE_INFO_CPU.name
        private val KEY_RAM = PreferenceKeys.ABOUT_DEVICE_INFO_RAM.name
        private val KEY_RAM_EXPANSION = PreferenceKeys.ABOUT_DEVICE_INFO_RAM_EXPANSION.name
        private val KEY_ROM = PreferenceKeys.ABOUT_DEVICE_INFO_ROM.name
        private val KEY_SOFTWARE = PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE.name
        private val KEY_ANDROID_VERSION = PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION.name
    }
}

data class CustomizeAboutDeviceInfoState(
    val modelEnabled: Boolean = false,
    val cpuEnabled: Boolean = false,
    val ramEnabled: Boolean = false,
    val ramExpansionI18nEnabled: Boolean = false,
    val ramExpansionAutoEnabled: Boolean = false,
    val romEnabled: Boolean = false,
    val softwareEnabled: Boolean = false,
    val androidVersionEnabled: Boolean = false,
    val headerEnabled: Boolean = false,
    val headerAutoFrameEnabled: Boolean = false,
    val headerExtractDeviceFrameEnabled: Boolean = false,
    val headerFrameFitMode: HeaderFrameFitMode = HeaderFrameFitMode.PROPORTIONAL,
    val model: String = "",
    val cpu: String = "",
    val ram: String = "",
    val ramExpansion: String = "",
    val rom: String = "",
    val software: String = "",
    val androidVersion: String = ""
)
