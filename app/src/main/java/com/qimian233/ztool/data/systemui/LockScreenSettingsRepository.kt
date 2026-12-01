package com.qimian233.ztool.data.systemui

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import com.qimian233.ztool.EnhancedShellExecutor
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.OwnerInfoQuoteSources
import com.qimian233.ztool.utils.ModulePreferencesUtils
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ApiTestResult
import com.qimian233.ztool.viewmodel.LockScreenSettingsUiState
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

class LockScreenSettingsRepository(
    private val context: Context,
    private val shellExecutor: EnhancedShellExecutor = EnhancedShellExecutor.getInstance()
) {
    private val prefsUtils = ModulePreferencesUtils(context)
    private val zToolPrefs = ModulePreferencesUtils(context)
    private val yiYanPrefs = ModulePreferencesUtils(context)

    fun loadState(): LockScreenSettingsUiState {
        val chargeWattsEnabled = prefsUtils.loadBooleanSetting(KEY_CHARGE_WATTS, false)
        val realWattsEnabled = prefsUtils.loadBooleanSetting(KEY_REAL_WATTS, false)
        val chargeWattsOption = when {
            chargeWattsEnabled && !realWattsEnabled -> context.getString(R.string.system_ui_watt_option_handshake)
            !chargeWattsEnabled && realWattsEnabled -> context.getString(R.string.system_ui_common_watt_option_actual)
            else -> context.getString(R.string.system_ui_watt_option_disabled)
        }

        zToolPrefs.saveStringSetting(KEY_CHARGE_WATTS_SELECTED_OPTION, chargeWattsOption)

        return LockScreenSettingsUiState(
            nativeAod = prefsUtils.loadBooleanSetting(KEY_FORCE_NATIVE_AOD, false),
            lenovoAod = prefsUtils.loadBooleanSetting(KEY_FORCE_LENOVO_AOD, false),
            yiYanEnabled = prefsUtils.loadBooleanSetting(KEY_AUTO_OWNER_INFO, false),
            overrideDeviceOwnerInfo = prefsUtils.loadBooleanSetting(
                PreferenceKeys.OWNER_INFO_OVERRIDE_DEVICE.name,
                PreferenceKeys.OWNER_INFO_OVERRIDE_DEVICE.default
            ),
            ownerInfoSource = OwnerInfoQuoteSources.normalize(
                prefsUtils.loadStringSetting(KEY_OWNER_INFO_SOURCE, PreferenceKeys.OWNER_INFO_SOURCE.default)
            ),
            apiAddress = yiYanPrefs.loadStringSetting(KEY_API_URL, PreferenceKeys.API_URL.default),
            regex = yiYanPrefs.loadStringSetting(KEY_REGULAR, PreferenceKeys.REGULAR.default),
            chargeWattsOption = chargeWattsOption,
            showVoltage = prefsUtils.loadBooleanSetting(KEY_RW_SHOW_VOLTAGE, false),
            showCurrent = prefsUtils.loadBooleanSetting(KEY_RW_SHOW_CURRENT, false),
            showPower = prefsUtils.loadBooleanSetting(KEY_RW_SHOW_POWER, true),
            showTemperature = prefsUtils.loadBooleanSetting(KEY_RW_SHOW_TEMPERATURE, false),
            showIndicator = prefsUtils.loadBooleanSetting(KEY_RW_SHOW_INDICATOR, true),
            customFormatEnabled = prefsUtils.loadBooleanSetting(KEY_RW_CUSTOM_FORMAT_ENABLED, false),
            customFormat = prefsUtils.loadStringSetting(KEY_RW_CUSTOM_FORMAT, ""),
            clockColorCustom = prefsUtils.loadBooleanSetting(KEY_CLOCK_COLOR_CUSTOM, false),
            clockColor = prefsUtils.loadIntegerSetting(KEY_CLOCK_COLOR_VALUE, DEFAULT_CLOCK_COLOR),
        )
    }

    fun saveYiYanEnabled(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_YIYAN, enabled)
        prefsUtils.saveBooleanSetting(KEY_AUTO_OWNER_INFO, enabled)
    }

    fun saveOverrideDeviceOwnerInfo(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(PreferenceKeys.OWNER_INFO_OVERRIDE_DEVICE.name, enabled)
    }

    fun saveOwnerInfoSource(source: String) {
        prefsUtils.saveStringSetting(KEY_OWNER_INFO_SOURCE, OwnerInfoQuoteSources.normalize(source))
    }

    fun hasLocalOwnerInfoFile(): Boolean {
        return File(TARGET_OWNER_INFO_PATH).isFile ||
            shellExecutor.executeRootCommand("test -f \"$TARGET_OWNER_INFO_PATH\"", 5).isSuccess
    }

    fun importLocalOwnerInfoFile(uri: Uri): Boolean {
        val tempDir = File(context.cacheDir, "owner_info")
        if (!tempDir.exists() && !tempDir.mkdirs()) {
            return false
        }
        val tempFile = File(tempDir, "owner_info_tmp.txt")
        return try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false
            if (!copied) return false
            val shellResult = shellExecutor.executeRootCommand(
                "mkdir -p \"$TARGET_OWNER_INFO_DIR\" && cp -f \"${tempFile.absolutePath}\" \"$TARGET_OWNER_INFO_PATH\" && chmod 644 \"$TARGET_OWNER_INFO_PATH\"",
                10
            )
            shellResult.isSuccess
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import local owner-info file", e)
            false
        } finally {
            tempFile.delete()
        }
    }

    fun saveNativeAod(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_FORCE_NATIVE_AOD, enabled)
    }

    fun saveLenovoAod(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_FORCE_LENOVO_AOD, enabled)
    }

    @Suppress("unused")
    fun isLenovoAodEnabled(): Boolean {
        return prefsUtils.loadBooleanSetting(KEY_FORCE_LENOVO_AOD, false)
    }

    fun openLenovoAodSettings(): ShellActionResult {
        val result = shellExecutor.executeRootCommand(
            "am start -n com.android.systemui/com.android.systemui.aod.setting.AoDSettingActivity",
            5
        )
        return ShellActionResult(
            success = result.isSuccess,
            error = result.error,
            exitCode = result.exitCode
        )
    }

    fun saveChargeWattsOption(selectedOption: String): Boolean {
        when (selectedOption) {
            context.getString(R.string.system_ui_watt_option_disabled) -> {
                prefsUtils.saveBooleanSetting(KEY_CHARGE_WATTS, false)
                prefsUtils.saveBooleanSetting(KEY_REAL_WATTS, false)
            }
            context.getString(R.string.system_ui_watt_option_handshake) -> {
                prefsUtils.saveBooleanSetting(KEY_CHARGE_WATTS, true)
                prefsUtils.saveBooleanSetting(KEY_REAL_WATTS, false)
            }
            context.getString(R.string.system_ui_common_watt_option_actual) -> {
                prefsUtils.saveBooleanSetting(KEY_CHARGE_WATTS, false)
                prefsUtils.saveBooleanSetting(KEY_REAL_WATTS, true)
            }
        }
        zToolPrefs.saveStringSetting(KEY_CHARGE_WATTS_SELECTED_OPTION, selectedOption)
        return selectedOption == context.getString(R.string.system_ui_common_watt_option_actual) &&
            !prefsUtils.loadBooleanSetting(KEY_SYSTEMUI_PERMISSION_CONFIRMED, false)
    }

    fun saveSystemUiPermissionConfirmed() {
        prefsUtils.saveBooleanSetting(KEY_SYSTEMUI_PERMISSION_CONFIRMED, true)
    }

    fun saveShowVoltage(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RW_SHOW_VOLTAGE, enabled)
    fun saveShowCurrent(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RW_SHOW_CURRENT, enabled)
    fun saveShowPower(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RW_SHOW_POWER, enabled)
    fun saveShowTemperature(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RW_SHOW_TEMPERATURE, enabled)
    fun saveShowIndicator(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RW_SHOW_INDICATOR, enabled)
    fun saveCustomFormatEnabled(enabled: Boolean) = prefsUtils.saveBooleanSetting(KEY_RW_CUSTOM_FORMAT_ENABLED, enabled)
    fun saveCustomFormat(value: String) = prefsUtils.saveStringSetting(KEY_RW_CUSTOM_FORMAT, value.trim())

    fun saveClockColorCustom(enabled: Boolean) {
        prefsUtils.saveBooleanSetting(KEY_CLOCK_COLOR_CUSTOM, enabled)
    }

    fun saveClockColor(color: Int) {
        prefsUtils.saveIntegerSetting(KEY_CLOCK_COLOR_VALUE, color)
    }

    fun forceStopScope(): ShellActionResult {
        val scopes = ScopeUtils.getScopes(FeatureDestination.SystemUi)
        return when (val result = ScopeUtils.restartScope(scopes)) {
            is ScopeUtils.RestartResult.Success -> ShellActionResult(success = true, error = "", exitCode = 0)
            is ScopeUtils.RestartResult.PartialSuccess -> ShellActionResult(
                success = false,
                error = "Partial failure: ${result.failed.joinToString()}",
                exitCode = -1
            )
            is ScopeUtils.RestartResult.Failure -> ShellActionResult(
                success = false,
                error = result.message,
                exitCode = -1
            )
        }
    }

    fun testApi(apiUrl: String, regexValue: String): ApiTestResult {
        return try {
            val response = performHttpGet(apiUrl)
            buildApiResponseResult(response, regexValue)
        } catch (e: Exception) {
            ApiTestResult(
                title = context.getString(R.string.system_ui_request_failed),
                message = context.getString(R.string.system_ui_error_message_prefix) + e.message,
                success = false
            )
        }
    }

    fun saveYiYanConfiguration(apiAddress: String, regex: String) {
        yiYanPrefs.saveStringSetting(KEY_API_URL, apiAddress.trim())
        yiYanPrefs.saveStringSetting(KEY_REGULAR, regex.trim())
        prefsUtils.saveBooleanSetting(KEY_AUTO_OWNER_INFO, true)
    }

    private fun performHttpGet(urlString: String): String {
        var connection: HttpURLConnection? = null
        var reader: BufferedReader? = null

        try {
            val url = URL(urlString)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("User-Agent", "ZTool/1.0")

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                reader = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8))
                return reader.readText()
            }

            throw Exception(context.getString(R.string.system_ui_http_error_prefix) + responseCode)
        } finally {
            reader?.close()
            connection?.disconnect()
        }
    }

    private fun buildApiResponseResult(response: String, regexValue: String): ApiTestResult {
        var extractedContent = response
        val hasRegex = regexValue.isNotEmpty()

        if (hasRegex) {
            try {
                val matcher = Pattern.compile(regexValue).matcher(response)
                if (matcher.find()) {
                    extractedContent = matcher.group(1)
                        ?.replace("\\\"", "\"")
                        ?.replace("\\\\", "\\")
                        ?.replace("\\/", "/")
                        ?.replace("\\b", "\b")
                        ?.replace("\\f", "\u000C")
                        ?.replace("\\n", "\n")
                        ?.replace("\\r", "\r")
                        ?.replace("\\t", "\t")
                        .orEmpty()
                } else {
                    return ApiTestResult(
                        title = context.getString(R.string.system_ui_regex_match_failed),
                        message = context.getString(R.string.system_ui_response_body_prefix) +
                            response +
                            context.getString(R.string.system_ui_regex_no_match_message),
                        success = false
                    )
                }
            } catch (e: Exception) {
                return ApiTestResult(
                    title = context.getString(R.string.system_ui_regex_error),
                    message = context.getString(R.string.system_ui_error_message_prefix) +
                        e.message +
                        context.getString(R.string.system_ui_response_body_prefix) +
                        response,
                    success = false
                )
            }
        }

        var message = context.getString(R.string.system_ui_api_request_success)
        if (hasRegex) {
            message += context.getString(R.string.system_ui_regex_match_result_prefix) + extractedContent + "\n\n"
        }
        message += context.getString(R.string.system_ui_original_response_prefix) + response

        return ApiTestResult(
            title = context.getString(R.string.system_ui_test_success),
            message = message,
            success = true
        )
    }

    companion object {
        private const val TAG = "LockScreenSettingsRepo"
        private val KEY_API_URL = PreferenceKeys.API_URL.name
        private val KEY_REGULAR = PreferenceKeys.REGULAR.name
        private val KEY_OWNER_INFO_SOURCE = PreferenceKeys.OWNER_INFO_SOURCE.name
        private val TARGET_OWNER_INFO_DIR = Environment.getExternalStorageDirectory().path + "/Download/ZTool"
        private val TARGET_OWNER_INFO_PATH =
            Environment.getExternalStorageDirectory().path + OwnerInfoQuoteSources.LOCAL_FILE_RELATIVE_PATH
        private val KEY_YIYAN = PreferenceKeys.YIYAN.name
        private val KEY_AUTO_OWNER_INFO = PreferenceKeys.AUTO_OWNER_INFO.name
        private val KEY_FORCE_NATIVE_AOD = PreferenceKeys.FORCE_NATIVE_AOD.name
        private val KEY_FORCE_LENOVO_AOD = PreferenceKeys.FORCE_LENOVO_AOD.name
        private val KEY_CHARGE_WATTS = PreferenceKeys.SYSTEMUI_CHARGE_WATTS.name
        private val KEY_REAL_WATTS = PreferenceKeys.SYSTEMUI_REAL_WATTS.name
        private val KEY_SYSTEMUI_PERMISSION_CONFIRMED = PreferenceKeys.IS_SYSTEMUI_PERMISSION_CONFIRMED.name
        private val KEY_CHARGE_WATTS_SELECTED_OPTION = PreferenceKeys.CHARGE_WATTS_SELECTED_OPTION.name
        private val KEY_RW_SHOW_VOLTAGE = PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_VOLTAGE.name
        private val KEY_RW_SHOW_CURRENT = PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_CURRENT.name
        private val KEY_RW_SHOW_POWER = PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_POWER.name
        private val KEY_RW_SHOW_TEMPERATURE = PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_TEMPERATURE.name
        private val KEY_RW_SHOW_INDICATOR = PreferenceKeys.SYSTEMUI_REALWATTS_SHOW_INDICATOR.name
        private val KEY_RW_CUSTOM_FORMAT_ENABLED = PreferenceKeys.SYSTEMUI_REALWATTS_CUSTOM_FORMAT_ENABLED.name
        private val KEY_RW_CUSTOM_FORMAT = PreferenceKeys.SYSTEMUI_REALWATTS_CUSTOM_FORMAT.name
        private val KEY_CLOCK_COLOR_CUSTOM = PreferenceKeys.LOCK_SCREEN_CLOCK_COLOR_CUSTOM.name
        private val KEY_CLOCK_COLOR_VALUE = PreferenceKeys.LOCK_SCREEN_CLOCK_COLOR_VALUE.name

        const val DEFAULT_CLOCK_COLOR = 0xFFFFFFFF.toInt()
    }
}
