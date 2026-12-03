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
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.utils.DirtyScopeStore
import com.qimian233.ztool.utils.ModulePreferencesUtils
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

class CustomizeAboutDeviceInfoRepository(
    context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)

    fun loadState(): CustomizeAboutDeviceInfoState {
        return CustomizeAboutDeviceInfoState(
            enabled = prefsUtils.loadBooleanSetting(KEY_ENABLED, false),
            modelEnabled = prefsUtils.loadBooleanSetting(KEY_MODEL_ENABLED, false),
            cpuEnabled = prefsUtils.loadBooleanSetting(KEY_CPU_ENABLED, false),
            ramEnabled = prefsUtils.loadBooleanSetting(KEY_RAM_ENABLED, false),
            romEnabled = prefsUtils.loadBooleanSetting(KEY_ROM_ENABLED, false),
            softwareEnabled = prefsUtils.loadBooleanSetting(KEY_SOFTWARE_ENABLED, false),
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
            rom = prefsUtils.loadStringSetting(KEY_ROM, ""),
            software = prefsUtils.loadStringSetting(KEY_SOFTWARE, ""),
        )
    }

    fun setEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_ENABLED, enabled)
    fun setModelEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_MODEL_ENABLED, enabled)
    fun setCpuEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_CPU_ENABLED, enabled)
    fun setRamEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RAM_ENABLED, enabled)
    fun setRomEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_ROM_ENABLED, enabled)
    fun setSoftwareEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_SOFTWARE_ENABLED, enabled)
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
    fun setRom(value: String) = prefsUtils.saveStringSetting(KEY_ROM, value)
    fun setSoftware(value: String) = prefsUtils.saveStringSetting(KEY_SOFTWARE, value)

    fun saveDeviceHeaderImage(context: Context, uri: Uri): Boolean {
        val targetDir = File(context.filesDir, "device_info")
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return false
        }
        val tempFile = File(targetDir, "device_info_tmp")
        val state = loadState()
        val sourceBitmap = decodeUserBitmap(context, uri, downsample = state.headerAutoFrameEnabled)
            ?: return false

        var frameBitmap: Bitmap? = null
        var framedBitmap: Bitmap? = null
        try {
            if (state.headerAutoFrameEnabled) {
                frameBitmap = AboutDeviceHeaderFrameProcessor.resolveFrameBitmap(
                    context = context,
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

    private fun decodeUserBitmap(context: Context, uri: Uri, downsample: Boolean): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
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
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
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
        private val TARGET_DIR_PATH =
            Environment.getExternalStorageDirectory().path + "/Download/ZTool"
        private val TARGET_JPG_IMAGE_PATH = "$TARGET_DIR_PATH/device_info.jpg"
        private val TARGET_PNG_IMAGE_PATH = "$TARGET_DIR_PATH/device_info.png"
        private val KEY_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO.name
        private val KEY_MODEL_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED.name
        private val KEY_CPU_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_CPU_ENABLED.name
        private val KEY_RAM_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED.name
        private val KEY_ROM_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED.name
        private val KEY_SOFTWARE_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE_ENABLED.name
        private val KEY_HEADER_ENABLED = PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_ENABLED.name
        private val KEY_HEADER_AUTO_FRAME = PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_AUTO_FRAME.name
        private val KEY_HEADER_EXTRACT_DEVICE_FRAME =
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_EXTRACT_DEVICE_FRAME.name
        private val KEY_HEADER_FRAME_FIT_MODE =
            PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_FRAME_FIT_MODE.name
        private val KEY_MODEL = PreferenceKeys.ABOUT_DEVICE_INFO_MODEL.name
        private val KEY_CPU = PreferenceKeys.ABOUT_DEVICE_INFO_CPU.name
        private val KEY_RAM = PreferenceKeys.ABOUT_DEVICE_INFO_RAM.name
        private val KEY_ROM = PreferenceKeys.ABOUT_DEVICE_INFO_ROM.name
        private val KEY_SOFTWARE = PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE.name
    }
}

data class CustomizeAboutDeviceInfoState(
    val enabled: Boolean = false,
    val modelEnabled: Boolean = false,
    val cpuEnabled: Boolean = false,
    val ramEnabled: Boolean = false,
    val romEnabled: Boolean = false,
    val softwareEnabled: Boolean = false,
    val headerEnabled: Boolean = false,
    val headerAutoFrameEnabled: Boolean = false,
    val headerExtractDeviceFrameEnabled: Boolean = false,
    val headerFrameFitMode: HeaderFrameFitMode = HeaderFrameFitMode.PROPORTIONAL,
    val model: String = "",
    val cpu: String = "",
    val ram: String = "",
    val rom: String = "",
    val software: String = ""
)
